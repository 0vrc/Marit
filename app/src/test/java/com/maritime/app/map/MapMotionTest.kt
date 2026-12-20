package com.maritime.app.map

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapMotionTest {
    private fun land(zone: String) = PointZone.Land(ZoneTime(zone, 0, null, false, Instant.EPOCH))

    @Test
    fun durationGrowsWithDistanceBetween600And1200() {
        assertEquals(600, cameraMoveMillis(0.0))
        assertEquals(600, cameraMoveMillis(200.0))
        assertEquals(900, cameraMoveMillis(2600.0))
        assertEquals(1200, cameraMoveMillis(5000.0))
        assertEquals(1200, cameraMoveMillis(20000.0))
    }

    @Test
    fun distanceAcrossTheAntimeridianIsShort() {
        assertEquals(222.4, distanceKm(0.0, 179.0, 0.0, -179.0), 0.5)
    }

    @Test
    fun firstZoneAndLookupsDoNotTick() {
        val ticker = ZoneTicker()
        assertFalse(ticker.onZone(PointZone.Looking, 0))
        assertFalse(ticker.onZone(land("Asia/Manila"), 1000))
        assertFalse(ticker.onZone(PointZone.Looking, 2000))
        assertFalse(ticker.onZone(land("Asia/Manila"), 3000))
    }

    @Test
    fun changeTicksAndReturnThroughOverlapDoesNot() {
        val ticker = ZoneTicker()
        ticker.onZone(land("Asia/Manila"), 0)
        assertFalse(ticker.onZone(PointZone.Overlapping(emptyList()), 1000))
        assertFalse(ticker.onZone(land("Asia/Manila"), 2000))
        assertTrue(ticker.onZone(land("Asia/Tokyo"), 3000))
    }

    @Test
    fun fastPanTicksAtMostTwiceASecond() {
        val ticker = ZoneTicker()
        ticker.onZone(land("A"), 0)
        assertTrue(ticker.onZone(land("B"), 1000))
        assertFalse(ticker.onZone(land("C"), 1200))
        assertTrue(ticker.onZone(land("D"), 1500))
    }
}
