package com.maritime.app.map

import java.time.Instant
import kotlin.math.abs

data class MapCamera(val latitude: Double, val longitude: Double, val zoom: Double, val bearing: Double)

data class ZoneTime(
    val zone: String,
    val offsetSeconds: Int,
    val abbreviation: String?,
    val isDst: Boolean,
    val validUntil: Instant?,
)

sealed interface PointZone {
    data object Looking : PointZone
    data class Land(val time: ZoneTime) : PointZone
    data class Nautical(val time: ZoneTime) : PointZone
    data class Overlapping(val candidates: List<ZoneTime>) : PointZone
    data object Unresolved : PointZone
}

data class PointState(val latitude: Double, val longitude: Double, val zone: PointZone)

/** Blocking. Call it off the main thread. */
fun interface ZoneLookup {
    fun at(latitude: Double, longitude: Double, now: Instant): PointZone
}

/** Maps any longitude into [-180, 180), so 180 becomes -180. The map keeps counting past the antimeridian. */
fun normalizeLongitude(longitude: Double): Double {
    val shifted = ((longitude + 180.0) % 360.0 + 360.0) % 360.0
    return (if (shifted >= 360.0) 0.0 else shifted) - 180.0
}

/** A place the user picked by name. The map shows the name while the crosshair is still on it. */
data class NamedPoint(val name: String, val latitude: Double, val longitude: Double) {
    fun isAt(point: PointState): Boolean =
        abs(point.latitude - latitude) < SAME_PLACE_DEGREES &&
            abs(normalizeLongitude(point.longitude - longitude)) < SAME_PLACE_DEGREES

    private companion object {
        // About 50 m. The camera does not stop on the exact value it was sent to.
        const val SAME_PLACE_DEGREES = 0.0005
    }
}

sealed interface CameraCommand {
    data object ZoomIn : CameraCommand
    data object ZoomOut : CameraCommand
    data class MoveTo(val latitude: Double, val longitude: Double, val zoom: Double?) : CameraCommand
}

/** Blocking. Null when the engine cannot read the zone's rules. */
fun interface ZoneSnapshotSource {
    fun snapshot(zone: String, now: Instant): ZoneTime?
}
