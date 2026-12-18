package com.maritime.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
    fun longitudePastTheAntimeridianWraps() {
        assertEquals(resolveZone(-43.95, -176.56), resolveZone(-43.95, 183.44))
    }

    @Test
    fun badLatitudeIsATypedError() {
        val error = assertThrows(CoordinateException.LatitudeOutOfRange::class.java) { resolveZone(91.0, 0.0) }
        assertEquals(91.0, error.value, 0.0)
        assertThrows(CoordinateException.NotFinite::class.java) { resolveZone(Double.NaN, 0.0) }
    }

    @Test
    fun dataVersionIsTheBundledRelease() {
        assertEquals("2026f", boundaryDataVersion())
    }
}
