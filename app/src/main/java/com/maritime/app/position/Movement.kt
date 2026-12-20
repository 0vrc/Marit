package com.maritime.app.position

import java.time.Duration
import java.time.Instant
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

sealed interface Movement {
    data object Unknown : Movement
    data object Stationary : Movement

    /** [courseDegrees] is true north, 0 to 359, or null when the phone gave no usable course. */
    data class Moving(val speedMetersPerSecond: Float, val courseDegrees: Int?) : Movement
}

/**
 * Turns fixes into [Movement]. A GPS at rest reports 0 to 0.6 m/s, so the average of the last [WINDOW] speeds must
 * reach [START_SPEED] (about 1.9 knots) to count as moving, and fall below [STOP_SPEED] (about 1 knot) to stop.
 * The gap between the two keeps a slow drift from flipping the state. Some fixes carry no speed, so the last answer
 * stands for [HOLD] before the state becomes unknown.
 */
class MovementTracker {
    private val speeds = ArrayDeque<Float>()
    private val courses = ArrayDeque<Float>()
    private var moving = false
    private var last: Movement = Movement.Unknown
    private var lastUsable = Instant.MIN

    fun reset() {
        speeds.clear()
        courses.clear()
        moving = false
        last = Movement.Unknown
        lastUsable = Instant.MIN
    }

    fun update(fix: Fix, now: Instant): Movement {
        val speed = fix.speedMps
        val usable = speed != null && !fix.isStale(now) &&
            (fix.accuracyMeters ?: Float.MAX_VALUE) <= MAX_POSITION_ERROR &&
            (fix.speedAccuracyMps ?: 0f) <= MAX_SPEED_ERROR
        if (!usable) {
            if (now > lastUsable.plus(HOLD)) reset()
            return last
        }
        lastUsable = now
        last = measure(speed, fix)
        return last
    }

    private fun measure(speed: Float, fix: Fix): Movement {
        speeds.addLast(speed)
        if (speeds.size > WINDOW) speeds.removeFirst()
        val bearing = fix.bearingDegrees?.takeIf { (fix.bearingAccuracyDegrees ?: 0f) <= MAX_COURSE_ERROR }
        if (bearing != null) courses.addLast(bearing)
        if (courses.size > WINDOW) courses.removeFirst()
        val mean = speeds.average().toFloat()
        moving = if (moving) mean >= STOP_SPEED else mean >= START_SPEED
        if (!moving) {
            courses.clear()
            return Movement.Stationary
        }
        return Movement.Moving(mean, averageCourse(courses))
    }

    companion object {
        const val WINDOW = 5
        val HOLD: Duration = Duration.ofSeconds(10)
        const val START_SPEED = 1.0f
        const val STOP_SPEED = 0.5f
        const val MAX_POSITION_ERROR = 50f
        const val MAX_SPEED_ERROR = 1.5f
        const val MAX_COURSE_ERROR = 45f
    }
}

/** Mean direction through unit vectors, so 359 and 1 give 0. Null when empty or the directions cancel out. */
fun averageCourse(degrees: Collection<Float>): Int? {
    if (degrees.isEmpty()) return null
    val x = degrees.sumOf { cos(Math.toRadians(it.toDouble())) }
    val y = degrees.sumOf { sin(Math.toRadians(it.toDouble())) }
    if (hypot(x, y) < 1e-6 * degrees.size) return null
    val angle = Math.toDegrees(atan2(y, x))
    return ((angle.roundToInt() % 360) + 360) % 360
}

/** Three digits with the degree sign, such as 087°. */
fun formatCourse(degrees: Int): String = "%03d\u00B0".format(degrees)
