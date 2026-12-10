package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CameroonLocations
import com.example.data.PackageItem
import com.example.data.PackageStatus
import com.example.location.CarrierLocationTracker
import com.example.ui.CarrierGpsBroadcastState
import com.example.ui.UiState
import com.example.ui.components.CameroonRouteMap
import com.example.ui.components.PreviewRoute
import com.example.ui.components.RouteProgressStrip
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.openExternalMaps
import com.example.ui.theme.StatusDelivered
import kotlin.math.roundToInt

private enum class MapViewMode {
    LIVE_SHIPMENTS,
    CORRIDOR_EXPLORER
}

@Composable
fun MapExplorerScreen(
    packagesState: UiState<List<PackageItem>>,
    carrierGpsState: CarrierGpsBroadcastState,
    onStartCarrierGps: (PackageItem) -> Unit,
    onStopCarrierGps: (PackageItem) -> Unit,
    onOpenPackageDetail: (String) -> Unit,
    onDispatchOnRoute: (pickupCity: String, destinationCity: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val packages = (packagesState as? UiState.Success)?.data.orEmpty()

    var pendingGpsPackage by remember { mutableStateOf<PackageItem?>(null) }
    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val target = pendingGpsPackage
        pendingGpsPackage = null
        if (granted && target != null) {
            onStartCarrierGps(target)
        }
    }

    var focusedPackageId by remember { mutableStateOf<String?>(null) }
    var viewMode by remember {
        mutableStateOf(if (packages.isEmpty()) MapViewMode.CORRIDOR_EXPLORER else MapViewMode.LIVE_SHIPMENTS)
    }
    var previewPickup by remember { mutableStateOf("Douala") }
    var previewDest by remember { mutableStateOf("Yaoundé") }

    val popularCorridors = remember {
        listOf(
            "Douala" to "Yaoundé",
            "Douala" to "Bafoussam",
            "Douala" to "Buea",
            "Yaoundé" to "Bamenda",
            "Yaoundé" to "Kribi",
            "Yaoundé" to "Garoua"
        )
    }

    LaunchedEffect(packages) {
        if (packages.isNotEmpty() && focusedPackageId == null) {
            focusedPackageId = packages.first().id
            viewMode = MapViewMode.LIVE_SHIPMENTS
        } else if (packages.isNotEmpty() && packages.none { it.id == focusedPackageId }) {
            focusedPackageId = packages.first().id
        }
    }

    val activePreviewRoute = if (viewMode == MapViewMode.CORRIDOR_EXPLORER || packages.isEmpty()) {
        PreviewRoute(pickupCity = previewPickup, destinationCity = previewDest)
    } else {
        null
    }

    val previewWaypoints = remember(previewPickup, previewDest) {
        val o = CameroonLocations.findHubByName(previewPickup)
        val d = CameroonLocations.findHubByName(previewDest)
        CameroonLocations.buildRouteWaypoints(o.name, o.lat, o.lng, d.name, d.lat, d.lng)
    }
    val previewKm = remember(previewWaypoints) { CameroonLocations.routeDistanceKm(previewWaypoints) }
    val previewEta = remember(previewKm) { CameroonLocations.estimatedTravelText(previewKm, "Général Express") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 68.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cameroon Route Map",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Pickup & destination markers across Cameroon highways",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Mode Switcher: Live Shipments vs Corridor Explorer
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("map_mode_switcher")
        ) {
            SegmentedButton(
                selected = viewMode == MapViewMode.LIVE_SHIPMENTS && packages.isNotEmpty(),
                onClick = { if (packages.isNotEmpty()) viewMode = MapViewMode.LIVE_SHIPMENTS },
                enabled = packages.isNotEmpty(),
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text("Live Parcels (${packages.size})")
            }
            SegmentedButton(
                selected = viewMode == MapViewMode.CORRIDOR_EXPLORER || packages.isEmpty(),
                onClick = { viewMode = MapViewMode.CORRIDOR_EXPLORER },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text("City Corridors")
            }
        }

        Spacer(Modifier.height(10.dp))

        // Interactive Cameroon Route Map taking primary viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CameroonRouteMap(
                packages = packages,
                selectedPackageId = focusedPackageId,
                onSelectPackage = {
                    focusedPackageId = it
                    viewMode = MapViewMode.LIVE_SHIPMENTS
                },
                previewRoute = activePreviewRoute,
                onHubTapped = { tappedCity ->
                    if (activePreviewRoute != null && !tappedCity.equals(previewPickup, ignoreCase = true)) {
                        previewDest = tappedCity
                    }
                },
                onOpenExternalMap = { lat, lng, label ->
                    openExternalMaps(context, lat, lng, label)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(10.dp))

        if (activePreviewRoute != null) {
            // Popular Cameroon Corridor Quick Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(popularCorridors) { (fromCity, toCity) ->
                    val selected = previewPickup == fromCity && previewDest == toCity
                    FilterChip(
                        selected = selected,
                        onClick = {
                            previewPickup = fromCity
                            previewDest = toCity
                        },
                        label = { Text("$fromCity → $toCity") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("corridor_chip_${fromCity.lowercase()}_${toCity.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Corridor Summary + 1-Tap Dispatch Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "$previewPickup → $previewDest",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append("Est. $previewKm km • $previewEta")
                                        if (previewWaypoints.size > 2) {
                                            val via = previewWaypoints.drop(1).dropLast(1).joinToString(", ") { it.label }
                                            append(" via $via")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val temp = previewPickup
                                previewPickup = previewDest
                                previewDest = temp
                            },
                            modifier = Modifier.testTag("swap_corridor_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap pickup and destination cities")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = { onDispatchOnRoute(previewPickup, previewDest) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dispatch_corridor_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dispatch Shipment ($previewPickup → $previewDest)")
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(packages, key = { it.id }) { pkg ->
                    val isFocused = pkg.id == focusedPackageId
                    val waypoints = remember(pkg) {
                        CameroonLocations.buildRouteWaypoints(
                            pkg.originCity, pkg.originLat, pkg.originLng,
                            pkg.destinationCity, pkg.destinationLat, pkg.destinationLng
                        )
                    }
                    val totalKm = remember(waypoints) { CameroonLocations.routeDistanceKm(waypoints) }
                    val remainingKm = (totalKm * (1.0 - pkg.routeProgress)).roundToInt().coerceAtLeast(0)

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = if (isFocused) 4.dp else 1.dp,
                        modifier = Modifier
                            .width(292.dp)
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { focusedPackageId = pkg.id }
                            .testTag("map_carousel_card_${pkg.trackingCode}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pkg.trackingCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusPillBadge(status = pkg.parsedStatus())
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = pkg.itemTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pkg.originCity,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(14.dp)
                                )
                                Text(
                                    text = pkg.destinationCity,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (remainingKm == 0) "• Arrived" else "• $remainingKm km left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            RouteProgressStrip(progress = pkg.routeProgress, status = pkg.parsedStatus())
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (pkg.carrierGpsActive) Icons.Default.GpsFixed else Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = if (pkg.carrierGpsActive) StatusDelivered else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = pkg.currentLocation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (pkg.carrierGpsActive) StatusDelivered else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (pkg.carrierGpsActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (pkg.parsedStatus() != PackageStatus.DELIVERED) {
                                        val isBroadcastingThis = carrierGpsState.activePackageId == pkg.id
                                        FilledTonalButton(
                                            onClick = {
                                                if (isBroadcastingThis) {
                                                    onStopCarrierGps(pkg)
                                                } else if (CarrierLocationTracker.hasAnyLocationPermission(context)) {
                                                    onStartCarrierGps(pkg)
                                                } else {
                                                    pendingGpsPackage = pkg
                                                    gpsPermissionLauncher.launch(
                                                        arrayOf(
                                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                                        )
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            colors = if (isBroadcastingThis) {
                                                ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            } else {
                                                ButtonDefaults.filledTonalButtonColors()
                                            },
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("map_card_gps_toggle_${pkg.trackingCode}")
                                        ) {
                                            Icon(
                                                imageVector = if (isBroadcastingThis) Icons.Default.StopCircle else Icons.Default.GpsFixed,
                                                contentDescription = if (isBroadcastingThis) "Stop carrier GPS" else "Share carrier GPS",
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isBroadcastingThis) "Stop" else "GPS",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { onOpenPackageDetail(pkg.id) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Details", style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
