package com.cityguide.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Reads the position of the phone with Android's own LocationManager (GPS and network). */
class LocationTracker(private val context: Context) {

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Sends a new Location whenever the phone moves. Stops the GPS when nobody listens. */
    @SuppressLint("MissingPermission") // hasPermission() is checked first
    fun updates(): Flow<Location> = callbackFlow {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { trySend(location) }
            // Old Android versions crash if these three are missing.
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (hasPermission()) {
            val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            val providers = manager.getProviders(true).filter {
                it == LocationManager.NETWORK_PROVIDER || (it == LocationManager.GPS_PROVIDER && fine)
            }
            // Start with the newest known position, so the map does not have to wait for the GPS.
            providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let { trySend(it) }
            // At most one update every 3 seconds and only after moving 5 metres.
            providers.forEach { manager.requestLocationUpdates(it, 3000L, 5f, listener, Looper.getMainLooper()) }
        }
        awaitClose { manager.removeUpdates(listener) }
    }
}
