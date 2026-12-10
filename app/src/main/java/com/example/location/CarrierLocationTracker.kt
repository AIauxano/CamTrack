package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class CarrierGpsFix(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Double,
    val speedKmh: Double,
    val bearing: Double,
    val timestampMillis: Long
)

class CarrierLocationTracker(private val context: Context) {

    private val appContext = context.applicationContext
    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)

    fun hasLocationPermission(): Boolean = hasAnyLocationPermission(appContext)

    fun hasPrecisePermission(): Boolean = hasFineLocationPermission(appContext)

    fun isLocationEnabled(): Boolean = isDeviceLocationEnabled(appContext)

    @SuppressLint("MissingPermission")
    fun observeCarrierGps(
        intervalMillis: Long = 5_000L,
        minDistanceMeters: Float = 8f
    ): Flow<CarrierGpsFix> = callbackFlow {
        if (!hasAnyLocationPermission(appContext)) {
            close(SecurityException("Location permission is required to share carrier phone GPS."))
            return@callbackFlow
        }
        if (!isDeviceLocationEnabled(appContext)) {
            close(IllegalStateException("Phone GPS / Location Services are turned off. Please enable Location in Settings."))
            return@callbackFlow
        }

        // Seed immediately with a high-accuracy current fix or last known location
        val seedToken = CancellationTokenSource()
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, seedToken.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    trySend(loc.toCarrierGpsFix())
                } else {
                    fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            trySend(lastLoc.toCarrierGpsFix())
                        }
                    }
                }
            }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMillis)
            .setMinUpdateIntervalMillis(3_000L)
            .setMinUpdateDistanceMeters(minDistanceMeters)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(loc.toCarrierGpsFix())
            }
        }

        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener { err ->
                    close(err)
                }
        } catch (e: SecurityException) {
            close(e)
        }

        awaitClose {
            seedToken.cancel()
            fusedClient.removeLocationUpdates(callback)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchSingleFix(): Result<CarrierGpsFix> {
        if (!hasAnyLocationPermission(appContext)) {
            return Result.failure(
                SecurityException("Location permission is required to capture carrier GPS.")
            )
        }
        if (!isDeviceLocationEnabled(appContext)) {
            return Result.failure(
                IllegalStateException("Phone Location / GPS is disabled. Turn on Location to send a GPS ping.")
            )
        }
        val tokenSource = CancellationTokenSource()
        return try {
            val current = fusedClient
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
                .await()
            val resolved = current ?: fusedClient.lastLocation.await()
            if (resolved != null) {
                Result.success(resolved.toCarrierGpsFix())
            } else {
                Result.failure(
                    IllegalStateException("Waiting for phone GPS signal. Move near a window or outdoors and try again.")
                )
            }
        } catch (e: CancellationException) {
            tokenSource.cancel()
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun Location.toCarrierGpsFix(): CarrierGpsFix {
        val rawSpeedKmh = if (hasSpeed()) (speed.toDouble() * 3.6) else 0.0
        val rawBearing = if (hasBearing()) bearing.toDouble() else 0.0
        val rawAccuracy = if (hasAccuracy()) accuracy.toDouble() else 0.0
        return CarrierGpsFix(
            lat = latitude.coerceIn(-90.0, 90.0),
            lng = longitude.coerceIn(-180.0, 180.0),
            accuracyMeters = rawAccuracy.coerceIn(0.0, 100_000.0),
            speedKmh = rawSpeedKmh.coerceIn(0.0, 300.0),
            bearing = ((rawBearing % 360.0) + 360.0) % 360.0,
            timestampMillis = time.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun hasAnyLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }

        fun hasFineLocationPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun isDeviceLocationEnabled(context: Context): Boolean {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return false
            return runCatching {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }
}
