package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.data.CameroonLocations
import com.example.data.PackageItem
import com.example.data.PackageStatus
import com.example.data.RoutePoint
import com.example.ui.theme.StatusDelayed
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusInTransit
import com.example.ui.theme.StatusOutForDelivery
import com.example.ui.theme.StatusPickedUp
import com.example.ui.theme.StatusPreparing
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

data class MapCameraState(
    val centerLat: Double = 4.35,
    val centerLng: Double = 10.65,
    val zoom: Float = 7.2f
)

object WebMercator {
    const val MIN_ZOOM = 5.2f
    const val MAX_ZOOM = 17.0f
    private const val MAX_LAT = 85.05112878

    fun worldSize(zoom: Double, tileSizePx: Double): Double = tileSizePx * 2.0.pow(zoom)

    fun lngToWorldX(lng: Double, zoom: Double, tileSizePx: Double): Double {
        return ((lng + 180.0) / 360.0) * worldSize(zoom, tileSizePx)
    }

    fun latToWorldY(lat: Double, zoom: Double, tileSizePx: Double): Double {
        val clamped = lat.coerceIn(-MAX_LAT, MAX_LAT)
        val latRad = Math.toRadians(clamped)
        val merc = ln(tan(latRad) + 1.0 / cos(latRad))
        return ((1.0 - merc / PI) / 2.0) * worldSize(zoom, tileSizePx)
    }

    fun worldXToLng(worldX: Double, zoom: Double, tileSizePx: Double): Double {
        val lng = (worldX / worldSize(zoom, tileSizePx)) * 360.0 - 180.0
        return lng.coerceIn(-180.0, 180.0)
    }

    fun worldYToLat(worldY: Double, zoom: Double, tileSizePx: Double): Double {
        val n = PI * (1.0 - 2.0 * worldY / worldSize(zoom, tileSizePx))
        val lat = Math.toDegrees(atan(sinh(n)))
        return lat.coerceIn(-MAX_LAT, MAX_LAT)
    }

    fun project(
        lat: Double,
        lng: Double,
        camera: MapCameraState,
        canvasW: Float,
        canvasH: Float,
        tileSizePx: Double
    ): Offset {
        val z = camera.zoom.toDouble()
        val cx = lngToWorldX(camera.centerLng, z, tileSizePx)
        val cy = latToWorldY(camera.centerLat, z, tileSizePx)
        val px = lngToWorldX(lng, z, tileSizePx)
        val py = latToWorldY(lat, z, tileSizePx)
        return Offset(
            x = (canvasW / 2.0 + (px - cx)).toFloat(),
            y = (canvasH / 2.0 + (py - cy)).toFloat()
        )
    }

    fun panCamera(
        camera: MapCameraState,
        deltaScreen: Offset,
        tileSizePx: Double
    ): MapCameraState {
        val z = camera.zoom.toDouble()
        val cx = lngToWorldX(camera.centerLng, z, tileSizePx) - deltaScreen.x
        val cy = latToWorldY(camera.centerLat, z, tileSizePx) - deltaScreen.y
        return camera.copy(
            centerLat = worldYToLat(cy, z, tileSizePx).coerceIn(-80.0, 80.0),
            centerLng = worldXToLng(cx, z, tileSizePx)
        )
    }

    fun fitBounds(
        points: List<Pair<Double, Double>>,
        canvasW: Float,
        canvasH: Float,
        tileSizePx: Double,
        paddingFraction: Float = 0.28f
    ): MapCameraState {
        if (points.isEmpty()) return MapCameraState()
        val minLat = points.minOf { it.first }
        val maxLat = points.maxOf { it.first }
        val minLng = points.minOf { it.second }
        val maxLng = points.maxOf { it.second }
        val centerLat = (minLat + maxLat) / 2.0
        val centerLng = (minLng + maxLng) / 2.0

        if (canvasW <= 10f || canvasH <= 10f) {
            return MapCameraState(centerLat, centerLng, 7.6f)
        }

        val usableW = (canvasW * (1f - paddingFraction * 2f)).coerceAtLeast(80f).toDouble()
        val usableH = (canvasH * (1f - paddingFraction * 2f)).coerceAtLeast(80f).toDouble()

        val latSpan = (maxLat - minLat).coerceAtLeast(0.03)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.03)

