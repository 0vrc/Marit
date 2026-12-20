package com.maritime.app.position

import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneTime
import java.time.Duration
import java.time.Instant

data class Fix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val time: Instant,
    val speedMps: Float? = null,
    val speedAccuracyMps: Float? = null,
    /** Degrees from true north. */
    val bearingDegrees: Float? = null,
    val bearingAccuracyDegrees: Float? = null,
)

private val STALE_AFTER = Duration.ofSeconds(30)

fun Fix.isStale(now: Instant): Boolean = Duration.between(time, now) > STALE_AFTER

sealed interface PositionState {
    data object NeedsPermission : PositionState
    data object Denied : PositionState
    data object LocationOff : PositionState
    data class Searching(val since: Instant) : PositionState
    data class Located(val fix: Fix, val zone: PointZone, val movement: Movement = Movement.Unknown) : PositionState
}

sealed interface OperationalTime {
    data object NotSet : OperationalTime
    data class Zone(val id: String) : OperationalTime
    data class FixedOffset(val seconds: Int) : OperationalTime
}

/** [zone] is the engine's reading of a [OperationalTime.Zone], or null when it could not be read. */
data class ShipTime(val setting: OperationalTime, val zone: ZoneTime?) {
    val offsetSeconds: Int?
        get() = when (setting) {
            OperationalTime.NotSet -> null
            is OperationalTime.FixedOffset -> setting.seconds
            is OperationalTime.Zone -> zone?.offsetSeconds
        }
}

data class PositionUiState(val position: PositionState, val ship: ShipTime)

const val MIN_FIXED_OFFSET_SECONDS = -12 * 3600
const val MAX_FIXED_OFFSET_SECONDS = 14 * 3600
const val OFFSET_STEP_SECONDS = 15 * 60
