package com.example.ui.components

import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.CameroonLocations
import com.example.data.PackageItem
import com.example.ui.theme.MapBorderDark
import com.example.ui.theme.MapBorderLight
import com.example.ui.theme.MapHighwayDark
import com.example.ui.theme.MapHighwayLight
import com.example.ui.theme.MapLandDark
import com.example.ui.theme.MapLandLight
import com.example.ui.theme.MapWaterDark
import com.example.ui.theme.MapWaterLight
import com.example.ui.theme.StatusDelivered
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class PreviewRoute(
    val pickupCity: String,
    val destinationCity: String
)

data class MapCalloutInfo(
    val title: String,
    val subtitle: String,
    val coordinates: String,
    val packageId: String? = null
)

@Composable
fun CameroonRouteMap(
    packages: List<PackageItem>,
    selectedPackageId: String?,
    onSelectPackage: (String) -> Unit,
    previewRoute: PreviewRoute? = null,
    onHubTapped: ((String) -> Unit)? = null,
    onOpenExternalMap: ((lat: Double, lng: Double, label: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    showControls: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val tileSizePx = remember(density) {
        256.0 * (density.toDouble() * 0.65).coerceIn(1.0, 2.2)
    }
    val tileManager = remember(context) { MapTileManager.getInstance(context) }
    val tileVersion by tileManager.tileVersion.collectAsState()

    val mapSerifTypeface = remember(context) {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.tinos) }.getOrNull() ?: Typeface.SERIF
        Typeface.create(base, Typeface.BOLD)
    }

    val isDark = isSystemInDarkTheme()
    val waterColor = if (isDark) MapWaterDark else MapWaterLight
    val landColor = if (isDark) MapLandDark else MapLandLight
    val borderColor = if (isDark) MapBorderDark else MapBorderLight
    val highwayColor = if (isDark) MapHighwayDark else MapHighwayLight
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    var surfaceStyle by remember { mutableStateOf(MapSurfaceStyle.STREETS) }
    var camera by remember { mutableStateOf(MapCameraState(centerLat = 4.15, centerLng = 10.65, zoom = 7.4f)) }
    var mapSize by remember { mutableStateOf(Size.Zero) }
    var callout by remember { mutableStateOf<MapCalloutInfo?>(null) }

    val selectedPackage = remember(packages, selectedPackageId, previewRoute) {
        if (previewRoute != null) null
        else packages.firstOrNull { it.id == selectedPackageId } ?: packages.firstOrNull()
    }

    val routeFocusPoints: List<Pair<Double, Double>> = remember(selectedPackage, previewRoute) {
        when {
            previewRoute != null -> {
                val p = CameroonLocations.findHubByName(previewRoute.pickupCity)
                val d = CameroonLocations.findHubByName(previewRoute.destinationCity)
                listOf(p.lat to p.lng, d.lat to d.lng)
            }
            selectedPackage != null -> buildList {
                add(selectedPackage.originLat to selectedPackage.originLng)
                add(selectedPackage.destinationLat to selectedPackage.destinationLng)
                val effLat = selectedPackage.effectiveLat()
                val effLng = selectedPackage.effectiveLng()
                if (CameroonLocations.isWithinCameroonBounds(effLat, effLng)) {
                    add(effLat to effLng)
                }
            }
            else -> listOf(
                4.0511 to 9.7679, // Douala
                3.8480 to 11.5021 // Yaoundé
            )
        }
    }

    // Auto-frame the active corridor or selected shipment whenever target or canvas size initializes
    val targetKey = remember(selectedPackage?.id, previewRoute) {
        previewRoute?.let { "preview:${it.pickupCity}->${it.destinationCity}" }
            ?: selectedPackage?.id
            ?: "default_cm"
    }
    var lastFittedKey by remember { mutableStateOf("") }

    LaunchedEffect(targetKey, mapSize.width > 10f) {
        if (mapSize.width > 10f && mapSize.height > 10f && lastFittedKey != targetKey) {
            camera = WebMercator.fitBounds(
                points = routeFocusPoints,
                canvasW = mapSize.width,
                canvasH = mapSize.height,
                tileSizePx = tileSizePx
            )
            lastFittedKey = targetKey
            callout = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "courier_pulse")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 14f,
        targetValue = 34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(waterColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .testTag("cameroon_route_map")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tileSizePx) {
                    detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                        var next = camera
                        if (gestureZoom != 1f && gestureZoom.isFinite() && gestureZoom > 0f) {
                            val zoomDelta = (ln(gestureZoom.toDouble()) / ln(2.0)).toFloat()
                            next = next.copy(
                                zoom = (next.zoom + zoomDelta).coerceIn(WebMercator.MIN_ZOOM, WebMercator.MAX_ZOOM)
                            )
                        }
                        if (gesturePan != Offset.Zero) {
                            next = WebMercator.panCamera(next, gesturePan, tileSizePx)
                        }
                        camera = next
                    }
                }
                .pointerInput(packages, selectedPackage, previewRoute, camera, tileSizePx) {
                    detectTapGestures { tapOffset ->
                        val canvasW = size.width.toFloat()
                        val canvasH = size.height.toFloat()

                        if (previewRoute == null) {
                            // 1. Tap on Courier / Carrier Phone GPS Marker
                            var hitPackage: PackageItem? = null
                            var bestDist = 52f
                            for (pkg in packages) {
                                val pt = WebMercator.project(
                                    pkg.effectiveLat(),
                                    pkg.effectiveLng(),
                                    camera,
                                    canvasW,
                                    canvasH,
                                    tileSizePx
                                )
                                val d = hypot(tapOffset.x - pt.x, tapOffset.y - pt.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    hitPackage = pkg
                                }
                            }
                            if (hitPackage != null) {
                                onSelectPackage(hitPackage.id)
                                val waypoints = CameroonLocations.buildRouteWaypoints(
                                    hitPackage.originCity, hitPackage.originLat, hitPackage.originLng,
                                    hitPackage.destinationCity, hitPackage.destinationLat, hitPackage.destinationLng
                                )
                                val distKm = CameroonLocations.routeDistanceKm(waypoints)
                                val remainingKm = (distKm * (1.0 - hitPackage.routeProgress)).roundToInt().coerceAtLeast(0)
                                val gpsLiveTag = if (hitPackage.carrierGpsActive) " • LIVE PHONE GPS" else ""
                                val accuracyTag = hitPackage.carrierAccuracyMeters?.let { " • ±${it.roundToInt()}m" }.orEmpty()
                                val speedTag = hitPackage.carrierSpeedKmh?.takeIf { it >= 1.0 }?.let { " • ${it.roundToInt()} km/h" }.orEmpty()
                                callout = MapCalloutInfo(
                                    title = "${hitPackage.trackingCode} · ${hitPackage.parsedStatus().shortLabel}$gpsLiveTag",
                                    subtitle = "${hitPackage.currentLocation} • ${if (remainingKm == 0) "Arrived" else "$remainingKm km left"}$accuracyTag$speedTag",
                                    coordinates = formatGeoCoords(hitPackage.effectiveLat(), hitPackage.effectiveLng()),
                                    packageId = hitPackage.id
                                )
                                return@detectTapGestures
                            }

                            // 2. Tap on Pickup or Destination Pin of selected shipment
                            if (selectedPackage != null) {
                                val originPt = WebMercator.project(selectedPackage.originLat, selectedPackage.originLng, camera, canvasW, canvasH, tileSizePx)
                                if (hypot(tapOffset.x - originPt.x, tapOffset.y - originPt.y) < 50f) {
                                    callout = MapCalloutInfo(
                                        title = "Pickup · ${selectedPackage.originDisplay()}",
                                        subtitle = "Sender: ${selectedPackage.senderName} (${selectedPackage.senderPhone})",
                                        coordinates = formatGeoCoords(selectedPackage.originLat, selectedPackage.originLng)
                                    )
                                    return@detectTapGestures
                                }
                                val destPt = WebMercator.project(selectedPackage.destinationLat, selectedPackage.destinationLng, camera, canvasW, canvasH, tileSizePx)
                                if (hypot(tapOffset.x - destPt.x, tapOffset.y - destPt.y) < 50f) {
                                    callout = MapCalloutInfo(
                                        title = "Destination · ${selectedPackage.destinationDisplay()}",
                                        subtitle = "Receiver: ${selectedPackage.receiverName} (${selectedPackage.receiverPhone})",
                                        coordinates = formatGeoCoords(selectedPackage.destinationLat, selectedPackage.destinationLng)
                                    )
                                    return@detectTapGestures
                                }
                            }
                        }

                        // 3. Tap on any major Cameroon city hub
                        val hitHub = CameroonLocations.hubs.minByOrNull { hub ->
                            val pt = WebMercator.project(hub.lat, hub.lng, camera, canvasW, canvasH, tileSizePx)
                            hypot(tapOffset.x - pt.x, tapOffset.y - pt.y)
                        }
                        if (hitHub != null) {
                            val pt = WebMercator.project(hitHub.lat, hitHub.lng, camera, canvasW, canvasH, tileSizePx)
                            if (hypot(tapOffset.x - pt.x, tapOffset.y - pt.y) < 46f) {
                                onHubTapped?.invoke(hitHub.name)
                                callout = MapCalloutInfo(
                                    title = "${hitHub.name} Hub (${hitHub.code})",
                                    subtitle = "${hitHub.region} Region • ${hitHub.popularQuarters.take(3).joinToString(", ")}",
                                    coordinates = formatGeoCoords(hitHub.lat, hitHub.lng)
                                )
                                return@detectTapGestures
                            }
                        }
                        callout = null
                    }
                }
        ) {
            // Observe tileVersion so Canvas invalidates immediately as new map tiles arrive
            val unusedVersion = tileVersion
            if (unusedVersion < 0) return@Canvas

            val w = size.width
            val h = size.height
            mapSize = size

            // 1. Offline-resilient subtle Cameroon relief backdrop (only visible while tiles download)
            val outlinePath = Path()
            CameroonLocations.cameroonOutline.forEachIndexed { idx, (lat, lng) ->
                val p = WebMercator.project(lat, lng, camera, w, h, tileSizePx)
                if (idx == 0) outlinePath.moveTo(p.x, p.y) else outlinePath.lineTo(p.x, p.y)
            }
            outlinePath.close()
            drawPath(outlinePath, color = landColor)
            drawPath(outlinePath, color = borderColor.copy(alpha = 0.35f), style = Stroke(width = 2f))

            for (corridor in CameroonLocations.nationalHighways) {
                val roadPath = Path()
                corridor.forEachIndexed { idx, hubId ->
                    val hub = CameroonLocations.findHubById(hubId) ?: return@forEachIndexed
                    val p = WebMercator.project(hub.lat, hub.lng, camera, w, h, tileSizePx)
                    if (idx == 0) roadPath.moveTo(p.x, p.y) else roadPath.lineTo(p.x, p.y)
                }
                drawPath(roadPath, color = highwayColor, style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // 2. Realistic Web Mercator Map Tiles (Carto Voyager Streets / Esri World Imagery Satellite / OSM)
            val tileZ = floor(camera.zoom.toDouble()).toInt().coerceIn(5, 17)
            val numTiles = 1 shl tileZ
            val fractionalScale = 2.0.pow(camera.zoom.toDouble() - tileZ.toDouble())
            val renderedTileSize = tileSizePx * fractionalScale
            val centerWorldX = WebMercator.lngToWorldX(camera.centerLng, camera.zoom.toDouble(), tileSizePx)
            val centerWorldY = WebMercator.latToWorldY(camera.centerLat, camera.zoom.toDouble(), tileSizePx)

            val minTileX = floor((centerWorldX - w / 2.0) / renderedTileSize).toInt()
            val maxTileX = floor((centerWorldX + w / 2.0) / renderedTileSize).toInt()
            val minTileY = floor((centerWorldY - h / 2.0) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)
            val maxTileY = floor((centerWorldY + h / 2.0) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)

            for (ty in minTileY..maxTileY) {
                for (txRaw in minTileX..maxTileX) {
                    val tx = ((txRaw % numTiles) + numTiles) % numTiles
                    val left = floor(w / 2.0 + txRaw * renderedTileSize - centerWorldX).toInt()
                    val top = floor(h / 2.0 + ty * renderedTileSize - centerWorldY).toInt()
                    val right = ceil(w / 2.0 + (txRaw + 1) * renderedTileSize - centerWorldX).toInt()
                    val bottom = ceil(h / 2.0 + (ty + 1) * renderedTileSize - centerWorldY).toInt()
                    val dstOffset = IntOffset(left, top)
                    val dstSize = IntSize((right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))

                    val tileBmp = tileManager.getTile(surfaceStyle, tileZ, tx, ty, overlayLabels = false)
                    if (tileBmp != null) {
                        drawImage(
                            image = tileBmp,
                            dstOffset = dstOffset,
                            dstSize = dstSize
                        )
                    } else {
                        val fallback = tileManager.getParentFallbackTile(surfaceStyle, tileZ, tx, ty)
                        if (fallback != null) {
                            val bmpW = fallback.bitmap.width
                            val bmpH = fallback.bitmap.height
                            val srcX = (fallback.srcFractionX * bmpW).roundToInt().coerceIn(0, bmpW - 1)
                            val srcY = (fallback.srcFractionY * bmpH).roundToInt().coerceIn(0, bmpH - 1)
                            val srcW = (fallback.srcFractionSize * bmpW).roundToInt().coerceIn(1, bmpW - srcX)
                            val srcH = (fallback.srcFractionSize * bmpH).roundToInt().coerceIn(1, bmpH - srcY)
                            drawImage(
                                image = fallback.bitmap,
                                srcOffset = IntOffset(srcX, srcY),
                                srcSize = IntSize(srcW, srcH),
                                dstOffset = dstOffset,
                                dstSize = dstSize
                            )
                        }
                    }

                    // Overlay city/highway reference labels on Satellite imagery
                    if (surfaceStyle == MapSurfaceStyle.SATELLITE) {
                        val labelTile = tileManager.getTile(surfaceStyle, tileZ, tx, ty, overlayLabels = true)
                        if (labelTile != null) {
                            drawImage(
                                image = labelTile,
                                dstOffset = dstOffset,
                                dstSize = dstSize
                            )
                        }
                    }
                }
            }

            // 3. Subtle tappable Cameroon hub anchor dots (helps users tap cities in Corridor mode)
            if (previewRoute != null) {
                for (hub in CameroonLocations.hubs) {
                    val isEndpoint = hub.name.equals(previewRoute.pickupCity, ignoreCase = true) ||
                        hub.name.equals(previewRoute.destinationCity, ignoreCase = true)
                    if (!isEndpoint) {
                        val pt = WebMercator.project(hub.lat, hub.lng, camera, w, h, tileSizePx)
                        if (pt.x in -20f..(w + 20f) && pt.y in -20f..(h + 20f)) {
                            drawCircle(Color.White.copy(alpha = 0.9f), radius = 5.5f, center = pt)
                            drawCircle(primaryColor.copy(alpha = 0.7f), radius = 3.2f, center = pt)
                        }
                    }
                }
            }

            // 4. High-Contrast Route Polylines, Pickup/Destination Pins & Live Carrier GPS Beacons
            if (previewRoute != null) {
                drawPreviewCorridorOverlay(
                    previewRoute = previewRoute,
                    camera = camera,
                    tileSizePx = tileSizePx,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    labelTypeface = mapSerifTypeface
                )
            } else {
                for (pkg in packages) {
                    if (pkg.id == selectedPackage?.id) continue
                    drawPackageRouteOverlay(
                        pkg = pkg,
                        isSelected = false,
                        camera = camera,
                        tileSizePx = tileSizePx,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        pulseRadius = pulseRadius,
                        pulseAlpha = pulseAlpha,
                        labelTypeface = mapSerifTypeface
                    )
                }
                if (selectedPackage != null) {
                    drawPackageRouteOverlay(
                        pkg = selectedPackage,
                        isSelected = true,
                        camera = camera,
                        tileSizePx = tileSizePx,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        pulseRadius = pulseRadius,
                        pulseAlpha = pulseAlpha,
                        labelTypeface = mapSerifTypeface
                    )
                }
            }
        }

        // Top-left Live Route / Carrier GPS Badge + Map Layer Switcher
        val selectedHasLiveGps = previewRoute == null && selectedPackage?.carrierGpsActive == true
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 3.dp,
                shadowElevation = 2.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (selectedHasLiveGps) StatusDelivered else MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            previewRoute != null -> "${previewRoute.pickupCity} → ${previewRoute.destinationCity}"
                            selectedPackage != null && selectedHasLiveGps -> "LIVE GPS · ${selectedPackage.originCity} → ${selectedPackage.destinationCity}"
                            selectedPackage != null -> "${selectedPackage.originCity} → ${selectedPackage.destinationCity}"
                            else -> "Cameroon Live Map"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showControls) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 3.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val entries = MapSurfaceStyle.entries
                            surfaceStyle = entries[(surfaceStyle.ordinal + 1) % entries.size]
                        }
                        .testTag("map_style_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Switch map surface style",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = surfaceStyle.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Bottom-left Legend & Dynamic Metric Scale Bar (hidden while callout is open)
        if (callout == null) {
            val (scalePx, scaleLabel) = remember(camera.centerLat, camera.zoom, tileSizePx) {
                WebMercator.niceScaleBar(camera.centerLat, camera.zoom, tileSizePx, maxWidthPx = 150f)
            }
            val scaleDp = (scalePx / density).dp

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        LegendDot(color = primaryColor, label = "Pickup")
                        LegendDot(color = secondaryColor, label = "Dest")
                        if (previewRoute == null && selectedPackage != null) {
                            LegendDot(
                                color = if (selectedPackage.carrierGpsActive) StatusDelivered else statusColorFor(selectedPackage.parsedStatus()),
                                label = if (selectedPackage.carrierGpsActive) "Carrier GPS" else "Courier"
                            )
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(scaleDp)
                                .height(3.dp)
                                .background(MaterialTheme.colorScheme.onSurface)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = scaleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Bottom-right Map Attribution
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = surfaceStyle.attribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        // Right-side Map Controls: Zoom +/-, Fit Route, Focus Live Carrier GPS, External Maps
        if (showControls) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        camera = camera.copy(zoom = (camera.zoom + 1.0f).coerceAtMost(WebMercator.MAX_ZOOM))
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("map_zoom_in_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom in map", modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = {
                        camera = camera.copy(zoom = (camera.zoom - 1.0f).coerceAtLeast(WebMercator.MIN_ZOOM))
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("map_zoom_out_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom out map", modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = {
                        camera = WebMercator.fitBounds(
                            points = routeFocusPoints,
                            canvasW = mapSize.width,
                            canvasH = mapSize.height,
                            tileSizePx = tileSizePx
                        )
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("map_recenter_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    )
                ) {
                    Icon(Icons.Default.CropFree, contentDescription = "Fit delivery route in view", modifier = Modifier.size(18.dp))
                }
                if (previewRoute == null && selectedPackage?.hasCarrierGpsFix() == true) {
                    FilledTonalIconButton(
                        onClick = {
                            camera = MapCameraState(
                                centerLat = selectedPackage.effectiveLat(),
                                centerLng = selectedPackage.effectiveLng(),
                                zoom = 14.5f
                            )
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("map_focus_carrier_gps_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = StatusDelivered.copy(alpha = 0.94f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            Icons.Default.GpsFixed,
                            contentDescription = "Center map on live carrier phone GPS",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onOpenExternalMap != null) {
                    val targetGeo = when {
                        selectedPackage != null -> Triple(
                            selectedPackage.effectiveLat(),
                            selectedPackage.effectiveLng(),
                            if (selectedPackage.hasCarrierGpsFix()) {
                                "Carrier GPS · ${selectedPackage.trackingCode} (${selectedPackage.carrier})"
                            } else {
                                "${selectedPackage.trackingCode} (${selectedPackage.currentLocation})"
                            }
                        )
                        previewRoute != null -> {
                            val dest = CameroonLocations.findHubByName(previewRoute.destinationCity)
                            Triple(dest.lat, dest.lng, "${dest.name}, Cameroon")
                        }
                        else -> null
                    }
                    if (targetGeo != null) {
                        FilledTonalIconButton(
                            onClick = { onOpenExternalMap(targetGeo.first, targetGeo.second, targetGeo.third) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("map_open_external_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Icon(
                                Icons.Default.Navigation,
                                contentDescription = "Open location in external Maps app",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Interactive Tapped Marker / Hub Callout Bubble
        AnimatedVisibility(
            visible = callout != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
                .fillMaxWidth()
        ) {
            callout?.let { info ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = info.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = info.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = info.coordinates,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { callout = null },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close map callout",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatGeoCoords(lat: Double, lng: Double): String {
    return String.format(
        Locale.US,
        "%.4f°%s, %.4f°%s",
        abs(lat),
        if (lat >= 0) "N" else "S",
        abs(lng),
        if (lng >= 0) "E" else "W"
    )
}
