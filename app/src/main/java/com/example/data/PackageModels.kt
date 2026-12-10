package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PackageStatus(
    val displayName: String,
    val shortLabel: String,
    val defaultProgress: Double
) {
    PREPARING("Preparing at Vendor", "Preparing", 0.08),
    PICKED_UP("Picked Up by Courier", "Picked Up", 0.24),
    IN_TRANSIT("In Transit", "In Transit", 0.56),
    OUT_FOR_DELIVERY("Out for Delivery", "Out for Delivery", 0.85),
    DELIVERED("Delivered", "Delivered", 1.0),
    DELAYED("Delayed on Route", "Delayed", 0.48);

    fun nextStatus(): PackageStatus? = when (this) {
        PREPARING -> PICKED_UP
        PICKED_UP -> IN_TRANSIT
        IN_TRANSIT -> OUT_FOR_DELIVERY
        OUT_FOR_DELIVERY -> DELIVERED
        DELAYED -> IN_TRANSIT
        DELIVERED -> null
    }

    companion object {
        fun fromRaw(raw: String?): PackageStatus {
            return entries.firstOrNull { it.name == raw } ?: PREPARING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PackageItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackingCode: String = "",
    val itemTitle: String = "",
    val carrier: String = "",
    val status: String = PackageStatus.PREPARING.name,
    val paymentMethod: String = "Cash on Delivery",
    val codAmountXaf: Long = 0L,
    val originCity: String = "Douala",
    val originQuarter: String = "",
    val originLandmark: String = "",
    val originLat: Double = 4.0511,
    val originLng: Double = 9.7679,
    val destinationCity: String = "Yaoundé",
    val destinationQuarter: String = "",
    val destinationLandmark: String = "",
    val destinationLat: Double = 3.8480,
    val destinationLng: Double = 11.5021,
    val currentLocation: String = "",
    val currentLat: Double = 4.0511,
    val currentLng: Double = 9.7679,
    val routeProgress: Double = 0.08,
    val senderName: String = "",
    val senderPhone: String = "",
    val senderBusiness: String = "",
    val receiverName: String = "",
    val receiverPhone: String = "",
    val notes: String = "",
    val carrierGpsActive: Boolean = false,
    val carrierLat: Double? = null,
    val carrierLng: Double? = null,
    val carrierAccuracyMeters: Double? = null,
    val carrierSpeedKmh: Double? = null,
    val carrierBearing: Double? = null,
    val carrierGpsUpdatedAt: Timestamp? = null,
    @ServerTimestamp val sentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): PackageStatus = PackageStatus.fromRaw(status)

    fun hasCarrierGpsFix(): Boolean = carrierLat != null && carrierLng != null

    fun effectiveLat(): Double = carrierLat ?: currentLat

    fun effectiveLng(): Double = carrierLng ?: currentLng

    fun originDisplay(): String =
        if (originQuarter.isNotBlank()) "$originCity · $originQuarter" else originCity

    fun destinationDisplay(): String =
        if (destinationQuarter.isNotBlank()) "$destinationCity · $destinationQuarter" else destinationCity
}

@Keep
@IgnoreExtraProperties
data class TrackingEventItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageId: String = "",
    val status: String = PackageStatus.PREPARING.name,
    val location: String = "",
    val description: String = "",
    val lat: Double = 4.0511,
    val lng: Double = 9.7679,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedStatus(): PackageStatus = PackageStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class StatusAlertItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageId: String = "",
    val trackingCode: String = "",
    val title: String = "",
    val message: String = "",
    val status: String = PackageStatus.PREPARING.name,
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedStatus(): PackageStatus = PackageStatus.fromRaw(status)
}

data class CreatePackageInput(
    val trackingCode: String,
    val itemTitle: String,
    val carrier: String,
    val paymentMethod: String,
    val codAmountXaf: Long,
    val originCity: String,
    val originQuarter: String,
    val originLandmark: String,
    val destinationCity: String,
    val destinationQuarter: String,
    val destinationLandmark: String,
    val senderName: String,
    val senderPhone: String,
    val senderBusiness: String,
    val receiverName: String,
    val receiverPhone: String,
    val notes: String
)
