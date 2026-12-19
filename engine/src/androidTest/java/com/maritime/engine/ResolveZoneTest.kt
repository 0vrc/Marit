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
    fun manilaSunTimesMatchTheAlmanac() {
        val day = sunDay(14.6, 120.98, "Asia/Manila", 1_782_014_400L)
        val sun = day.sunriseSunset as HorizonDay.Crosses
        assertEquals(24 * 3600L, day.endUnixSeconds - day.startUnixSeconds)
        // 5:28 and 18:28, from the US Naval Observatory's table for 21 June 2026.
        assertEquals(5 * 3600 + 28 * 60.0, (sun.risesUnixSeconds.single() - day.startUnixSeconds).toDouble(), 60.0)
        assertEquals(18 * 3600 + 28 * 60.0, (sun.setsUnixSeconds.single() - day.startUnixSeconds).toDouble(), 60.0)
    }

    @Test
    fun polarNightIsAStateAndNotAMissingTime() {
        assertEquals(HorizonDay.AlwaysBelow, sunDay(78.22, 15.64, "Arctic/Longyearbyen", 1_797_850_800L).sunriseSunset)
    }

    @Test
    fun sunDayErrorsAreTyped() {
        assertThrows(SunException.InvalidCoordinate::class.java) { sunDay(91.0, 0.0, "Etc/UTC", 0L) }
        assertThrows(SunException.UnknownZone::class.java) { sunDay(0.0, 0.0, "Not/AZone", 0L) }
    }

    @Test
    fun dataVersionsNameTheBundledRelease() {
        val versions = dataVersions()
        assertEquals("2026f", versions.boundaries)
        assertTrue(versions.rules >= "2026f")
    }
}
