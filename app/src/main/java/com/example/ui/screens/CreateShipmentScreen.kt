package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CameroonLocations
import com.example.data.CreatePackageInput

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateShipmentScreen(
    defaultSenderName: String,
    defaultSenderPhone: String,
    defaultSenderBusiness: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmit: (CreatePackageInput) -> Unit
) {
    BackHandler(onBack = onBack)

    var originCity by remember { mutableStateOf("Douala") }
    var originQuarter by remember { mutableStateOf("Mboppi") }
    var originLandmark by remember { mutableStateOf("") }

    var destinationCity by remember { mutableStateOf("Yaoundé") }
    var destinationQuarter by remember { mutableStateOf("Mokolo") }
    var destinationLandmark by remember { mutableStateOf("") }

    var trackingCode by remember { mutableStateOf(CameroonLocations.generateTrackingCode("Douala")) }
    var itemTitle by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf(CameroonLocations.carriers[1]) } // Général Express
    var paymentMethod by remember { mutableStateOf(CameroonLocations.paymentMethods[0]) }
    var codAmountText by remember { mutableStateOf("") }

    var senderName by remember { mutableStateOf(defaultSenderName) }
    var senderPhone by remember { mutableStateOf(defaultSenderPhone.ifBlank { "+237 " }) }
    var senderBusiness by remember { mutableStateOf(defaultSenderBusiness) }

    var receiverName by remember { mutableStateOf("") }
    var receiverPhone by remember { mutableStateOf("+237 ") }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val originHub = remember(originCity) { CameroonLocations.findHubByName(originCity) }
    val destHub = remember(destinationCity) { CameroonLocations.findHubByName(destinationCity) }
    val previewWaypoints = remember(originHub, destHub) {
        CameroonLocations.buildRouteWaypoints(
            originHub.name, originHub.lat, originHub.lng,
            destHub.name, destHub.lat, destHub.lng
        )
    }
    val distanceKm = remember(previewWaypoints) { CameroonLocations.routeDistanceKm(previewWaypoints) }
    val etaText = remember(distanceKm, carrier) { CameroonLocations.estimatedTravelText(distanceKm, carrier) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dispatch New Parcel", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("create_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel dispatch")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Route Preview Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Route,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${originHub.name} → ${destHub.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Est. $distanceKm km • $etaText via $carrier",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Section 1: Package Details
            FormSectionCard(title = "1. Package & Courier") {
                OutlinedTextField(
                    value = itemTitle,
                    onValueChange = { itemTitle = it.take(120); validationError = null },
                    label = { Text("Package Description *") },
                    placeholder = { Text("e.g., 3x Ladies Handbags, Phone Charger") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_item_title")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = trackingCode,
                        onValueChange = { trackingCode = it.uppercase().take(32) },
                        label = { Text("Tracking Code *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_tracking_code")
                    )
                    IconButton(
                        onClick = { trackingCode = CameroonLocations.generateTrackingCode(originCity) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Regenerate tracking code",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = "Carrier / Agency",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CameroonLocations.carriers.forEach { item ->
                        FilterChip(
                            selected = carrier == item,
                            onClick = { carrier = item },
                            label = { Text(item) }
                        )
                    }
                }

                Text(
                    text = "Payment & Value (XAF / FCFA)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CameroonLocations.paymentMethods.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method) }
                        )
                    }
                }

                OutlinedTextField(
                    value = codAmountText,
                    onValueChange = { raw -> codAmountText = raw.filter { it.isDigit() }.take(8) },
                    label = { Text("Declared Value or COD Amount (XAF)") },
                    placeholder = { Text("e.g., 15000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cod_amount")
                )
            }

            // Section 2: Origin (Where Sent)
            FormSectionCard(title = "2. Where It Was Sent (Origin)") {
                CameroonCityPicker(
                    label = "Origin City *",
                    selectedCity = originCity,
                    onCitySelected = { chosen ->
                        originCity = chosen
                        originQuarter = CameroonLocations.findHubByName(chosen).popularQuarters.firstOrNull().orEmpty()
                        trackingCode = CameroonLocations.generateTrackingCode(chosen)
                    },
                    testTag = "origin_city_picker"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    originHub.popularQuarters.forEach { q ->
                        FilterChip(
                            selected = originQuarter == q,
                            onClick = { originQuarter = q },
                            label = { Text(q, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                OutlinedTextField(
                    value = originQuarter,
                    onValueChange = { originQuarter = it.take(100) },
                    label = { Text("Origin Quarter / Market") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = originLandmark,
                    onValueChange = { originLandmark = it.take(140) },
                    label = { Text("Origin Landmark (optional)") },
                    placeholder = { Text("e.g., Face Boulangerie Saker") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Section 3: Destination
            FormSectionCard(title = "3. Destination") {
                CameroonCityPicker(
                    label = "Destination City *",
                    selectedCity = destinationCity,
                    onCitySelected = { chosen ->
                        destinationCity = chosen
                        destinationQuarter = CameroonLocations.findHubByName(chosen).popularQuarters.firstOrNull().orEmpty()
                    },
                    testTag = "destination_city_picker"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    destHub.popularQuarters.forEach { q ->
                        FilterChip(
                            selected = destinationQuarter == q,
                            onClick = { destinationQuarter = q },
                            label = { Text(q, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                OutlinedTextField(
                    value = destinationQuarter,
                    onValueChange = { destinationQuarter = it.take(100) },
                    label = { Text("Destination Quarter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destinationLandmark,
                    onValueChange = { destinationLandmark = it.take(140) },
                    label = { Text("Destination Landmark / Directions") },
                    placeholder = { Text("e.g., Carrefour Bastos, Blue Gate") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Section 4: Sender & Receiver Contact Details
            FormSectionCard(title = "4. Sender Contact Details") {
                OutlinedTextField(
                    value = senderName,
                    onValueChange = { senderName = it.take(80); validationError = null },
                    label = { Text("Sender Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_sender_name")
                )
                OutlinedTextField(
                    value = senderPhone,
                    onValueChange = { senderPhone = it.take(30); validationError = null },
                    label = { Text("Sender Phone (+237) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_sender_phone")
                )
                OutlinedTextField(
                    value = senderBusiness,
                    onValueChange = { senderBusiness = it.take(80) },
                    label = { Text("Shop / Online Store Name (optional)") },
                    placeholder = { Text("e.g., Amina Mode Douala") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FormSectionCard(title = "5. Receiver Contact Details") {
                OutlinedTextField(
                    value = receiverName,
                    onValueChange = { receiverName = it.take(80); validationError = null },
                    label = { Text("Receiver Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_receiver_name")
                )
                OutlinedTextField(
                    value = receiverPhone,
                    onValueChange = { receiverPhone = it.take(30); validationError = null },
                    label = { Text("Receiver Phone (+237) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_receiver_phone")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Delivery Instructions (optional)") },
                    placeholder = { Text("e.g., Fragile item, call before arrival") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    when {
                        itemTitle.isBlank() -> validationError = "Please enter what is inside the package."
                        trackingCode.trim().length < 3 -> validationError = "Tracking code must be at least 3 characters."
                        senderName.isBlank() -> validationError = "Please enter the sender's name."
                        senderPhone.trim().length < 6 -> validationError = "Please enter a valid sender phone number."
                        receiverName.isBlank() -> validationError = "Please enter the receiver's name."
                        receiverPhone.trim().length < 6 -> validationError = "Please enter a valid receiver phone number."
                        else -> {
                            validationError = null
                            onSubmit(
                                CreatePackageInput(
                                    trackingCode = trackingCode.trim(),
                                    itemTitle = itemTitle.trim(),
                                    carrier = carrier,
                                    paymentMethod = paymentMethod,
                                    codAmountXaf = codAmountText.toLongOrNull() ?: 0L,
                                    originCity = originCity,
                                    originQuarter = originQuarter.trim(),
                                    originLandmark = originLandmark.trim(),
                                    destinationCity = destinationCity,
                                    destinationQuarter = destinationQuarter.trim(),
                                    destinationLandmark = destinationLandmark.trim(),
                                    senderName = senderName.trim(),
                                    senderPhone = senderPhone.trim(),
                                    senderBusiness = senderBusiness.trim(),
                                    receiverName = receiverName.trim(),
                                    receiverPhone = receiverPhone.trim(),
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("submit_shipment_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Dispatching...")
                } else {
                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Dispatch & Start Live Tracking", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameroonCityPicker(
    label: String,
    selectedCity: String,
    onCitySelected: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedCity,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            CameroonLocations.hubs.forEach { hub ->
                DropdownMenuItem(
                    text = {
                        Text("${hub.name} (${hub.region})")
                    },
                    onClick = {
                        onCitySelected(hub.name)
                        expanded = false
                    }
                )
            }
        }
    }
}
