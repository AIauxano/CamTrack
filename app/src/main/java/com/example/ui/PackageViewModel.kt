package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CreatePackageInput
import com.example.data.PackageItem
import com.example.data.PackageRepository
import com.example.data.PackageStatus
import com.example.data.StatusAlertItem
import com.example.data.TrackingEventItem
import com.example.location.CarrierGpsFix
import com.example.location.CarrierLocationTracker
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PushNotificationEvent(
    val id: Int,
    val title: String,
    val body: String
)

data class CarrierGpsBroadcastState(
    val activePackageId: String? = null,
    val isAcquiringFix: Boolean = false,
    val isSendingPing: Boolean = false,
    val lastFix: CarrierGpsFix? = null,
    val pingsSent: Int = 0,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PackageViewModel(
    private val repository: PackageRepository,
    private val locationTracker: CarrierLocationTracker,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedPackageId = MutableStateFlow<String?>(null)
    val selectedPackageId: StateFlow<String?> = _selectedPackageId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow<String>("ACTIVE")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow<String>("UPDATED")
    val sortOrder: StateFlow<String> = _sortOrder.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _userFeedback = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val userFeedback: SharedFlow<String> = _userFeedback.asSharedFlow()

    private val _notificationEvents = MutableSharedFlow<PushNotificationEvent>(extraBufferCapacity = 16)
    val notificationEvents: SharedFlow<PushNotificationEvent> = _notificationEvents.asSharedFlow()

    // Remember vendor defaults for rapid consecutive dispatches
    private val _lastSenderName = MutableStateFlow("")
    val lastSenderName: StateFlow<String> = _lastSenderName.asStateFlow()

    private val _lastSenderPhone = MutableStateFlow("+237 ")
    val lastSenderPhone: StateFlow<String> = _lastSenderPhone.asStateFlow()

    private val _lastSenderBusiness = MutableStateFlow("")
    val lastSenderBusiness: StateFlow<String> = _lastSenderBusiness.asStateFlow()

    private val _carrierGpsState = MutableStateFlow(CarrierGpsBroadcastState())
    val carrierGpsState: StateFlow<CarrierGpsBroadcastState> = _carrierGpsState.asStateFlow()

    private var carrierGpsJob: Job? = null

    private var initialSnapshotLoaded = false
    private val knownPackageStates = mutableMapOf<String, Triple<String, String, Boolean>>()

    val packagesState: StateFlow<UiState<List<PackageItem>>> = repository.observePackages(currentUserId)
        .onEach { packages ->
            detectAndEmitStatusNotifications(packages)
            // Stop local GPS broadcast if the tracked package was delivered or deleted
            val activeGpsPkgId = _carrierGpsState.value.activePackageId
            if (activeGpsPkgId != null) {
                val trackedPkg = packages.firstOrNull { it.id == activeGpsPkgId }
                if (trackedPkg == null || trackedPkg.parsedStatus() == PackageStatus.DELIVERED) {
                    carrierGpsJob?.cancel()
                    carrierGpsJob = null
                    _carrierGpsState.value = CarrierGpsBroadcastState()
                }
            }
        }
        .map<List<PackageItem>, UiState<List<PackageItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing packages", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync packages."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val selectedPackageEvents: StateFlow<UiState<List<TrackingEventItem>>> = _selectedPackageId
        .flatMapLatest { pkgId ->
            if (pkgId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeTrackingEvents(currentUserId, pkgId)
                    .map<List<TrackingEventItem>, UiState<List<TrackingEventItem>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing tracking events", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Unable to load timeline."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val alertsState: StateFlow<UiState<List<StatusAlertItem>>> = repository.observeAlerts(currentUserId)
        .map<List<StatusAlertItem>, UiState<List<StatusAlertItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing alerts", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to load alerts."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private fun detectAndEmitStatusNotifications(packages: List<PackageItem>) {
        if (!initialSnapshotLoaded) {
            packages.forEach { pkg ->
                knownPackageStates[pkg.id] = Triple(pkg.status, pkg.currentLocation, pkg.carrierGpsActive)
            }
            initialSnapshotLoaded = true
            return
        }

        packages.forEach { pkg ->
            val previous = knownPackageStates[pkg.id]
            val current = Triple(pkg.status, pkg.currentLocation, pkg.carrierGpsActive)
            if (previous == null) {
                // Newly dispatched package
                _notificationEvents.tryEmit(
                    PushNotificationEvent(
                        id = pkg.id.hashCode(),
                        title = "Dispatched · ${pkg.trackingCode}",
                        body = "${pkg.itemTitle} sent from ${pkg.originDisplay()} to ${pkg.destinationDisplay()}."
                    )
                )
            } else {
                val (prevStatus, prevLoc, prevGpsActive) = previous
                when {
                    prevStatus != pkg.status -> {
                        val statusObj = pkg.parsedStatus()
                        _notificationEvents.tryEmit(
                            PushNotificationEvent(
                                id = (pkg.id + pkg.status + pkg.currentLocation).hashCode(),
                                title = "${statusObj.shortLabel} · ${pkg.trackingCode}",
                                body = "${pkg.itemTitle} is now ${statusObj.displayName} at ${pkg.currentLocation}."
                            )
                        )
                    }
                    !prevGpsActive && pkg.carrierGpsActive -> {
                        _notificationEvents.tryEmit(
                            PushNotificationEvent(
                                id = (pkg.id + "_gps_live").hashCode(),
                                title = "Carrier GPS Live · ${pkg.trackingCode}",
                                body = "${pkg.carrier} is now sharing real-time phone GPS location for ${pkg.itemTitle}."
                            )
                        )
                    }
                    prevLoc != pkg.currentLocation && !pkg.currentLocation.startsWith("Carrier GPS") -> {
                        val statusObj = pkg.parsedStatus()
                        _notificationEvents.tryEmit(
                            PushNotificationEvent(
                                id = (pkg.id + pkg.currentLocation).hashCode(),
                                title = "${statusObj.shortLabel} · ${pkg.trackingCode}",
                                body = "${pkg.itemTitle} reached ${pkg.currentLocation}."
                            )
                        )
                    }
                }
            }
            knownPackageStates[pkg.id] = current
        }
    }

    fun selectPackage(packageId: String?) {
        _selectedPackageId.value = packageId
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(filter: String) {
        _statusFilter.value = filter
    }

    fun setSortOrder(order: String) {
        _sortOrder.value = order
    }

    fun notifyUser(message: String) {
        _userFeedback.tryEmit(message)
    }

    fun createPackage(
        input: CreatePackageInput,
        onCreated: (String) -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createPackage(input)
            _isSubmitting.value = false
            result.fold(
                onSuccess = { newId ->
                    _lastSenderName.value = input.senderName.trim()
                    _lastSenderPhone.value = input.senderPhone.trim()
                    _lastSenderBusiness.value = input.senderBusiness.trim()
                    _userFeedback.tryEmit("Shipment ${input.trackingCode} created & live tracking active.")
                    onCreated(newId)
                },
                onFailure = { error ->
                    _userFeedback.tryEmit(error.localizedMessage ?: "Failed to create shipment.")
                }
            )
        }
    }

    fun updatePackageStatus(
        pkg: PackageItem,
        newStatus: PackageStatus,
        checkpointLocation: String,
        progress: Double,
        description: String,
        notes: String,
        onUpdated: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updatePackageStatus(
                pkg = pkg,
                newStatus = newStatus,
                checkpointLocation = checkpointLocation,
                progress = progress,
                eventDescription = description,
                updatedNotes = notes
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _userFeedback.tryEmit("Updated to ${newStatus.shortLabel} · $checkpointLocation")
                    onUpdated()
                },
                onFailure = { error ->
                    _userFeedback.tryEmit(error.localizedMessage ?: "Unable to update status.")
                }
            )
        }
    }

    fun updatePackageDetails(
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
        notes: String,
        onSaved: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updatePackageDetails(
                pkg = pkg,
                itemTitle = itemTitle,
                carrier = carrier,
                paymentMethod = paymentMethod,
                codAmountXaf = codAmountXaf,
                originQuarter = originQuarter,
                originLandmark = originLandmark,
                destinationQuarter = destinationQuarter,
                destinationLandmark = destinationLandmark,
                senderName = senderName,
                senderPhone = senderPhone,
                senderBusiness = senderBusiness,
                receiverName = receiverName,
                receiverPhone = receiverPhone,
                notes = notes
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _userFeedback.tryEmit("Shipment details updated.")
                    onSaved()
                },
                onFailure = { error ->
                    _userFeedback.tryEmit(error.localizedMessage ?: "Unable to save shipment details.")
                }
            )
        }
    }

    fun deletePackage(packageId: String, onDeleted: () -> Unit) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deletePackage(packageId)
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    if (_selectedPackageId.value == packageId) {
                        _selectedPackageId.value = null
                    }
                    _userFeedback.tryEmit("Shipment deleted.")
                    onDeleted()
                },
                onFailure = { error ->
                    _userFeedback.tryEmit(error.localizedMessage ?: "Unable to delete shipment.")
                }
            )
        }
    }

    fun markAlertRead(alertId: String) {
        viewModelScope.launch {
            repository.markAlertRead(alertId)
        }
    }

    fun markAllAlertsRead(alerts: List<StatusAlertItem>) {
        val unreadIds = alerts.filter { it.unread }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            val result = repository.markAllAlertsRead(unreadIds)
            result.onSuccess {
                _userFeedback.tryEmit("All alerts marked as read.")
            }
        }
    }

    fun startCarrierGpsBroadcast(pkg: PackageItem) {
        if (pkg.parsedStatus() == PackageStatus.DELIVERED) {
            _userFeedback.tryEmit("Delivered packages are locked and do not broadcast GPS.")
            return
        }
        if (!locationTracker.hasLocationPermission()) {
            _carrierGpsState.value = _carrierGpsState.value.copy(
                errorMessage = "Grant Location permission to broadcast carrier phone GPS."
            )
            return
        }
        if (!locationTracker.isLocationEnabled()) {
            val msg = "Turn on phone GPS / Location in device settings to share live location."
            _carrierGpsState.value = _carrierGpsState.value.copy(errorMessage = msg)
            _userFeedback.tryEmit(msg)
            return
        }

        // If broadcasting on another shipment, stop it cleanly first
        val previousPkgId = _carrierGpsState.value.activePackageId
        if (previousPkgId != null && previousPkgId != pkg.id) {
            val prevPkg = (packagesState.value as? UiState.Success)?.data?.firstOrNull { it.id == previousPkgId }
            if (prevPkg != null) {
                viewModelScope.launch { repository.stopCarrierGps(prevPkg) }
            }
        }

        carrierGpsJob?.cancel()
        _carrierGpsState.value = CarrierGpsBroadcastState(
            activePackageId = pkg.id,
            isAcquiringFix = true,
            pingsSent = 0,
            errorMessage = null
        )
        _userFeedback.tryEmit("Starting carrier phone GPS for ${pkg.trackingCode}...")

        carrierGpsJob = viewModelScope.launch {
            var fixCount = 0
            try {
                locationTracker.observeCarrierGps(intervalMillis = 5_000L, minDistanceMeters = 8f)
                    .collect { fix ->
                        val latestPkg = (packagesState.value as? UiState.Success)?.data
                            ?.firstOrNull { it.id == pkg.id } ?: pkg
                        if (latestPkg.parsedStatus() == PackageStatus.DELIVERED) {
                            carrierGpsJob?.cancel()
                            _carrierGpsState.value = CarrierGpsBroadcastState()
                            return@collect
                        }
                        val isFirstFix = fixCount == 0
                        val result = repository.updateCarrierGpsLocation(
                            pkg = latestPkg,
                            lat = fix.lat,
                            lng = fix.lng,
                            accuracyMeters = fix.accuracyMeters,
                            speedKmh = fix.speedKmh,
                            bearing = fix.bearing,
                            keepActive = true,
                            recordCheckpointEvent = isFirstFix
                        )
                        result.fold(
                            onSuccess = {
                                fixCount += 1
                                _carrierGpsState.value = CarrierGpsBroadcastState(
                                    activePackageId = pkg.id,
                                    isAcquiringFix = false,
                                    lastFix = fix,
                                    pingsSent = fixCount,
                                    errorMessage = null
                                )
                                if (isFirstFix) {
                                    _userFeedback.tryEmit("Live carrier GPS active for ${pkg.trackingCode} (±${fix.accuracyMeters.toInt()}m)")
                                }
                            },
                            onFailure = { err ->
                                _carrierGpsState.value = _carrierGpsState.value.copy(
                                    isAcquiringFix = false,
                                    errorMessage = err.localizedMessage ?: "Failed to sync GPS fix."
                                )
                            }
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Unable to read phone GPS location."
                Log.w(TAG, "Carrier GPS broadcast stopped with error", e)
                _carrierGpsState.value = CarrierGpsBroadcastState(errorMessage = msg)
                _userFeedback.tryEmit(msg)
            }
        }
    }

    fun stopCarrierGpsBroadcast(pkg: PackageItem? = null) {
        val targetId = pkg?.id ?: _carrierGpsState.value.activePackageId
        carrierGpsJob?.cancel()
        carrierGpsJob = null
        _carrierGpsState.value = CarrierGpsBroadcastState()

        val targetPkg = pkg ?: (packagesState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == targetId }
        if (targetPkg != null && targetPkg.parsedStatus() != PackageStatus.DELIVERED) {
            viewModelScope.launch {
                val res = repository.stopCarrierGps(targetPkg)
                res.onSuccess {
                    _userFeedback.tryEmit("Carrier GPS broadcast paused for ${targetPkg.trackingCode}.")
                }
            }
        }
    }

    fun sendSingleCarrierGpsPing(pkg: PackageItem) {
        if (pkg.parsedStatus() == PackageStatus.DELIVERED) {
            _userFeedback.tryEmit("Delivered packages cannot be updated.")
            return
        }
        if (_carrierGpsState.value.isSendingPing) return
        viewModelScope.launch {
            _carrierGpsState.value = _carrierGpsState.value.copy(
                isSendingPing = true,
                errorMessage = null
            )
            val fixResult = locationTracker.fetchSingleFix()
            fixResult.fold(
                onSuccess = { fix ->
                    val keepActive = _carrierGpsState.value.activePackageId == pkg.id
                    val saveResult = repository.updateCarrierGpsLocation(
                        pkg = pkg,
                        lat = fix.lat,
                        lng = fix.lng,
                        accuracyMeters = fix.accuracyMeters,
                        speedKmh = fix.speedKmh,
                        bearing = fix.bearing,
                        keepActive = keepActive,
                        recordCheckpointEvent = true
                    )
                    _carrierGpsState.value = _carrierGpsState.value.copy(
                        isSendingPing = false,
                        lastFix = fix,
                        errorMessage = saveResult.exceptionOrNull()?.localizedMessage
                    )
                    saveResult.fold(
                        onSuccess = {
                            _userFeedback.tryEmit(
                                "Carrier GPS ping saved (±${fix.accuracyMeters.toInt()}m) for ${pkg.trackingCode}."
                            )
                        },
                        onFailure = { err ->
                            _userFeedback.tryEmit(err.localizedMessage ?: "Failed to save GPS ping.")
                        }
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Could not obtain phone GPS fix."
                    _carrierGpsState.value = _carrierGpsState.value.copy(
                        isSendingPing = false,
                        errorMessage = msg
                    )
                    _userFeedback.tryEmit(msg)
                }
            )
        }
    }

    override fun onCleared() {
        carrierGpsJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "PackageVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
