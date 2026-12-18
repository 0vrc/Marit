package com.maritime.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResolveZoneTest {
    @Test
    fun landPoint() {
        assertEquals(ZoneResolution.Land("Asia/Manila"), resolveZone(14.60, 120.98))
    }

    @Test
    fun openSeaIsNautical() {
        assertEquals(ZoneResolution.Nautical("Etc/GMT+10", -36000), resolveZone(0.0, -150.0))
    }

    @Test
    fun longitudePastTheAntimeridianIsATypedError() {
        val error = assertThrows(CoordinateException.LongitudeOutOfRange::class.java) { resolveZone(-43.95, 183.44) }
        assertEquals(183.44, error.value, 0.0)
    }

    @Test
    fun badLatitudeIsATypedError() {
        val error = assertThrows(CoordinateException.LatitudeOutOfRange::class.java) { resolveZone(91.0, 0.0) }
        assertEquals(91.0, error.value, 0.0)
        assertThrows(CoordinateException.NotFinite::class.java) { resolveZone(Double.NaN, 0.0) }
    }

    @Test
    fun kathmanduIsUtcPlus545() {
        assertEquals(20700, zoneSnapshot("Asia/Kathmandu", 1_781_524_800L).offsetSeconds)
    }

    @Test
    fun springForwardSkipsALocalTime() {
        val skipped = LocalDateTime(2026.toShort(), 3.toByte(), 8.toByte(), 2.toByte(), 30.toByte(), 0.toByte())
        assertEquals(LocalTimeResolution.Skipped, localToUtc("America/New_York", skipped))
    }

    @Test
    fun dataVersionsNameTheBundledRelease() {
        val versions = dataVersions()
        assertEquals("2026f", versions.boundaries)
        assertTrue(versions.rules >= "2026f")
    }
}
