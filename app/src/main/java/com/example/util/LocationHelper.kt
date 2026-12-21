package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.data.model.OrlaConstants
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

data class GeoPointResult(
    val lat: Double,
    val lng: Double,
    val isRealGps: Boolean
)

object LocationHelper {
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentOrDefaultLocation(context: Context): GeoPointResult {
        if (!hasLocationPermission(context)) {
            return GeoPointResult(OrlaConstants.DEFAULT_LAT, OrlaConstants.DEFAULT_LNG, isRealGps = false)
        }
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val fresh = client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
            val loc = fresh ?: client.lastLocation.await()
            if (loc != null) {
                GeoPointResult(loc.latitude, loc.longitude, isRealGps = true)
            } else {
                GeoPointResult(OrlaConstants.DEFAULT_LAT, OrlaConstants.DEFAULT_LNG, isRealGps = false)
            }
        } catch (_: Exception) {
            GeoPointResult(OrlaConstants.DEFAULT_LAT, OrlaConstants.DEFAULT_LNG, isRealGps = false)
        }
    }
}
