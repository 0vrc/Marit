package com.maritime.app.position

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.core.os.CancellationSignal
import java.time.Instant
import java.util.concurrent.Executor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** The phone's GPS. Nothing here is stored. */
interface LocationSource {
    /** The newest fix from [updates] or [currentFix], kept only while the process lives. */
    val lastFix: StateFlow<Fix?>

    fun hasPermission(): Boolean
    fun isLocationEnabled(): Boolean

    /** One fix a second while collected. Throws [SecurityException] if the permission is revoked meanwhile. */
    fun updates(): Flow<Fix>

    /** Null when no fix arrives within a short time. May return a recent cached fix, so check its age. */
    suspend fun currentFix(): Fix?
}

class PlatformLocationSource(context: Context) : LocationSource {
    private val app = context.applicationContext
    private val manager = app.getSystemService(LocationManager::class.java)
    private val inline = Executor { it.run() }
    private val _lastFix = MutableStateFlow<Fix?>(null)
    override val lastFix: StateFlow<Fix?> = _lastFix.asStateFlow()

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun isLocationEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(manager)

    // Callers check hasPermission() first. A grant revoked while running surfaces as SecurityException.
    // removeUpdates must go through the compat class: below API 30 it registers a wrapper, not the listener itself.
    @SuppressLint("MissingPermission")
    override fun updates(): Flow<Fix> = callbackFlow {
        val listener = object : LocationListenerCompat {
            override fun onLocationChanged(location: Location) {
                trySend(location.toFix())
            }
        }
        val request = LocationRequestCompat.Builder(UPDATE_INTERVAL_MS).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build()
        LocationManagerCompat.requestLocationUpdates(manager, LocationManager.GPS_PROVIDER, request, inline, listener)
        awaitClose { LocationManagerCompat.removeUpdates(manager, listener) }
    }.onEach { _lastFix.value = it }

    @SuppressLint("MissingPermission")
    override suspend fun currentFix(): Fix? = withTimeoutOrNull(FIX_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val cancel = CancellationSignal()
            continuation.invokeOnCancellation { cancel.cancel() }
            LocationManagerCompat.getCurrentLocation(manager, LocationManager.GPS_PROVIDER, cancel, inline) { location: Location? ->
                continuation.resumeWith(Result.success(location?.toFix()))
            }
        }
    }?.also { _lastFix.value = it }

    private fun Location.toFix() = Fix(
        latitude, longitude, if (hasAccuracy()) accuracy else null, Instant.ofEpochMilli(time),
        speedMps = if (hasSpeed()) speed else null,
        speedAccuracyMps = if (hasSpeedAccuracy()) speedAccuracyMetersPerSecond else null,
        bearingDegrees = if (hasBearing()) bearing else null,
        bearingAccuracyDegrees = if (hasBearingAccuracy()) bearingAccuracyDegrees else null,
    )

    private companion object {
        const val UPDATE_INTERVAL_MS = 1000L
        const val FIX_TIMEOUT_MS = 20_000L
    }
}
