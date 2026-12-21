package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class GeoPointResult(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Float? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class GpsStatus {
    INITIALIZING,
    PERMISSION_REQUIRED,
    GPS_DISABLED,
    SEARCHING,
    ACTIVE,
    UNAVAILABLE
}

object LocationHelper {
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    suspend fun getRealLocation(context: Context): GeoPointResult? {
        if (!hasLocationPermission(context)) return null
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val highAcc = withTimeoutOrNull(7_000L) {
                val cts = CancellationTokenSource()
                try {
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
                } finally {
                    cts.cancel()
                }
            }
            val loc = highAcc
                ?: withTimeoutOrNull(5_000L) {
                    val cts = CancellationTokenSource()
                    try {
                        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                    } finally {
                        cts.cancel()
                    }
                }
                ?: runCatching { client.lastLocation.await() }.getOrNull()

            loc?.let {
                GeoPointResult(
                    lat = it.latitude,
                    lng = it.longitude,
                    accuracyMeters = if (it.hasAccuracy()) it.accuracy else null,
                    timestampMs = System.currentTimeMillis()
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun locationUpdatesFlow(context: Context): Flow<GeoPointResult> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close()
            return@callbackFlow
        }
        val client = LocationServices.getFusedLocationProviderClient(context)

        // Emit cached location immediately if available so the blue pin appears quickly
        runCatching { client.lastLocation.await() }.getOrNull()?.let { last ->
            trySend(
                GeoPointResult(
                    lat = last.latitude,
                    lng = last.longitude,
                    accuracyMeters = if (last.hasAccuracy()) last.accuracy else null,
                    timestampMs = System.currentTimeMillis()
                )
            )
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMinUpdateIntervalMillis(2_500L)
            .setMinUpdateDistanceMeters(3f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    GeoPointResult(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
        }

        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: Exception) {
            close()
        }

        awaitClose {
            runCatching { client.removeLocationUpdates(callback) }
        }
    }
}
