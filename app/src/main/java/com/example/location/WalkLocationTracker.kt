package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import com.example.data.RoutePoint
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * Foreground GPS route tracker using Google Play Services FusedLocationProviderClient
 * with fallback to Android's native LocationManager.
 * Filters inaccurate fixes (> 35m) and micro-jitter (< 3m).
 */
class WalkLocationTracker(
    context: Context,
    private val onLocationAdded: (point: RoutePoint, totalDistanceKm: Double) -> Unit,
) {
    private val appContext = context.applicationContext
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var isTracking = false
    private var lastAcceptedLocation: Location? = null
    private var accumulatedDistanceMeters = 0.0
    private var usingFallback = false

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (loc in result.locations) {
                processLocation(loc)
            }
        }
    }

    private val nativeListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            processLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isTracking) return
        isTracking = true
        lastAcceptedLocation = null
        accumulatedDistanceMeters = 0.0
        usingFallback = false

        try {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
                .setMinUpdateIntervalMillis(1_500L)
                .setMinUpdateDistanceMeters(3f)
                .build()

            fusedClient.lastLocation.addOnSuccessListener { last ->
                if (isTracking && last != null && last.accuracy <= 50f && lastAcceptedLocation == null) {
                    processLocation(last)
                }
            }

            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
                .addOnFailureListener { err ->
                    Log.w(TAG, "Fused location failed, falling back to LocationManager", err)
                    startNativeFallback()
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing location permission", e)
            isTracking = false
        } catch (e: Exception) {
            Log.w(TAG, "Fused setup error, falling back", e)
            startNativeFallback()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startNativeFallback() {
        if (!isTracking || usingFallback) return
        usingFallback = true
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    3_000L,
                    3f,
                    nativeListener,
                    Looper.getMainLooper(),
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    4_000L,
                    5f,
                    nativeListener,
                    Looper.getMainLooper(),
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Native fallback location failed", e)
        }
    }

    fun stop() {
        if (!isTracking) return
        isTracking = false
        try {
            fusedClient.removeLocationUpdates(fusedCallback)
        } catch (_: Exception) {
        }
        try {
            locationManager.removeUpdates(nativeListener)
        } catch (_: Exception) {
        }
        usingFallback = false
    }

    private fun processLocation(location: Location) {
        if (!isTracking) return
        // Ignore very inaccurate fixes (e.g. cell tower > 40m)
        if (location.hasAccuracy() && location.accuracy > 40f) return

        val prev = lastAcceptedLocation
        if (prev != null) {
            val deltaArray = FloatArray(1)
            Location.distanceBetween(
                prev.latitude,
                prev.longitude,
                location.latitude,
                location.longitude,
                deltaArray,
            )
            val deltaMeters = deltaArray[0]
            // Filter micro-jitter (< 3m) and impossible jumps (> 200m between updates)
            if (deltaMeters < 3f || deltaMeters > 200f) return
            accumulatedDistanceMeters += deltaMeters.toDouble()
        }

        lastAcceptedLocation = location
        onLocationAdded(
            RoutePoint(location.latitude, location.longitude),
            accumulatedDistanceMeters / 1000.0,
        )
    }

    companion object {
        private const val TAG = "WalkLocationTracker"
    }
}
