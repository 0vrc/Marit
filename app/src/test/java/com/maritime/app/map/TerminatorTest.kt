package com.maritime.app.map

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminatorTest {
    private fun at(text: String) = Instant.parse(text)

    @Test
    fun subsolarLatitude_atJuneSolstice() =
        assertEquals(23.43, subsolarPoint(at("2026-06-21T12:00:00Z")).first, 0.1)

    @Test
    fun subsolarLatitude_atDecemberSolstice() =
        assertEquals(-23.43, subsolarPoint(at("2026-12-21T12:00:00Z")).first, 0.1)

    @Test
    fun subsolarLatitude_atMarchEquinox() =
        assertEquals(0.0, subsolarPoint(at("2026-03-20T12:00:00Z")).first, 0.5)

    @Test
    fun subsolarLongitude_atNoonUtcInJune_isNearGreenwich() =
        assertEquals(0.0, subsolarPoint(at("2026-06-21T12:00:00Z")).second, 1.0)

    @Test
    fun antisolarPoint_isInsideTheNightRing_andTheSubsolarPointIsNot() {
        for (text in listOf("2026-06-21T12:00:00Z", "2026-12-21T12:00:00Z", "2026-03-20T12:00:00Z")) {
            val instant = at(text)
            val (lat, lon) = subsolarPoint(instant)
            val ring = nightPolygon(instant)
            assertTrue(text, ring.first() == ring.last())
            assertTrue(text, contains(ring, normalizeLongitude(lon + 180), -lat))
            assertFalse(text, contains(ring, lon, lat))
        }
    }

    private fun contains(ring: List<Pair<Double, Double>>, x: Double, y: Double): Boolean {
        var inside = false
        for (i in 0 until ring.size - 1) {
            val (x1, y1) = ring[i]
            val (x2, y2) = ring[i + 1]
            if ((y1 > y) != (y2 > y) && x < (x2 - x1) * (y - y1) / (y2 - y1) + x1) inside = !inside
        }
        return inside
    }
}
