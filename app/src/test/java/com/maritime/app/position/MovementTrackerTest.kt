package com.maritime.app.position

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MovementTrackerTest {
    private val now = Instant.parse("2026-12-20T10:00:00Z")
    private val tracker = MovementTracker()

    private fun feed(
        speed: Float?,
        bearing: Float? = null,
        accuracy: Float? = 8f,
        ageSeconds: Long = 0,
        speedAccuracy: Float? = null,
        at: Instant = now,
    ) = tracker.update(
        Fix(1.0, 2.0, accuracy, at.minusSeconds(ageSeconds), speed, speedAccuracy, bearing),
        at,
    )

    @Test
    fun atRestWithGpsNoise_staysStationaryAndShowsNoCourse() {
        val noise = listOf(0f, 0.3f, 0.6f, 0.1f, 0.5f, 0.6f, 0.2f, 0f)
        noise.forEach { assertEquals(Movement.Stationary, feed(it, bearing = 200f)) }
    }

    @Test
    fun startingNeedsTheAverageToReachOneMetrePerSecond() {
        repeat(5) { feed(0.2f) }
        assertEquals(Movement.Stationary, feed(2f, 90f))
        assertEquals(Movement.Stationary, feed(2f, 90f))
        val moving = feed(2f, 90f) as Movement.Moving
        assertEquals(1.28f, moving.speedMetersPerSecond, 0.001f)
        assertEquals(90, moving.courseDegrees)
    }

    @Test
    fun stopping_needsTheAverageToFallBelowHalfAMetrePerSecond() {
        repeat(5) { feed(3f, 90f) }
        repeat(3) { feed(0f, 90f) }
        assertEquals(Movement.Moving(0.6f, 90), feed(0f, 90f))
        assertEquals(Movement.Stationary, feed(0f, 90f))
    }

    @Test
    fun slowDriftBetweenTheThresholds_doesNotFlip() {
        repeat(5) { feed(3f, 90f) }
        repeat(10) { assertEquals(true, feed(0.7f, 90f) is Movement.Moving) }
        val rest = MovementTracker()
        repeat(5) { rest.update(Fix(1.0, 2.0, 8f, now, 0.1f), now) }
        repeat(10) { assertEquals(Movement.Stationary, rest.update(Fix(1.0, 2.0, 8f, now, 0.7f), now)) }
    }

    @Test
    fun courseAcrossNorth_averagesToNorthNotSouth() {
        assertEquals(0, averageCourse(listOf(359f, 1f)))
        assertEquals(0, averageCourse(listOf(350f, 10f, 355f, 5f)))
        assertNull(averageCourse(listOf(90f, 270f)))
        assertNull(averageCourse(emptyList()))
    }

    @Test
    fun movingFixesAcrossNorth_giveCourseZero() {
        feed(3f, 359f)
        assertEquals(Movement.Moving(3f, 0), feed(3f, 1f))
    }

    @Test
    fun missingSpeed_isUnknown() {
        assertEquals(Movement.Unknown, feed(null, 90f))
    }

    @Test
    fun fixesWithoutSpeedInBetween_keepTheLastAnswerForTenSeconds() {
        val moving = Movement.Moving(5f, 90)
        for (second in 0L..8L step 2) {
            assertEquals(moving, feed(5f, 90f, at = now.plusSeconds(second)))
            assertEquals(moving, feed(null, at = now.plusSeconds(second + 1)))
        }
        assertEquals(moving, feed(null, at = now.plusSeconds(18)))
        assertEquals(Movement.Unknown, feed(null, at = now.plusSeconds(19)))
        assertEquals(Movement.Stationary, feed(0.2f, at = now.plusSeconds(20)))
    }

    @Test
    fun poorAccuracy_isUnknown() {
        assertEquals(Movement.Unknown, feed(3f, 90f, accuracy = 80f))
        assertEquals(Movement.Unknown, feed(3f, 90f, accuracy = null))
        assertEquals(Movement.Unknown, feed(3f, 90f, speedAccuracy = 2f))
    }

    @Test
    fun oldFix_isUnknown() {
        assertEquals(Movement.Unknown, feed(3f, 90f, ageSeconds = 45))
    }

    @Test
    fun missingBearing_movesWithoutCourse() {
        assertEquals(Movement.Moving(3f, null), feed(3f, null))
    }

    @Test
    fun courseFormatsAsThreeDigits() {
        assertEquals("087\u00B0", formatCourse(87))
        assertEquals("000\u00B0", formatCourse(0))
        assertEquals("359\u00B0", formatCourse(359))
    }
}
