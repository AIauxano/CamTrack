package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CameroonLocations
import com.example.data.PackageItem
import com.example.data.PackageStatus
import com.example.data.TrackingEventItem
import com.example.ui.CarrierGpsBroadcastState
import com.example.ui.UiState
import com.example.ui.components.CameroonRouteMap
import com.example.ui.components.CarrierGpsTrackingCard
import com.example.ui.components.RouteProgressStrip
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dialPhone
import com.example.ui.components.formatTimestamp
import com.example.ui.components.formatXaf
import com.example.ui.components.openExternalMaps
import com.example.ui.components.openSms
import com.example.ui.components.openWhatsApp
import com.example.ui.components.shareTrackingSummary
import com.example.ui.components.statusColorFor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PackageDetailScreen(
    pkg: PackageItem,
    eventsState: UiState<List<TrackingEventItem>>,
    carrierGpsState: CarrierGpsBroadcastState,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onStartCarrierGps: () -> Unit,
    onStopCarrierGps: () -> Unit,
    onSendSingleGpsPing: () -> Unit,
    onUpdateStatus: (
        newStatus: PackageStatus,
        location: String,
        progress: Double,
        description: String,
        notes: String
    ) -> Unit,
    onEditDetails: (
        itemTitle: String,
        carrier: String,
        paymentMethod: String,
        codAmountXaf: Long,
        originQuarter: String,
        originLandmark: String,
        destinationQuarter: String,
        destinationLandmark: String,
        senderName: String,
        senderPhone: String,
        senderBusiness: String,
        receiverName: String,
        receiverPhone: String,
        notes: String
    ) -> Unit,
    onDeletePackage: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val currentStatus = pkg.parsedStatus()
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val waypoints = remember(pkg) {
        CameroonLocations.buildRouteWaypoints(
            pkg.originCity, pkg.originLat, pkg.originLng,
            pkg.destinationCity, pkg.destinationLat, pkg.destinationLng
        )
    }
    val totalKm = remember(waypoints) { CameroonLocations.routeDistanceKm(waypoints) }
    val remainingKm = (totalKm * (1.0 - pkg.routeProgress)).roundToInt().coerceAtLeast(0)
    val etaText = remember(remainingKm, pkg.carrier, currentStatus) {
        if (currentStatus == PackageStatus.DELIVERED) "Completed"
        else CameroonLocations.estimatedTravelText(remainingKm.coerceAtLeast(5), pkg.carrier)
    }
    val nextQuickStatus = currentStatus.nextStatus()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pkg.trackingCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${pkg.originCity} → ${pkg.destinationCity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to shipments")
                    }
                },
                actions = {
                    if (currentStatus != PackageStatus.DELIVERED) {
                        IconButton(
                            onClick = { showEditSheet = true },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit shipment details")
                        }
                    }
                    IconButton(
                        onClick = { shareTrackingSummary(context, pkg) },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share tracking summary")
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete shipment",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Interactive Route Map
            item {
                CameroonRouteMap(
                    packages = listOf(pkg),
                    selectedPackageId = pkg.id,
                    onSelectPackage = {},
                    onOpenExternalMap = { lat, lng, label ->
                        openExternalMaps(context, lat, lng, label)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(275.dp)
                )
            }

            // Carrier Phone Live GPS Broadcast & Receiver Pin Tracking Card
            item {
                CarrierGpsTrackingCard(
                    pkg = pkg,
                    gpsState = carrierGpsState,
                    onStartBroadcast = onStartCarrierGps,
                    onStopBroadcast = onStopCarrierGps,
                    onSendSinglePing = onSendSingleGpsPing
                )
            }

            // Live Status & Sent Metadata Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pkg.itemTitle,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPillBadge(status = currentStatus)
                        }

                        Spacer(Modifier.height(12.dp))
                        RouteProgressStrip(progress = pkg.routeProgress, status = currentStatus)
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DetailStatBox(
                                icon = Icons.Default.Schedule,
                                label = "Sent On",
                                value = formatTimestamp(pkg.sentAt ?: pkg.createdAt, "MMM d, HH:mm"),
                                modifier = Modifier.weight(1f)
                            )
                            DetailStatBox(
                                icon = Icons.Default.LocalShipping,
                                label = "Remaining / ETA",
                                value = if (currentStatus == PackageStatus.DELIVERED) "Arrived" else "$remainingKm km · $etaText",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DetailStatBox(
                                icon = Icons.Default.LocationOn,
                                label = "Last Checkpoint",
                                value = pkg.currentLocation,
                                modifier = Modifier.weight(1f)
                            )
                            DetailStatBox(
                                icon = Icons.Default.Payments,
                                label = pkg.paymentMethod,
                                value = if (pkg.codAmountXaf > 0L) formatXaf(pkg.codAmountXaf) else "Paid",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (pkg.notes.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Note: ${pkg.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        if (currentStatus != PackageStatus.DELIVERED) {
                            if (nextQuickStatus != null) {
                                val quickCheckpoint = when (nextQuickStatus) {
                                    PackageStatus.DELIVERED -> pkg.destinationDisplay()
                                    PackageStatus.OUT_FOR_DELIVERY -> "${pkg.destinationCity} Local Rider"
                                    PackageStatus.IN_TRANSIT -> waypoints.getOrElse(waypoints.size / 2) {
                                        waypoints.last()
                                    }.label
                                    else -> pkg.originDisplay()
                                }
                                Button(
                                    onClick = {
                                        onUpdateStatus(
                                            nextQuickStatus,
                                            quickCheckpoint,
                                            nextQuickStatus.defaultProgress,
                                            "Marked as ${nextQuickStatus.displayName} at $quickCheckpoint",
                                            pkg.notes
                                        )
                                    },
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("quick_advance_status_button")
                                ) {
                                    Icon(Icons.Default.FastForward, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Advance to ${nextQuickStatus.shortLabel}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            FilledTonalButton(
                                onClick = { showUpdateSheet = true },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_status_button")
                            ) {
                                Icon(Icons.Default.Update, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Custom Checkpoint / Delay Update", style = MaterialTheme.typography.titleSmall)
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Delivered & Confirmed — Record Locked",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sender Contact Card
            item {
                val senderMsg = "CamTrack ${pkg.trackingCode}: ${pkg.itemTitle} is currently ${currentStatus.displayName} at ${pkg.currentLocation}."
                ContactInfoCard(
                    roleLabel = "SENDER (ORIGIN)",
                    name = pkg.senderName,
                    business = pkg.senderBusiness,
                    phone = pkg.senderPhone,
                    location = pkg.originDisplay(),
                    landmark = pkg.originLandmark,
                    onCall = { dialPhone(context, pkg.senderPhone) },
                    onWhatsApp = { openWhatsApp(context, pkg.senderPhone, senderMsg) },
                    onSms = { openSms(context, pkg.senderPhone, senderMsg) }
                )
            }

            // Receiver Contact Card
            item {
                val receiverMsg = "Hello ${pkg.receiverName}, your CamTrack parcel ${pkg.trackingCode} (${pkg.itemTitle}) via ${pkg.carrier} is ${currentStatus.displayName} at ${pkg.currentLocation}."
                ContactInfoCard(
                    roleLabel = "RECEIVER (DESTINATION)",
                    name = pkg.receiverName,
                    business = "",
                    phone = pkg.receiverPhone,
                    location = pkg.destinationDisplay(),
                    landmark = pkg.destinationLandmark,
                    onCall = { dialPhone(context, pkg.receiverPhone) },
                    onWhatsApp = { openWhatsApp(context, pkg.receiverPhone, receiverMsg) },
                    onSms = { openSms(context, pkg.receiverPhone, receiverMsg) }
                )
            }

            // Tracking Timeline Header
            item {
                Text(
                    text = "Live Tracking Timeline",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Chronological Checkpoints
            when (eventsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Text(
                            text = eventsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                is UiState.Success -> {
                    val events = eventsState.data
                    if (events.isEmpty()) {
                        item {
                            Text(
                                text = "Tracking checkpoints will appear here as the shipment moves.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        itemsIndexed(events, key = { _, e -> e.id }) { index, event ->
                            TimelineEventRow(
                                event = event,
                                isFirst = index == 0,
                                isLast = index == events.lastIndex
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUpdateSheet && currentStatus != PackageStatus.DELIVERED) {
        StatusUpdateSheet(
            pkg = pkg,
            waypoints = waypoints.map { it.label },
            isSubmitting = isSubmitting,
            onDismiss = { showUpdateSheet = false },
            onSubmit = { status, location, progress, desc, notes ->
                onUpdateStatus(status, location, progress, desc, notes)
                showUpdateSheet = false
            }
        )
    }

    if (showEditSheet && currentStatus != PackageStatus.DELIVERED) {
        EditShipmentDetailsSheet(
            pkg = pkg,
            isSubmitting = isSubmitting,
            onDismiss = { showEditSheet = false },
            onSave = { title, carrier, payment, cod, oq, ol, dq, dl, sName, sPhone, sBiz, rName, rPhone, notes ->
                onEditDetails(title, carrier, payment, cod, oq, ol, dq, dl, sName, sPhone, sBiz, rName, rPhone, notes)
                showEditSheet = false
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Shipment?") },
            text = {
                Text("Remove ${pkg.trackingCode} (${pkg.itemTitle}) and its tracking timeline permanently?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeletePackage()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.testTag("confirm_delete_shipment_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DetailStatBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ContactInfoCard(
    roleLabel: String,
    name: String,
    business: String,
    phone: String,
    location: String,
    landmark: String,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (business.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        Icons.Default.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = business,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = phone,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (landmark.isNotBlank()) {
                Text(
                    text = "Landmark: $landmark",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Call", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onWhatsApp,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSms,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("SMS", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TimelineEventRow(
    event: TrackingEventItem,
    isFirst: Boolean,
    isLast: Boolean
) {
    val status = event.parsedStatus()
    val color = statusColorFor(status)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(26.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(if (isFirst) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(54.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = if (isFirst) 2.dp else 0.dp,
            modifier = Modifier
                .weight(1f)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = status.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = color
                    )
                    Text(
                        text = formatTimestamp(event.createdAt, "MMM d, HH:mm"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = event.location,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StatusUpdateSheet(
    pkg: PackageItem,
    waypoints: List<String>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PackageStatus, String, Double, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialNext = pkg.parsedStatus().nextStatus() ?: PackageStatus.IN_TRANSIT
    var selectedStatus by remember { mutableStateOf(initialNext) }
    var progress by remember { mutableFloatStateOf(initialNext.defaultProgress.toFloat()) }
    var location by remember {
        mutableStateOf(
            when (initialNext) {
                PackageStatus.DELIVERED -> pkg.destinationDisplay()
                PackageStatus.OUT_FOR_DELIVERY -> "${pkg.destinationCity} Local Rider"
                PackageStatus.IN_TRANSIT -> waypoints.getOrElse(waypoints.size / 2) { pkg.currentLocation }
                else -> pkg.currentLocation
            }
        )
    }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(pkg.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Post Live Status Update",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Updates route map and sends an instant notification for ${pkg.trackingCode}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PackageStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = {
                            selectedStatus = st
                            progress = st.defaultProgress.toFloat()
                            if (st == PackageStatus.DELIVERED) {
                                location = pkg.destinationDisplay()
                            } else if (st == PackageStatus.OUT_FOR_DELIVERY) {
                                location = "${pkg.destinationCity} Local Rider"
                            }
                        },
                        label = { Text(st.shortLabel) },
                        modifier = Modifier.testTag("status_option_${st.name.lowercase()}")
                    )
                }
            }

            if (waypoints.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    waypoints.forEach { wp ->
                        FilterChip(
                            selected = location == wp,
                            onClick = { location = wp },
                            label = { Text(wp, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(120) },
                label = { Text("Current City / Checkpoint") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_location_input")
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Route Progress", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..1f,
                    enabled = selectedStatus != PackageStatus.DELIVERED
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(240) },
                label = { Text("Checkpoint Remark (optional)") },
                placeholder = { Text("e.g., Passed Edéa bridge, arriving in 1 hr") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_remark_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Courier Handling Note") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSubmit(
                        selectedStatus,
                        location.ifBlank { pkg.currentLocation },
                        if (selectedStatus == PackageStatus.DELIVERED) 1.0 else progress.toDouble(),
                        description,
                        notes
                    )
                },
                enabled = !isSubmitting && location.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_status_update_button")
            ) {
                Text("Publish Update & Notify", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditShipmentDetailsSheet(
    pkg: PackageItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        itemTitle: String,
        carrier: String,
        paymentMethod: String,
        codAmountXaf: Long,
        originQuarter: String,
        originLandmark: String,
        destinationQuarter: String,
        destinationLandmark: String,
        senderName: String,
        senderPhone: String,
        senderBusiness: String,
        receiverName: String,
        receiverPhone: String,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var itemTitle by remember { mutableStateOf(pkg.itemTitle) }
    var carrier by remember { mutableStateOf(pkg.carrier) }
    var paymentMethod by remember { mutableStateOf(pkg.paymentMethod) }
    var codText by remember { mutableStateOf(if (pkg.codAmountXaf > 0L) pkg.codAmountXaf.toString() else "") }
    var originQuarter by remember { mutableStateOf(pkg.originQuarter) }
    var originLandmark by remember { mutableStateOf(pkg.originLandmark) }
    var destinationQuarter by remember { mutableStateOf(pkg.destinationQuarter) }
    var destinationLandmark by remember { mutableStateOf(pkg.destinationLandmark) }
    var senderName by remember { mutableStateOf(pkg.senderName) }
    var senderPhone by remember { mutableStateOf(pkg.senderPhone) }
    var senderBusiness by remember { mutableStateOf(pkg.senderBusiness) }
    var receiverName by remember { mutableStateOf(pkg.receiverName) }
    var receiverPhone by remember { mutableStateOf(pkg.receiverPhone) }
    var notes by remember { mutableStateOf(pkg.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Edit Shipment & Contact Details",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = itemTitle,
                onValueChange = { itemTitle = it.take(120) },
                label = { Text("Package Description *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = carrier,
                    onValueChange = { carrier = it.take(60) },
                    label = { Text("Carrier") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = codText,
                    onValueChange = { codText = it.filter(Char::isDigit).take(8) },
                    label = { Text("Amount (XAF)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = senderName,
                onValueChange = { senderName = it.take(80) },
                label = { Text("Sender Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = senderPhone,
                onValueChange = { senderPhone = it.take(30) },
                label = { Text("Sender Phone *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = senderBusiness,
                onValueChange = { senderBusiness = it.take(80) },
                label = { Text("Vendor Shop Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = receiverName,
                onValueChange = { receiverName = it.take(80) },
                label = { Text("Receiver Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = receiverPhone,
                onValueChange = { receiverPhone = it.take(30) },
                label = { Text("Receiver Phone *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = destinationQuarter,
                onValueChange = { destinationQuarter = it.take(100) },
                label = { Text("Destination Quarter (${pkg.destinationCity})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = destinationLandmark,
                onValueChange = { destinationLandmark = it.take(140) },
                label = { Text("Destination Landmark") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Delivery Instructions") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        itemTitle,
                        carrier,
                        paymentMethod,
                        codText.toLongOrNull() ?: 0L,
                        originQuarter,
                        originLandmark,
                        destinationQuarter,
                        destinationLandmark,
                        senderName,
                        senderPhone,
                        senderBusiness,
                        receiverName,
                        receiverPhone,
                        notes
                    )
                },
                enabled = !isSubmitting &&
                    itemTitle.isNotBlank() &&
                    senderName.isNotBlank() &&
                    senderPhone.trim().length >= 4 &&
                    receiverName.isNotBlank() &&
                    receiverPhone.trim().length >= 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_edit_details_button")
            ) {
                Text("Save Changes", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
