package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.StatusDelivered
import java.util.Locale
import kotlin.math.roundToInt

private enum class PendingGpsAction {
    NONE,
    START_BROADCAST,
    SINGLE_PING
}

@Composable
fun CarrierGpsTrackingCard(
    pkg: PackageItem,
    gpsState: CarrierGpsBroadcastState,
    onStartBroadcast: () -> Unit,
    onStopBroadcast: () -> Unit,
    onSendSinglePing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDelivered = pkg.parsedStatus() == PackageStatus.DELIVERED
    val isBroadcastingHere = gpsState.activePackageId == pkg.id
    val isGpsLive = isBroadcastingHere || pkg.carrierGpsActive
    val hasGpsFix = pkg.hasCarrierGpsFix()

    var permissionDenied by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf(PendingGpsAction.NONE) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissionDenied = !granted
        if (granted) {
            when (pendingAction) {
                PendingGpsAction.START_BROADCAST -> onStartBroadcast()
                PendingGpsAction.SINGLE_PING -> onSendSinglePing()
                PendingGpsAction.NONE -> Unit
            }
        }
        pendingAction = PendingGpsAction.NONE
    }

    fun requestOrRun(action: PendingGpsAction) {
        if (CarrierLocationTracker.hasAnyLocationPermission(context)) {
            permissionDenied = false
            when (action) {
                PendingGpsAction.START_BROADCAST -> onStartBroadcast()
                PendingGpsAction.SINGLE_PING -> onSendSinglePing()
                PendingGpsAction.NONE -> Unit
            }
        } else {
            pendingAction = action
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "gps_live_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gps_dot_alpha"
    )

    val liveBorderColor = if (isGpsLive) {
        StatusDelivered.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isGpsLive) 3.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(if (isGpsLive) 1.5.dp else 1.dp, liveBorderColor, RoundedCornerShape(22.dp))
            .testTag("carrier_gps_tracking_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Carrier Phone GPS Title + Live Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isGpsLive) StatusDelivered.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.primaryContainer
                            )
                    ) {
                        Icon(
                            imageVector = if (isGpsLive) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
                            contentDescription = "Carrier phone GPS status",
                            tint = if (isGpsLive) StatusDelivered else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Carrier Phone GPS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                isBroadcastingHere && gpsState.isAcquiringFix -> "Acquiring phone GPS satellite fix..."
                                isBroadcastingHere -> "Streaming live (${gpsState.pingsSent} ${if (gpsState.pingsSent == 1) "fix" else "fixes"} synced)"
                                pkg.carrierGpsActive -> "Live GPS feed active for receiver"
                                hasGpsFix -> "Last carrier phone GPS fix saved"
                                else -> "Share carrier's live phone GPS with receiver"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = when {
                        isGpsLive -> StatusDelivered.copy(alpha = 0.16f)
                        hasGpsFix -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        if (isGpsLive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StatusDelivered.copy(alpha = dotAlpha))
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = when {
                                isGpsLive -> "LIVE GPS"
                                hasGpsFix -> "PINNED"
                                else -> "STANDBY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isGpsLive -> StatusDelivered
                                hasGpsFix -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Live GPS Telemetry Details (Coordinates, Accuracy, Speed, Last Sync)
            if (hasGpsFix) {
                val cLat = pkg.carrierLat ?: pkg.currentLat
                val cLng = pkg.carrierLng ?: pkg.currentLng
                val inCameroon = CameroonLocations.isWithinCameroonBounds(cLat, cLng)
                val distToDestKm = CameroonLocations.haversineKm(
                    cLat, cLng, pkg.destinationLat, pkg.destinationLng
                ).roundToInt().coerceAtLeast(0)

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LIVE COORDINATES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatLatLng(cLat, cLng),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "LAST GPS FIX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatTimestamp(pkg.carrierGpsUpdatedAt ?: pkg.updatedAt, "HH:mm:ss"),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GpsMetricChip(
                                icon = Icons.Default.MyLocation,
                                text = "Accuracy ±${(pkg.carrierAccuracyMeters ?: 0.0).roundToInt()} m",
                                modifier = Modifier.weight(1f)
                            )
                            GpsMetricChip(
                                icon = Icons.Default.Speed,
                                text = "${(pkg.carrierSpeedKmh ?: 0.0).roundToInt()} km/h",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = if (inCameroon) {
                                "Approx. $distToDestKm km to ${pkg.destinationDisplay()} • Tap green GPS icon on map to zoom to street level"
                            } else {
                                "Tap the green GPS button on the map above to center on the carrier's exact street location, or open in Maps."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Receiver Live GPS Actions: Open Pin in Google Maps + Send Live Pin to Receiver via WhatsApp/SMS
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        openExternalMaps(
                            context = context,
                            lat = cLat,
                            lng = cLng,
                            label = "Carrier GPS · ${pkg.trackingCode} (${pkg.carrier})"
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_carrier_gps_maps_button")
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Carrier GPS Pin in Maps", style = MaterialTheme.typography.titleSmall)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { shareCarrierGpsToReceiver(context, pkg, viaWhatsApp = true) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("share_gps_whatsapp_receiver_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp Pin to Receiver", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { shareCarrierGpsToReceiver(context, pkg, viaWhatsApp = false) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(0.75f)
                            .height(48.dp)
                            .testTag("share_gps_sms_receiver_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("SMS Pin", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            // Carrier Phone GPS Broadcast Controls (available for active shipments)
            if (!isDelivered) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                if (permissionDenied) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = "Location permission was denied. Allow GPS access so the carrier's phone can broadcast live package location to the receiver.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!gpsState.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = gpsState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (gpsState.errorMessage.contains("Settings", ignoreCase = true) ||
                                gpsState.errorMessage.contains("disabled", ignoreCase = true)
                            ) {
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("GPS", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isBroadcastingHere) {
                        Button(
                            onClick = onStopBroadcast,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("stop_carrier_gps_button")
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Live GPS", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = { requestOrRun(PendingGpsAction.START_BROADCAST) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("start_carrier_gps_button")
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Carrier GPS", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { requestOrRun(PendingGpsAction.SINGLE_PING) },
                        enabled = !gpsState.isSendingPing,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(0.7f)
                            .height(48.dp)
                            .testTag("single_gps_ping_button")
                    ) {
                        if (gpsState.isSendingPing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ping", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsMetricChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatLatLng(lat: Double, lng: Double): String {
    val latDir = if (lat >= 0) "N" else "S"
    val lngDir = if (lng >= 0) "E" else "W"
    return String.format(
        Locale.US,
        "%.4f°%s, %.4f°%s",
        kotlin.math.abs(lat),
        latDir,
        kotlin.math.abs(lng),
        lngDir
    )
}
