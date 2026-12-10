package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PackageItem
import com.example.data.PackageStatus
import com.example.ui.UiState
import com.example.ui.components.RouteProgressStrip
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dialPhone
import com.example.ui.components.formatTimestamp
import com.example.ui.components.formatXaf
import com.example.ui.components.shareTrackingSummary
import com.example.ui.theme.StatusDelayed
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusInTransit
import com.example.ui.theme.StatusOutForDelivery
import com.google.firebase.Timestamp

@Composable
fun DashboardScreen(
    vendorDisplayName: String,
    packagesState: UiState<List<PackageItem>>,
    searchQuery: String,
    statusFilter: String,
    sortOrder: String,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onSortOrderChange: (String) -> Unit,
    onCopyTrackingId: (String) -> Unit,
    onOpenPackage: (String) -> Unit,
    onCreatePackage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showSortMenu by remember { mutableStateOf(false) }

    val filters = remember {
        listOf(
            "ACTIVE" to "Active",
            "ALL" to "All",
            PackageStatus.PREPARING.name to "Preparing",
            PackageStatus.PICKED_UP.name to "Picked Up",
            PackageStatus.IN_TRANSIT.name to "In Transit",
            PackageStatus.OUT_FOR_DELIVERY.name to "Out Now",
            PackageStatus.DELAYED.name to "Delayed",
            PackageStatus.DELIVERED.name to "Delivered"
        )
    }

    when (packagesState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Syncing active shipments...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Connection Issue",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = packagesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val allPackages = packagesState.data
            val activeCount = remember(allPackages) {
                allPackages.count { it.parsedStatus() != PackageStatus.DELIVERED }
            }
            val inTransitCount = remember(allPackages) {
                allPackages.count {
                    val s = it.parsedStatus()
                    s == PackageStatus.PREPARING || s == PackageStatus.PICKED_UP || s == PackageStatus.IN_TRANSIT
                }
            }
            val outForDeliveryCount = remember(allPackages) {
                allPackages.count { it.parsedStatus() == PackageStatus.OUT_FOR_DELIVERY }
            }
            val delayedCount = remember(allPackages) {
                allPackages.count { it.parsedStatus() == PackageStatus.DELAYED }
            }
            val deliveredCount = remember(allPackages) {
                allPackages.count { it.parsedStatus() == PackageStatus.DELIVERED }
            }

            val filteredPackages = remember(allPackages, searchQuery, statusFilter, sortOrder) {
                val q = searchQuery.trim().lowercase()
                val base = allPackages.filter { pkg ->
                    val statusMatches = when (statusFilter) {
                        "ALL" -> true
                        "ACTIVE" -> pkg.parsedStatus() != PackageStatus.DELIVERED
                        else -> pkg.status == statusFilter
                    }
                    val queryMatches = q.isEmpty() ||
                        pkg.trackingCode.lowercase().contains(q) ||
                        pkg.itemTitle.lowercase().contains(q) ||
                        pkg.senderName.lowercase().contains(q) ||
                        pkg.senderBusiness.lowercase().contains(q) ||
                        pkg.receiverName.lowercase().contains(q) ||
                        pkg.senderPhone.lowercase().contains(q) ||
                        pkg.receiverPhone.lowercase().contains(q) ||
                        pkg.originCity.lowercase().contains(q) ||
                        pkg.destinationCity.lowercase().contains(q) ||
                        pkg.carrier.lowercase().contains(q)
                    statusMatches && queryMatches
                }
                when (sortOrder) {
                    "SENT" -> base.sortedByDescending { it.sentAt ?: it.createdAt ?: Timestamp(0, 0) }
                    "PROGRESS" -> base.sortedByDescending { it.routeProgress }
                    else -> base.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
            }

            val sectionLabel = when (statusFilter) {
                "ACTIVE" -> "Active Shipments"
                "ALL" -> "All Shipments"
                else -> filters.firstOrNull { it.first == statusFilter }?.second ?: "Shipments"
            }

            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .testTag("package_list_column"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header & Greeting
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hello, ${vendorDisplayName.substringBefore(" ").ifBlank { "Vendor" }}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Live Cameroon package tracker & vendor dispatch board",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "$activeCount Active",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Live Metrics Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            count = inTransitCount,
                            label = "In Transit",
                            accent = StatusInTransit,
                            onClick = { onStatusFilterChange("ACTIVE") },
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            count = outForDeliveryCount,
                            label = "Out Now",
                            accent = StatusOutForDelivery,
                            onClick = { onStatusFilterChange(PackageStatus.OUT_FOR_DELIVERY.name) },
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            count = if (delayedCount > 0) delayedCount else deliveredCount,
                            label = if (delayedCount > 0) "Delayed" else "Delivered",
                            accent = if (delayedCount > 0) StatusDelayed else StatusDelivered,
                            onClick = {
                                onStatusFilterChange(
                                    if (delayedCount > 0) PackageStatus.DELAYED.name
                                    else PackageStatus.DELIVERED.name
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Tracking Search Input
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                "Search tracking ID, sender, receiver, phone or city...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search shipments")
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shipment_search_input")
                    )
                }

                // Status Filter Chips
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(filters) { (key, label) ->
                            val selected = statusFilter == key
                            val countBadge = when (key) {
                                "ACTIVE" -> activeCount
                                "ALL" -> allPackages.size
                                else -> allPackages.count { it.status == key }
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onStatusFilterChange(key) },
                                label = {
                                    Text(if (countBadge > 0) "$label ($countBadge)" else label)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("filter_chip_${key.lowercase()}")
                            )
                        }
                    }
                }

                // Section Title + Sort Selector
                if (allPackages.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$sectionLabel (${filteredPackages.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Box {
                                TextButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.testTag("sort_shipments_button")
                                ) {
                                    Icon(
                                        Icons.Default.SwapVert,
                                        contentDescription = "Sort shipments",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = when (sortOrder) {
                                            "SENT" -> "Sent Date"
                                            "PROGRESS" -> "Route Progress"
                                            else -> "Recent Updates"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Recent Updates") },
                                        onClick = {
                                            onSortOrderChange("UPDATED")
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sent Date") },
                                        onClick = {
                                            onSortOrderChange("SENT")
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Closest to Delivery") },
                                        onClick = {
                                            onSortOrderChange("PROGRESS")
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Empty State or Shipments List
                if (allPackages.isEmpty()) {
                    item {
                        EmptyShipmentsCard(onCreatePackage = onCreatePackage)
                    }
                } else if (filteredPackages.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (statusFilter == "ACTIVE" && searchQuery.isBlank()) {
                                        "All shipments delivered"
                                    } else {
                                        "No matching shipments"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (statusFilter == "ACTIVE" && searchQuery.isBlank()) {
                                        "Switch to All or Delivered to review completed parcels, or dispatch a new shipment."
                                    } else {
                                        "Try clearing your search or switching status filters."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (statusFilter != "ALL") {
                                    Spacer(Modifier.height(12.dp))
                                    TextButton(onClick = { onStatusFilterChange("ALL") }) {
                                        Text("View All Shipments")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredPackages, key = { it.id }) { pkg ->
                        PackageShipmentCard(
                            pkg = pkg,
                            onClick = { onOpenPackage(pkg.id) },
                            onCopyTrackingId = {
                                clipboardManager.setText(AnnotatedString(pkg.trackingCode))
                                onCopyTrackingId(pkg.trackingCode)
                            },
                            onCallSender = { dialPhone(context, pkg.senderPhone) },
                            onCallReceiver = { dialPhone(context, pkg.receiverPhone) },
                            onShare = { shareTrackingSummary(context, pkg) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    count: Int,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PackageShipmentCard(
    pkg: PackageItem,
    onClick: () -> Unit,
    onCopyTrackingId: () -> Unit,
    onCallSender: () -> Unit,
    onCallReceiver: () -> Unit,
    onShare: () -> Unit
) {
    val status = pkg.parsedStatus()
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("package_card_${pkg.trackingCode}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Row: Prominent Tracking ID Pill (with Copy) + Current Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCopyTrackingId)
                        .testTag("copy_tracking_${pkg.trackingCode}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = pkg.trackingCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy tracking ID ${pkg.trackingCode}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pkg.carrierGpsActive) {
                        Surface(
                            color = StatusDelivered.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GpsFixed,
                                    contentDescription = "Carrier GPS live",
                                    tint = StatusDelivered,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "GPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusDelivered
                                )
                            }
                        }
                    }
                    StatusPillBadge(status = status)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Package Title + Sent Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pkg.itemTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = formatTimestamp(pkg.sentAt ?: pkg.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Dedicated Sender & Receiver Details Side-by-Side Panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                PartySummaryBox(
                    role = "SENDER",
                    name = pkg.senderName,
                    business = pkg.senderBusiness,
                    phone = pkg.senderPhone,
                    location = pkg.originDisplay(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 26.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "to",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                PartySummaryBox(
                    role = "RECEIVER",
                    name = pkg.receiverName,
                    business = "",
                    phone = pkg.receiverPhone,
                    location = pkg.destinationDisplay(),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            RouteProgressStrip(progress = pkg.routeProgress, status = status)
            Spacer(Modifier.height(8.dp))

            // Live Checkpoint & Carrier/COD Metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = pkg.currentLocation,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = buildString {
                            append(pkg.carrier)
                            if (pkg.codAmountXaf > 0L) {
                                append(" · ")
                                append(formatXaf(pkg.codAmountXaf))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Quick Action Bar: Call Sender, Call Receiver, Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCallSender,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("call_sender_${pkg.trackingCode}")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sender", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onCallReceiver,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("call_receiver_${pkg.trackingCode}")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Receiver", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_pkg_${pkg.trackingCode}")
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Share",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PartySummaryBox(
    role: String,
    name: String,
    business: String,
    phone: String,
    location: String,
    accent: Color,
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
                    imageVector = if (business.isNotBlank()) Icons.Default.Storefront else Icons.Default.Person,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = role,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (business.isNotBlank()) {
                Text(
                    text = business,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = phone,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = location,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyShipmentsCard(
    onCreatePackage: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_parcels_1796872483272),
                contentDescription = "No packages tracked yet",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Dispatch Your First Parcel",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Add a Cameroon shipment with sender & receiver contacts to track live routes, update checkpoints, and alert customers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onCreatePackage,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("empty_create_shipment_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("New Shipment")
            }
        }
    }
}