        // Binary search exact Mercator zoom that fits bounds comfortably
        var lo = MIN_ZOOM.toDouble()
        var hi = 14.5
        for (i in 0 until 18) {
            val mid = (lo + hi) / 2.0
            val dx = lngToWorldX(centerLng + lngSpan / 2.0, mid, tileSizePx) -
                lngToWorldX(centerLng - lngSpan / 2.0, mid, tileSizePx)
            val dy = latToWorldY(centerLat - latSpan / 2.0, mid, tileSizePx) -
                latToWorldY(centerLat + latSpan / 2.0, mid, tileSizePx)
            if (dx <= usableW && dy <= usableH) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return MapCameraState(
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = lo.toFloat().coerceIn(MIN_ZOOM, 14.0f)
        )
    }

    fun metersPerPixel(lat: Double, zoom: Float, tileSizePx: Double): Double {
        val scaleAdj = tileSizePx / 256.0
        return (156543.03392 * cos(Math.toRadians(lat))) / (2.0.pow(zoom.toDouble()) * scaleAdj)
    }

    fun niceScaleBar(lat: Double, zoom: Float, tileSizePx: Double, maxWidthPx: Float): Pair<Float, String> {
        val mpp = metersPerPixel(lat, zoom, tileSizePx).coerceAtLeast(0.05)
        val maxMeters = mpp * maxWidthPx
        val steps = listOf(
            50.0, 100.0, 200.0, 500.0,
            1_000.0, 2_000.0, 5_000.0, 10_000.0, 20_000.0,
            50_000.0, 100_000.0, 200_000.0, 500_000.0
        )
        val chosen = steps.lastOrNull { it <= maxMeters } ?: steps.first()
        val widthPx = (chosen / mpp).toFloat().coerceIn(36f, maxWidthPx)
        val label = if (chosen >= 1000.0) {
            "${(chosen / 1000.0).toInt()} km"
        } else {
            "${chosen.toInt()} m"
        }
        return widthPx to label
    }
}

internal fun DrawScope.drawPreviewCorridorOverlay(
    previewRoute: PreviewRoute,
    camera: MapCameraState,
    tileSizePx: Double,
    primaryColor: Color,
    secondaryColor: Color,
    labelTypeface: Typeface
) {
    val originHub = CameroonLocations.findHubByName(previewRoute.pickupCity)
    val destHub = CameroonLocations.findHubByName(previewRoute.destinationCity)
    val roadPoints = CameroonLocations.buildDetailedRoadGeometry(
        originHub.name, originHub.lat, originHub.lng,
        destHub.name, destHub.lat, destHub.lng
    )
    val projected = roadPoints.map { pt ->
        WebMercator.project(pt.lat, pt.lng, camera, size.width, size.height, tileSizePx)
    }
    if (projected.size < 2) return

    val routePath = Path().apply {
        projected.forEachIndexed { idx, p ->
            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
    }
    // Crisp dark/white road casing so the route pops over both Streets and Satellite tiles
    drawPath(
        path = routePath,
        color = Color.White.copy(alpha = 0.85f),
        style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = routePath,
        color = primaryColor,
        style = Stroke(
            width = 6.5f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f)
        )
    )

    // Key intermediate city stops
    val majorWaypoints = CameroonLocations.buildRouteWaypoints(
        originHub.name, originHub.lat, originHub.lng,
        destHub.name, destHub.lat, destHub.lng
    )
    for (i in 1 until majorWaypoints.lastIndex) {
        val wp = WebMercator.project(majorWaypoints[i].lat, majorWaypoints[i].lng, camera, size.width, size.height, tileSizePx)
        drawCircle(Color.White, radius = 7.5f, center = wp)
        drawCircle(primaryColor, radius = 4.5f, center = wp)
    }

    drawPinMarker(
        tip = projected.first(),
        pinColor = primaryColor,
        tagText = "PICKUP · ${originHub.name}",
        placeAbove = true,
        labelTypeface = labelTypeface
    )
    drawPinMarker(
        tip = projected.last(),
        pinColor = secondaryColor,
        tagText = "DEST · ${destHub.name}",
        placeAbove = false,
        labelTypeface = labelTypeface
    )
}

