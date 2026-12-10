package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PackageRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun packagesCollection(uid: String) =
        db.collection("users").document(uid).collection("packages")

    private fun alertsCollection(uid: String) =
        db.collection("users").document(uid).collection("alerts")

    fun observePackages(userId: String): Flow<List<PackageItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/packages"
        emitAll(
            packagesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PackageItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTrackingEvents(userId: String, packageId: String): Flow<List<TrackingEventItem>> = flow {
        require(userId.isNotBlank() && packageId.isNotBlank()) { "User ID and Package ID must not be blank" }
        val path = "users/$userId/packages/$packageId/events"
        emitAll(
            packagesCollection(userId)
                .document(packageId)
                .collection("events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrackingEventItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAlerts(userId: String): Flow<List<StatusAlertItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/alerts"
        emitAll(
            alertsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StatusAlertItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createPackage(input: CreatePackageInput): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages"
        return try {
            val uid = requireUserId()
            val trackingCode = input.trackingCode.trim().take(32)
            val itemTitle = input.itemTitle.trim().take(120)
            val carrier = input.carrier.trim().ifBlank { "Moto Express" }.take(60)
            val paymentMethod = input.paymentMethod.trim().ifBlank { "Cash on Delivery" }.take(40)
            val codAmount = input.codAmountXaf.coerceIn(0L, 50_000_000L)
            val senderName = input.senderName.trim().take(80)
            val senderPhone = input.senderPhone.trim().take(30)
            val senderBusiness = input.senderBusiness.trim().take(80)
            val receiverName = input.receiverName.trim().take(80)
            val receiverPhone = input.receiverPhone.trim().take(30)
            val notes = input.notes.trim().take(300)

            require(trackingCode.length >= 3) { "Tracking code must be at least 3 characters." }
            require(itemTitle.isNotEmpty()) { "Package item description is required." }
            require(senderName.isNotEmpty()) { "Sender name is required." }
            require(senderPhone.length >= 4) { "Sender phone number is required." }
            require(receiverName.isNotEmpty()) { "Receiver name is required." }
            require(receiverPhone.length >= 4) { "Receiver phone number is required." }

            val originHub = CameroonLocations.findHubByName(input.originCity)
            val destHub = CameroonLocations.findHubByName(input.destinationCity)
            val originQuarter = input.originQuarter.trim().take(100)
            val originLandmark = input.originLandmark.trim().take(140)
            val destQuarter = input.destinationQuarter.trim().take(100)
            val destLandmark = input.destinationLandmark.trim().take(140)

            // Offset intra-city destination slightly so map route renders clearly
            val destLat = if (originHub.id == destHub.id) destHub.lat + 0.032 else destHub.lat
            val destLng = if (originHub.id == destHub.id) destHub.lng + 0.028 else destHub.lng

            val startLocationLabel = if (originQuarter.isNotBlank()) {
                "${originHub.name} · $originQuarter"
            } else {
                originHub.name
            }.take(120)

            val pkgRef = packagesCollection(uid).document()
            docPath = pkgRef.path
            val eventRef = pkgRef.collection("events").document()
            val alertRef = alertsCollection(uid).document()

            val packagePayload = mapOf(
                "userId" to uid,
                "trackingCode" to trackingCode,
                "itemTitle" to itemTitle,
                "carrier" to carrier,
                "status" to PackageStatus.PREPARING.name,
                "paymentMethod" to paymentMethod,
                "codAmountXaf" to codAmount,
                "originCity" to originHub.name,
                "originQuarter" to originQuarter,
                "originLandmark" to originLandmark,
                "originLat" to originHub.lat,
                "originLng" to originHub.lng,
                "destinationCity" to destHub.name,
                "destinationQuarter" to destQuarter,
                "destinationLandmark" to destLandmark,
                "destinationLat" to destLat,
                "destinationLng" to destLng,
                "currentLocation" to startLocationLabel,
                "currentLat" to originHub.lat,
                "currentLng" to originHub.lng,
                "routeProgress" to PackageStatus.PREPARING.defaultProgress,
                "senderName" to senderName,
                "senderPhone" to senderPhone,
                "senderBusiness" to senderBusiness,
                "receiverName" to receiverName,
                "receiverPhone" to receiverPhone,
                "notes" to notes,
                "carrierGpsActive" to false,
                "sentAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val initialEventPayload = mapOf(
                "userId" to uid,
                "packageId" to pkgRef.id,
                "status" to PackageStatus.PREPARING.name,
                "location" to startLocationLabel,
                "description" to "Shipment registered by $senderName via $carrier".take(240),
                "lat" to originHub.lat,
                "lng" to originHub.lng,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val initialAlertPayload = mapOf(
                "userId" to uid,
                "packageId" to pkgRef.id,
                "trackingCode" to trackingCode,
                "title" to "Shipment Dispatched · $trackingCode".take(120),
                "message" to "$itemTitle sent from $startLocationLabel to ${destHub.name} for $receiverName.".take(260),
                "status" to PackageStatus.PREPARING.name,
                "unread" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(pkgRef, packagePayload)
            batch.set(eventRef, initialEventPayload)
            batch.set(alertRef, initialAlertPayload)
            batch.commit().await()

            Result.success(pkgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePackageStatus(
        pkg: PackageItem,
        newStatus: PackageStatus,
        checkpointLocation: String,
        progress: Double,
        eventDescription: String,
        updatedNotes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages/${pkg.id}"
        return try {
            val uid = requireUserId()
            require(pkg.id.isNotBlank()) { "Package ID must not be blank." }
            require(pkg.parsedStatus() != PackageStatus.DELIVERED) {
                "Delivered packages are locked and cannot be modified."
            }

            val cleanLocation = checkpointLocation.trim().ifBlank { pkg.currentLocation }.take(120)
            val cleanDesc = eventDescription.trim().ifBlank {
                "Status changed to ${newStatus.displayName} at $cleanLocation"
            }.take(240)
            val cleanNotes = updatedNotes.trim().take(300)
            val clampedProgress = when (newStatus) {
                PackageStatus.DELIVERED -> 1.0
                else -> progress.coerceIn(0.0, 0.99)
            }

            val waypoints = CameroonLocations.buildRouteWaypoints(
                originCity = pkg.originCity,
                originLat = pkg.originLat,
                originLng = pkg.originLng,
                destinationCity = pkg.destinationCity,
                destinationLat = pkg.destinationLat,
                destinationLng = pkg.destinationLng
            )
            val (newLat, newLng) = CameroonLocations.interpolateAlongRoute(waypoints, clampedProgress)

            val pkgRef = packagesCollection(uid).document(pkg.id)
            docPath = pkgRef.path
            val eventRef = pkgRef.collection("events").document()
            val alertRef = alertsCollection(uid).document()

            val updatePayload = buildMap<String, Any> {
                put("status", newStatus.name)
                put("currentLocation", cleanLocation)
                put("currentLat", newLat)
                put("currentLng", newLng)
                put("routeProgress", clampedProgress)
                put("notes", cleanNotes)
                if (newStatus == PackageStatus.DELIVERED) {
                    put("carrierGpsActive", false)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val eventPayload = mapOf(
                "userId" to uid,
                "packageId" to pkg.id,
                "status" to newStatus.name,
                "location" to cleanLocation,
                "description" to cleanDesc,
                "lat" to newLat,
                "lng" to newLng,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val alertPayload = mapOf(
                "userId" to uid,
                "packageId" to pkg.id,
                "trackingCode" to pkg.trackingCode,
                "title" to "${newStatus.shortLabel} · ${pkg.trackingCode}".take(120),
                "message" to "${pkg.itemTitle} is now ${newStatus.displayName} at $cleanLocation.".take(260),
                "status" to newStatus.name,
                "unread" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(pkgRef, updatePayload)
            batch.set(eventRef, eventPayload)
            batch.set(alertRef, alertPayload)
            batch.commit().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCarrierGpsLocation(
        pkg: PackageItem,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        speedKmh: Double,
        bearing: Double,
        keepActive: Boolean,
        recordCheckpointEvent: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages/${pkg.id}"
        return try {
            val uid = requireUserId()
            require(pkg.id.isNotBlank()) { "Package ID must not be blank." }
            require(pkg.parsedStatus() != PackageStatus.DELIVERED) {
                "Delivered packages are locked and cannot stream GPS."
            }

            val cleanLat = lat.coerceIn(-90.0, 90.0)
            val cleanLng = lng.coerceIn(-180.0, 180.0)
            val cleanAccuracy = accuracyMeters.coerceIn(0.0, 100_000.0)
            val cleanSpeed = speedKmh.coerceIn(0.0, 300.0)
            val cleanBearing = bearing.coerceIn(0.0, 360.0)

            val locationLabel = CameroonLocations.describeCarrierGpsLocation(cleanLat, cleanLng).take(120)
            val inCameroon = CameroonLocations.isWithinCameroonBounds(cleanLat, cleanLng)
            val updatedProgress = CameroonLocations.estimateRouteProgressFromGps(
                originLat = pkg.originLat,
                originLng = pkg.originLng,
                destLat = pkg.destinationLat,
                destLng = pkg.destinationLng,
                gpsLat = cleanLat,
                gpsLng = cleanLng,
                fallbackProgress = pkg.routeProgress
            )

            val pkgRef = packagesCollection(uid).document(pkg.id)
            docPath = pkgRef.path

            val gpsPayload = buildMap<String, Any> {
                put("carrierGpsActive", keepActive)
                put("carrierLat", cleanLat)
                put("carrierLng", cleanLng)
                put("carrierAccuracyMeters", cleanAccuracy)
                put("carrierSpeedKmh", cleanSpeed)
                put("carrierBearing", cleanBearing)
                put("carrierGpsUpdatedAt", FieldValue.serverTimestamp())
                put("currentLocation", locationLabel)
                if (inCameroon) {
                    put("currentLat", cleanLat)
                    put("currentLng", cleanLng)
                    put("routeProgress", updatedProgress)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (recordCheckpointEvent) {
                val eventRef = pkgRef.collection("events").document()
                val eventPayload = mapOf(
                    "userId" to uid,
                    "packageId" to pkg.id,
                    "status" to pkg.status,
                    "location" to locationLabel,
                    "description" to "Carrier phone GPS fix shared (${String.format(java.util.Locale.US, "%.4f°, %.4f°", cleanLat, cleanLng)}, ±${cleanAccuracy.toInt()}m)".take(240),
                    "lat" to cleanLat,
                    "lng" to cleanLng,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                batch.update(pkgRef, gpsPayload)
                batch.set(eventRef, eventPayload)
                batch.commit().await()
            } else {
                pkgRef.update(gpsPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun stopCarrierGps(pkg: PackageItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages/${pkg.id}"
        return try {
            val uid = requireUserId()
            require(pkg.id.isNotBlank()) { "Package ID must not be blank." }
            if (pkg.parsedStatus() == PackageStatus.DELIVERED) return Result.success(Unit)
            val pkgRef = packagesCollection(uid).document(pkg.id)
            docPath = pkgRef.path
            pkgRef.update(
                mapOf(
                    "carrierGpsActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePackageDetails(
        pkg: PackageItem,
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
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages/${pkg.id}"
        return try {
            val uid = requireUserId()
            require(pkg.id.isNotBlank()) { "Package ID must not be blank." }
            require(pkg.parsedStatus() != PackageStatus.DELIVERED) {
                "Delivered packages are locked and cannot be edited."
            }
            val cleanTitle = itemTitle.trim().take(120)
            val cleanSenderName = senderName.trim().take(80)
            val cleanSenderPhone = senderPhone.trim().take(30)
            val cleanReceiverName = receiverName.trim().take(80)
            val cleanReceiverPhone = receiverPhone.trim().take(30)
            require(cleanTitle.isNotEmpty()) { "Package description is required." }
            require(cleanSenderName.isNotEmpty()) { "Sender name is required." }
            require(cleanSenderPhone.length >= 4) { "Sender phone is required." }
            require(cleanReceiverName.isNotEmpty()) { "Receiver name is required." }
            require(cleanReceiverPhone.length >= 4) { "Receiver phone is required." }

            val pkgRef = packagesCollection(uid).document(pkg.id)
            docPath = pkgRef.path
            val payload = mapOf(
                "itemTitle" to cleanTitle,
                "carrier" to carrier.trim().ifBlank { pkg.carrier }.take(60),
                "paymentMethod" to paymentMethod.trim().ifBlank { pkg.paymentMethod }.take(40),
                "codAmountXaf" to codAmountXaf.coerceIn(0L, 50_000_000L),
                "originQuarter" to originQuarter.trim().take(100),
                "originLandmark" to originLandmark.trim().take(140),
                "destinationQuarter" to destinationQuarter.trim().take(100),
                "destinationLandmark" to destinationLandmark.trim().take(140),
                "senderName" to cleanSenderName,
                "senderPhone" to cleanSenderPhone,
                "senderBusiness" to senderBusiness.trim().take(80),
                "receiverName" to cleanReceiverName,
                "receiverPhone" to cleanReceiverPhone,
                "notes" to notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pkgRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePackage(packageId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/packages/$packageId"
        return try {
            val uid = requireUserId()
            require(packageId.isNotBlank()) { "Package ID must not be blank." }
            val pkgRef = packagesCollection(uid).document(packageId)
            docPath = pkgRef.path

            val eventsSnapshot = pkgRef.collection("events").get().await()
            val batch = db.batch()
            for (eventDoc in eventsSnapshot.documents) {
                batch.delete(eventDoc.reference)
            }
            batch.delete(pkgRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAlertRead(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID must not be blank." }
            val alertRef = alertsCollection(uid).document(alertId)
            docPath = alertRef.path
            alertRef.update(mapOf("unread" to false)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllAlertsRead(alertIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/alerts"
        return try {
            val resolvedUid = requireUserId()
            if (alertIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            alertIds.forEach { alertId ->
                if (alertId.isNotBlank()) {
                    batch.update(alertsCollection(resolvedUid).document(alertId), mapOf("unread" to false))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
