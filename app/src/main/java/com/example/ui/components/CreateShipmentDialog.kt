package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CameroonLocations
import com.example.data.CreatePackageInput

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateShipmentDialog(
    defaultSenderName: String,
    defaultSenderPhone: String,
    defaultSenderBusiness: String,
    initialOriginCity: String = "Douala",
    initialDestinationCity: String = "Yaoundé",
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CreatePackageInput) -> Unit
) {
    var originCity by remember(initialOriginCity) { mutableStateOf(initialOriginCity) }
    var originQuarter by remember(initialOriginCity) {
        mutableStateOf(CameroonLocations.findHubByName(initialOriginCity).popularQuarters.firstOrNull().orEmpty())
    }
    var originLandmark by remember { mutableStateOf("") }

    var destinationCity by remember(initialDestinationCity) { mutableStateOf(initialDestinationCity) }
    var destinationQuarter by remember(initialDestinationCity) {
        mutableStateOf(CameroonLocations.findHubByName(initialDestinationCity).popularQuarters.firstOrNull().orEmpty())
    }
    var destinationLandmark by remember { mutableStateOf("") }

    var trackingCode by remember(initialOriginCity) {
        mutableStateOf(CameroonLocations.generateTrackingCode(initialOriginCity))
    }
    var itemTitle by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf(CameroonLocations.carriers[1]) }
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

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 740.dp)
                .testTag("create_shipment_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Sticky Dialog Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Package Shipment",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Saves directly to cloud & starts live tracking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { if (!isSubmitting) onDismiss() },
                        modifier = Modifier.testTag("dialog_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close new shipment dialog")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Input Fields
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Live Cameroon Route Summary Banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${originHub.name} → ${destHub.name}",
                                    style = MaterialTheme.typography.titleSmall,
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

                    DialogSectionTitle("Package & Carrier")

                    OutlinedTextField(
                        value = itemTitle,
                        onValueChange = { itemTitle = it.take(120); validationError = null },
                        label = { Text("Package Description *") },
                        placeholder = { Text("e.g., 2x Ankara Dresses, Phone Accessories") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_item_title_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = trackingCode,
                            onValueChange = { trackingCode = it.uppercase().take(32) },
                            label = { Text("Tracking ID *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_tracking_code_input")
                        )
                        IconButton(
                            onClick = { trackingCode = CameroonLocations.generateTrackingCode(originCity) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Generate new tracking ID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CameroonLocations.carriers.forEach { item ->
                            FilterChip(
                                selected = carrier == item,
                                onClick = { carrier = item },
                                label = { Text(item, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CameroonLocations.paymentMethods.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = codAmountText,
                        onValueChange = { raw -> codAmountText = raw.filter(Char::isDigit).take(8) },
                        label = { Text("Declared Value / COD Amount (XAF)") },
                        placeholder = { Text("e.g., 15000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_cod_amount_input")
                    )

                    DialogSectionTitle("Origin & Destination (Cameroon)")

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DialogCityDropdown(
                            label = "From City *",
                            selectedCity = originCity,
                            onCitySelected = { chosen ->
                                originCity = chosen
                                originQuarter = CameroonLocations.findHubByName(chosen).popularQuarters.firstOrNull().orEmpty()
                                trackingCode = CameroonLocations.generateTrackingCode(chosen)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "dialog_origin_city"
                        )
                        DialogCityDropdown(
                            label = "To City *",
                            selectedCity = destinationCity,
                            onCitySelected = { chosen ->
                                destinationCity = chosen
                                destinationQuarter = CameroonLocations.findHubByName(chosen).popularQuarters.firstOrNull().orEmpty()
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "dialog_destination_city"
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = originQuarter,
                            onValueChange = { originQuarter = it.take(100) },
                            label = { Text("Origin Quarter") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = destinationQuarter,
                            onValueChange = { destinationQuarter = it.take(100) },
                            label = { Text("Dest. Quarter") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = originLandmark,
                        onValueChange = { originLandmark = it.take(140) },
                        label = { Text("Origin Landmark (optional)") },
                        placeholder = { Text("e.g., Face Pharmacie Mboppi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = destinationLandmark,
                        onValueChange = { destinationLandmark = it.take(140) },
                        label = { Text("Destination Landmark (optional)") },
                        placeholder = { Text("e.g., Carrefour Bastos, Blue Gate") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    DialogSectionTitle("Sender Details")

                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it.take(80); validationError = null },
                        label = { Text("Sender Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_sender_name_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = senderPhone,
                            onValueChange = { senderPhone = it.take(30); validationError = null },
                            label = { Text("Sender Phone *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_sender_phone_input")
                        )
                        OutlinedTextField(
                            value = senderBusiness,
                            onValueChange = { senderBusiness = it.take(80) },
                            label = { Text("Shop / Store") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    DialogSectionTitle("Receiver Details")

                    OutlinedTextField(
                        value = receiverName,
                        onValueChange = { receiverName = it.take(80); validationError = null },
                        label = { Text("Receiver Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_receiver_name_input")
                    )

                    OutlinedTextField(
                        value = receiverPhone,
                        onValueChange = { receiverPhone = it.take(30); validationError = null },
                        label = { Text("Receiver Phone (+237) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_receiver_phone_input")
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(300) },
                        label = { Text("Delivery Instructions (optional)") },
                        placeholder = { Text("e.g., Fragile parcel, call 15 min before arrival") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (validationError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = validationError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Sticky Bottom Dialog Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("dialog_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            when {
                                itemTitle.isBlank() -> validationError = "Please enter the package description."
                                trackingCode.trim().length < 3 -> validationError = "Tracking ID must be at least 3 characters."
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("dialog_save_shipment_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Saving...")
                        } else {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Shipment")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogCityDropdown(
    label: String,
    selectedCity: String,
    onCitySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedCity,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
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
                    text = { Text("${hub.name} (${hub.region})") },
                    onClick = {
                        onCitySelected(hub.name)
                        expanded = false
                    }
                )
            }
        }
    }
}
