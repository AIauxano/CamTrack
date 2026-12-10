package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

enum class MapSurfaceStyle(
    val label: String,
    val attribution: String
) {
    STREETS("Streets", "© OpenStreetMap contributors"),
    SATELLITE("Satellite", "© Esri · OpenStreetMap"),
    TERRAIN("Terrain", "© OpenTopoMap · OSM")
}

data class ParentTileFallback(
    val bitmap: ImageBitmap,
    val srcFractionX: Float,
    val srcFractionY: Float,
    val srcFractionSize: Float
)

/**
 * Fetches and caches real keyless Web Mercator slippy map tiles (OpenStreetMap Standard,
 * Esri World Imagery satellite with labels, and OpenTopoMap terrain) using memory LRU
 * and app-private disk cache.
 */
class MapTileManager private constructor(context: Context) {

    private val cacheDir = File(context.applicationContext.cacheDir, "camtrack_map_tiles_v2").apply {
        mkdirs()
    }

    init {
        // Clear any legacy v1 tiles (e.g., CARTO tiles showing API key watermarks)
        runCatching {
            val legacyDir = File(context.applicationContext.cacheDir, "camtrack_map_tiles")
            if (legacyDir.exists()) legacyDir.deleteRecursively()
        }
    }

    private val memoryCache = object : LruCache<String, ImageBitmap>(140) {}
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val failedTimestamps = ConcurrentHashMap<String, Long>()
    private val networkSemaphore = Semaphore(6)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tileVersion = MutableStateFlow(0)
    val tileVersion: StateFlow<Int> = _tileVersion.asStateFlow()

    fun getTile(style: MapSurfaceStyle, z: Int, x: Int, y: Int, overlayLabels: Boolean = false): ImageBitmap? {
        val layerTag = if (overlayLabels) "sat_labels" else style.name.lowercase()
        val key = "${layerTag}_${z}_${x}_${y}"

        memoryCache.get(key)?.let { return it }

        // Avoid retrying failed fetches aggressively within 15 seconds
        val lastFail = failedTimestamps[key]
        if (lastFail != null && System.currentTimeMillis() - lastFail < 15_000L) {
            return null
        }

        if (inFlight.add(key)) {
            scope.launch {
                try {
                    val bitmap = loadFromDisk(key) ?: downloadAndCacheTile(style, z, x, y, overlayLabels, key)
                    if (bitmap != null) {
                        memoryCache.put(key, bitmap)
                        failedTimestamps.remove(key)
                        _tileVersion.value = _tileVersion.value + 1
                    } else {
                        failedTimestamps[key] = System.currentTimeMillis()
                    }
                } finally {
                    inFlight.remove(key)
                }
            }
        }
        return null
    }

    /**
     * Finds a cached ancestor tile (1 or 2 zoom levels up) to draw smoothly while the exact tile loads.
     */
    fun getParentFallbackTile(
        style: MapSurfaceStyle,
        z: Int,
        x: Int,
        y: Int
    ): ParentTileFallback? {
        val layerTag = style.name.lowercase()
        for (delta in 1..2) {
            val parentZ = z - delta
            if (parentZ < 1) break
            val factor = 1 shl delta
            val parentX = x / factor
            val parentY = y / factor
            val key = "${layerTag}_${parentZ}_${parentX}_${parentY}"
            val bmp = memoryCache.get(key)
            if (bmp != null) {
                val fracSize = 1f / factor.toFloat()
                val fracX = (x % factor).toFloat() * fracSize
                val fracY = (y % factor).toFloat() * fracSize
                return ParentTileFallback(
                    bitmap = bmp,
                    srcFractionX = fracX,
                    srcFractionY = fracY,
                    srcFractionSize = fracSize
                )
            }
        }
        return null
    }

    private fun loadFromDisk(key: String): ImageBitmap? {
        val file = File(cacheDir, "$key.tile")
        if (!file.exists() || file.length() < 64L) return null
        return runCatching {
            val bytes = file.readBytes()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    private suspend fun downloadAndCacheTile(
        style: MapSurfaceStyle,
        z: Int,
        x: Int,
        y: Int,
        overlayLabels: Boolean,
        key: String
    ): ImageBitmap? = networkSemaphore.withPermit {
        val urls = buildCandidateUrls(style, z, x, y, overlayLabels)
        for (urlStr in urls) {
            val bytes = fetchBytes(urlStr) ?: continue
            val decoded = runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
            if (decoded != null) {
                runCatching {
                    val file = File(cacheDir, "$key.tile")
                    file.writeBytes(bytes)
                }
                return@withPermit decoded
            }
        }
        null
    }

    private fun buildCandidateUrls(
        style: MapSurfaceStyle,
        z: Int,
        x: Int,
        y: Int,
        overlayLabels: Boolean
    ): List<String> {
        if (overlayLabels) {
            return listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/$z/$y/$x"
            )
        }
        val topoSub = listOf("a", "b", "c")[(x + y).mod(3)]
        return when (style) {
            MapSurfaceStyle.STREETS -> listOf(
                "https://tile.openstreetmap.org/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x"
            )
            MapSurfaceStyle.SATELLITE -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x",
                "https://tile.openstreetmap.org/$z/$x/$y.png"
            )
            MapSurfaceStyle.TERRAIN -> listOf(
                "https://$topoSub.tile.opentopomap.org/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$z/$y/$x",
                "https://tile.openstreetmap.org/$z/$x/$y.png"
            )
        }
    }

    private fun fetchBytes(urlString: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "CamTrack-Cameroon/1.0 (https://camtrack.app; Android)")
                setRequestProperty("Accept", "image/png,image/jpeg,image/*")
            }
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.use { it.readBytes() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        @Volatile
        private var instance: MapTileManager? = null

        fun getInstance(context: Context): MapTileManager {
            return instance ?: synchronized(this) {
                instance ?: MapTileManager(context).also { instance = it }
            }
        }
    }
}
