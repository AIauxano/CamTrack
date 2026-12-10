package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PackageItem
import com.example.data.PackageStatus
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTimestamp(timestamp: Timestamp?, pattern: String = "MMM d, HH:mm"): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
}

fun formatXaf(amount: Long): String {
    val formatted = NumberFormat.getNumberInstance(Locale.US).format(amount)
    return "$formatted XAF"
}

fun statusIconFor(status: PackageStatus): ImageVector = when (status) {
    PackageStatus.PREPARING -> Icons.Default.Inventory2
    PackageStatus.PICKED_UP -> Icons.Default.Schedule
    PackageStatus.IN_TRANSIT -> Icons.Default.LocalShipping
    PackageStatus.OUT_FOR_DELIVERY -> Icons.Default.DirectionsBike
    PackageStatus.DELIVERED -> Icons.Default.CheckCircle
    PackageStatus.DELAYED -> Icons.Default.ReportProblem
}

@Composable
fun StatusPillBadge(
    status: PackageStatus,
    modifier: Modifier = Modifier
) {
    val color = statusColorFor(status)
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = statusIconFor(status),
                contentDescription = status.displayName,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

@Composable
fun RouteProgressStrip(
    progress: Double,
    status: PackageStatus,
    modifier: Modifier = Modifier
) {
    val color = statusColorFor(status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(6.dp))
        LinearProgressIndicator(
            progress = { progress.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (status == PackageStatus.DELIVERED) color else MaterialTheme.colorScheme.secondary)
        )
    }
}

fun dialPhone(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}"))
    runCatching { context.startActivity(intent) }
}

fun openSms(context: Context, phone: String, message: String) {
    val clean = phone.trim()
    if (clean.isEmpty()) return
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(clean)}")).apply {
        putExtra("sms_body", message)
    }
    runCatching { context.startActivity(intent) }
}

fun openWhatsApp(context: Context, phone: String, message: String) {
    val digits = phone.filter { it.isDigit() }
    val normalized = when {
        digits.startsWith("237") -> digits
        digits.length == 9 && digits.startsWith("6") -> "237$digits"
        else -> digits
    }
    val uri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}")
    val waIntent = Intent(Intent.ACTION_VIEW, uri)
    val launched = runCatching { context.startActivity(waIntent) }.isSuccess
    if (!launched) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching { context.startActivity(Intent.createChooser(fallback, "Send Tracking Update")) }
    }
}

fun buildGoogleMapsUrl(lat: Double, lng: Double): String {
    return String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)
}

fun shareCarrierGpsToReceiver(
    context: Context,
    pkg: PackageItem,
    viaWhatsApp: Boolean
) {
    val lat = pkg.effectiveLat()
    val lng = pkg.effectiveLng()
    val mapsUrl = buildGoogleMapsUrl(lat, lng)
    val gpsTime = if (pkg.carrierGpsUpdatedAt != null) {
        formatTimestamp(pkg.carrierGpsUpdatedAt, "MMM d, HH:mm:ss")
    } else {
        formatTimestamp(pkg.updatedAt ?: pkg.createdAt, "MMM d, HH:mm")
    }
    val accuracyPart = pkg.carrierAccuracyMeters?.let { " (±${it.toInt()}m)" }.orEmpty()
    val message = buildString {
        append("Hello ${pkg.receiverName}, track your CamTrack package live via carrier GPS!\n")
        append("Tracking ID: ${pkg.trackingCode}\n")
        append("Item: ${pkg.itemTitle}\n")
        append("Status: ${pkg.parsedStatus().displayName}\n")
        append("Carrier: ${pkg.carrier}\n")
        append("Live Position: ${pkg.currentLocation}$accuracyPart\n")
        append("Updated: $gpsTime\n")
        append("Live Map Pin: $mapsUrl")
    }
    if (viaWhatsApp) {
        openWhatsApp(context, pkg.receiverPhone, message)
    } else {
        openSms(context, pkg.receiverPhone, message)
    }
}

fun shareTrackingSummary(context: Context, pkg: PackageItem) {
    val sentStr = formatTimestamp(pkg.sentAt ?: pkg.createdAt, "MMM d, yyyy 'at' HH:mm")
    val codLine = if (pkg.codAmountXaf > 0L) {
        "\nAmount: ${formatXaf(pkg.codAmountXaf)} (${pkg.paymentMethod})"
    } else {
        "\nPayment: ${pkg.paymentMethod}"
    }
    val summary = buildString {
        append("CamTrack Shipment Update\n")
        append("Tracking Code: ${pkg.trackingCode}\n")
        append("Item: ${pkg.itemTitle}\n")
        append("Status: ${pkg.parsedStatus().displayName}\n")
        append("Current Location: ${pkg.currentLocation}\n")
        if (pkg.hasCarrierGpsFix()) {
            append("Carrier Live GPS: ${buildGoogleMapsUrl(pkg.effectiveLat(), pkg.effectiveLng())}\n")
        }
        append("Route: ${pkg.originDisplay()} → ${pkg.destinationDisplay()}\n")
        append("Sent: $sentStr\n")
        append("Carrier: ${pkg.carrier}")
        append(codLine)
        append("\nSender: ${pkg.senderName} (${pkg.senderPhone})")
        append("\nReceiver: ${pkg.receiverName} (${pkg.receiverPhone})")
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "CamTrack ${pkg.trackingCode}")
        putExtra(Intent.EXTRA_TEXT, summary)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "Share Tracking Update"))
    }
}

fun openExternalMaps(context: Context, lat: Double, lng: Double, label: String) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    runCatching { context.startActivity(intent) }
}
