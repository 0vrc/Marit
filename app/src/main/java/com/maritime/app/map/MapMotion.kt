package com.maritime.app.map

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val SHORT_MOVE_MS = 600
private const val LONG_MOVE_MS = 1200
private const val SHORT_KM = 200.0
private const val LONG_KM = 5000.0
private const val EARTH_KM = 6371.0

/** Ease time for a camera move to a chosen point: 600 ms up to 200 km, 1,200 ms from 5,000 km, linear between. */
fun cameraMoveMillis(distanceKm: Double): Int {
    val share = ((distanceKm - SHORT_KM) / (LONG_KM - SHORT_KM)).coerceIn(0.0, 1.0)
    return (SHORT_MOVE_MS + share * (LONG_MOVE_MS - SHORT_MOVE_MS)).toInt()
}

fun distanceKm(latA: Double, lonA: Double, latB: Double, lonB: Double): Double {
    val dLat = Math.toRadians(latB - latA)
    val dLon = Math.toRadians(normalizeLongitude(lonB - lonA))
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(latA)) * cos(Math.toRadians(latB)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * EARTH_KM * atan2(sqrt(a), sqrt(1 - a))
}

/**
 * Decides when the crosshair crossing into another zone earns a haptic tick. Silent for the first zone, while a lookup
 * runs, where zones overlap or are unknown, and when the same zone returns. [minGapMillis] caps a fast pan at two ticks a second.
 */
class ZoneTicker(private val minGapMillis: Long = 500) {
    private var zone: String? = null
    private var lastTick = Long.MIN_VALUE

    fun onZone(point: PointZone, nowMillis: Long): Boolean {
        val id = point.single?.zone ?: return false
        val changed = zone != null && zone != id
        zone = id
        if (!changed || (lastTick != Long.MIN_VALUE && nowMillis - lastTick < minGapMillis)) return false
        lastTick = nowMillis
        return true
    }
}

/** False when the user turned system animations off. MapLibre ignores that setting, and it can change while the app runs. */
@Composable
fun rememberAnimationsEnabled(): State<Boolean> {
    val resolver = LocalContext.current.contentResolver
    val enabled = remember { mutableStateOf(animationsOn(resolver)) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled.value = animationsOn(resolver)
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        enabled.value = animationsOn(resolver)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}

private fun animationsOn(resolver: android.content.ContentResolver) =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