internal fun DrawScope.drawPackageRouteOverlay(
    pkg: PackageItem,
    isSelected: Boolean,
    camera: MapCameraState,
    tileSizePx: Double,
    primaryColor: Color,
    secondaryColor: Color,
    pulseRadius: Float,
    pulseAlpha: Float,
    labelTypeface: Typeface
) {
    val roadPoints = CameroonLocations.buildDetailedRoadGeometry(
        originCity = pkg.originCity,
        originLat = pkg.originLat,
        originLng = pkg.originLng,
        destinationCity = pkg.destinationCity,
        destinationLat = pkg.destinationLat,
        destinationLng = pkg.destinationLng
    )
    val projected = roadPoints.map { pt ->
        WebMercator.project(pt.lat, pt.lng, camera, size.width, size.height, tileSizePx)
    }
    val courierLat = pkg.effectiveLat()
    val courierLng = pkg.effectiveLng()
    val currentPt = WebMercator.project(courierLat, courierLng, camera, size.width, size.height, tileSizePx)
    val statusColor = statusColorFor(pkg.parsedStatus())

    if (projected.size >= 2) {
        val plannedPath = Path().apply {
            projected.forEachIndexed { idx, p ->
                if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        if (isSelected) {
            // High-contrast casing under planned highway path
            drawPath(
                path = plannedPath,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 11.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = plannedPath,
                color = secondaryColor,
                style = Stroke(
                    width = 6f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), 0f)
                )
            )

            // Completed road segment
            val completedPoints = sliceRouteUpToProgress(roadPoints, pkg.routeProgress)
            if (completedPoints.size >= 2) {
                val completedPath = Path().apply {
                    completedPoints.forEachIndexed { idx, pt ->
                        val p = WebMercator.project(pt.lat, pt.lng, camera, size.width, size.height, tileSizePx)
                        if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                    if (CameroonLocations.isWithinCameroonBounds(courierLat, courierLng)) {
                        lineTo(currentPt.x, currentPt.y)
                    }
                }
                drawPath(
                    path = completedPath,
                    color = Color.White.copy(alpha = 0.9f),
                    style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = completedPath,
                    color = primaryColor,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Pickup & Destination Pins
            drawPinMarker(
                tip = projected.first(),
                pinColor = primaryColor,
                tagText = "PICKUP · ${pkg.originCity}",
                placeAbove = true,
                labelTypeface = labelTypeface
            )
            drawPinMarker(
                tip = projected.last(),
                pinColor = secondaryColor,
                tagText = "DEST · ${pkg.destinationCity}",
                placeAbove = false,
                labelTypeface = labelTypeface
            )
        } else {
            drawPath(
                path = plannedPath,
                color = secondaryColor.copy(alpha = 0.4f),
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    // Pulsing Live Courier / Carrier Phone GPS Beacon
    val hasLiveGps = pkg.carrierGpsActive
    val beaconColor = if (hasLiveGps) StatusDelivered else statusColor
    if (isSelected) {
        if (hasLiveGps) {
            drawCircle(
                color = StatusDelivered.copy(alpha = 0.20f),
                radius = 30f,
                center = currentPt
            )
            drawCircle(
                color = StatusDelivered.copy(alpha = 0.7f),
                radius = 30f,
                center = currentPt,
                style = Stroke(width = 2.2f)
            )
        }
        drawCircle(
            color = beaconColor.copy(alpha = pulseAlpha),
            radius = pulseRadius,
            center = currentPt
        )
        drawCircle(Color.Black.copy(alpha = 0.25f), radius = 15.5f, center = Offset(currentPt.x, currentPt.y + 2.5f))
        drawCircle(Color.White, radius = 14f, center = currentPt)
        drawCircle(beaconColor, radius = 10f, center = currentPt)
        if (hasLiveGps) {
            drawCircle(Color.White, radius = 3.8f, center = currentPt)
        }

        drawMapPill(
            anchor = Offset(currentPt.x, currentPt.y - 36f),
            text = if (hasLiveGps) "LIVE GPS · ${pkg.trackingCode}" else pkg.trackingCode,
            bgColor = beaconColor,
            labelTypeface = labelTypeface
        )
    } else {
        drawCircle(Color.White.copy(alpha = 0.95f), radius = 8f, center = currentPt)
        drawCircle(beaconColor.copy(alpha = 0.9f), radius = 5.5f, center = currentPt)
    }
}

private fun sliceRouteUpToProgress(points: List<RoutePoint>, progress: Double): List<RoutePoint> {
    if (points.size < 2) return points
    val clamped = progress.coerceIn(0.0, 1.0)
    val segLengths = mutableListOf<Double>()
    var total = 0.0
    for (i in 0 until points.lastIndex) {
        val d = CameroonLocations.haversineKm(
            points[i].lat, points[i].lng,
            points[i + 1].lat, points[i + 1].lng
        ).coerceAtLeast(0.2)
        segLengths.add(d)
        total += d
    }
    val target = clamped * total
    val result = mutableListOf(points.first())
    var acc = 0.0
    for (i in segLengths.indices) {
        val seg = segLengths[i]
        if (acc + seg <= target) {
            result.add(points[i + 1])
            acc += seg
        } else {
            val t = ((target - acc) / seg).coerceIn(0.0, 1.0)
            val a = points[i]
            val b = points[i + 1]
            result.add(
                RoutePoint(
                    label = "Current",
                    lat = a.lat + (b.lat - a.lat) * t,
                    lng = a.lng + (b.lng - a.lng) * t
                )
            )
            break
        }
    }
    return result
}

internal fun DrawScope.drawPinMarker(
    tip: Offset,
    pinColor: Color,
    tagText: String,
    placeAbove: Boolean,
    labelTypeface: Typeface
) {
    // Ground contact shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.28f),
        radius = 6f,
        center = Offset(tip.x, tip.y + 1.5f)
    )
    // Teardrop pin silhouette
    val headCenter = Offset(tip.x, tip.y - 24f)
    val pinPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tip.x - 11.5f, tip.y - 19f)
        lineTo(tip.x + 11.5f, tip.y - 19f)
        close()
    }
    drawPath(pinPath, color = Color.White)
    drawPath(
        Path().apply {
            moveTo(tip.x, tip.y - 1.5f)
            lineTo(tip.x - 9.5f, tip.y - 19f)
            lineTo(tip.x + 9.5f, tip.y - 19f)
            close()
        },
        color = pinColor
    )
    drawCircle(color = Color.White, radius = 13.5f, center = headCenter)
    drawCircle(color = pinColor, radius = 10.5f, center = headCenter)
    drawCircle(color = Color.White, radius = 4.2f, center = headCenter)

    val pillCenterY = if (placeAbove) headCenter.y - 28f else tip.y + 22f
    drawMapPill(
        anchor = Offset(tip.x, pillCenterY),
        text = tagText,
        bgColor = pinColor,
        labelTypeface = labelTypeface
    )
}

internal fun DrawScope.drawMapPill(
    anchor: Offset,
    text: String,
    bgColor: Color,
    labelTypeface: Typeface
) {
    val textPaint = Paint().apply {
        isAntiAlias = true
        textSize = 21f
        color = android.graphics.Color.WHITE
        typeface = labelTypeface
    }
    val textWidth = textPaint.measureText(text)
    val padH = 12f
    val pillW = textWidth + padH * 2
    val pillH = 31f
    val pillLeft = (anchor.x - pillW / 2f).coerceIn(8f, (size.width - pillW - 8f).coerceAtLeast(8f))
    val pillTop = (anchor.y - pillH / 2f).coerceIn(8f, (size.height - pillH - 8f).coerceAtLeast(8f))

    val shadowPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.argb(65, 0, 0, 0)
        style = Paint.Style.FILL
    }
    val borderPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val bgPaint = Paint().apply {
        isAntiAlias = true
        color = bgColor.toArgb()
        style = Paint.Style.FILL
    }
    drawContext.canvas.nativeCanvas.drawRoundRect(
        pillLeft - 1f,
        pillTop + 2f,
        pillLeft + pillW + 1f,
        pillTop + pillH + 4f,
        14f,
        14f,
        shadowPaint
    )
    drawContext.canvas.nativeCanvas.drawRoundRect(
        pillLeft - 2f,
        pillTop - 2f,
        pillLeft + pillW + 2f,
        pillTop + pillH + 2f,
        14f,
        14f,
        borderPaint
    )
    drawContext.canvas.nativeCanvas.drawRoundRect(
        pillLeft,
        pillTop,
        pillLeft + pillW,
        pillTop + pillH,
        12f,
        12f,
        bgPaint
    )
    drawContext.canvas.nativeCanvas.drawText(
        text,
        pillLeft + padH,
        pillTop + 22f,
        textPaint
    )
}

fun statusColorFor(status: PackageStatus): Color = when (status) {
    PackageStatus.PREPARING -> StatusPreparing
    PackageStatus.PICKED_UP -> StatusPickedUp
    PackageStatus.IN_TRANSIT -> StatusInTransit
    PackageStatus.OUT_FOR_DELIVERY -> StatusOutForDelivery
    PackageStatus.DELIVERED -> StatusDelivered
    PackageStatus.DELAYED -> StatusDelayed
}
