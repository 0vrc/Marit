package com.maritime.app.regions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expected counts come from the Python library `mercantile`. MapLibreTileCountTest checks the same areas on a device. */
class RegionTilesTest {
    private val cebu = RegionBounds(10.25, 123.85, 10.35, 123.95)
    private val taveuni = RegionBounds(-17.2, 179.6, -16.4, -179.7)

    private fun tiles(bounds: RegionBounds, zooms: IntRange) = estimateRegion(bounds, zooms).tiles

    @Test
    fun cebu_matchesTheRealDownloadInSpikeS1() = assertEquals(64, tiles(cebu, 0..14))

    @Test
    fun southWestHemispheres() = assertEquals(166, tiles(RegionBounds(-23.1, -43.4, -22.7, -43.0), 0..13))

    @Test
    fun acrossThe180Meridian_countsBothSides() = assertEquals(
        listOf(1, 2, 2, 2, 2, 2, 4, 4, 4, 4, 9, 30, 90),
        (0..12).map { tiles(taveuni, it..it) },
    )

    @Test
    fun wholeWorld_countsEveryTile() =
        assertEquals(listOf(1, 4, 16, 64, 256), (0..4).map { tiles(RegionBounds(-90.0, -180.0, 90.0, 180.0), it..it) })

    @Test
    fun almostTheWholeWorldAcrossThe180Meridian_countsNoColumnTwice() =
        assertEquals(4, tiles(RegionBounds(-80.0, 10.0, 80.0, 9.0), 1..1))

    /** A started MapLibre download asked for these 26 tiles too. Its count for a region that is not started says 43. */
    @Test
    fun edgesOnTileEdges_leaveOutTheNextTile() = assertEquals(26, tiles(RegionBounds(0.0, 0.0, 10.0, 45.0), 0..6))

    @Test
    fun areaEndingOnThe180Meridian_staysOnItsSide() {
        assertEquals(1, tiles(RegionBounds(1.0, 170.0, 2.0, 180.0), 5..5))
        assertEquals(1, tiles(RegionBounds(1.0, 170.0, 2.0, -180.0), 5..5))
        assertEquals(1, tiles(RegionBounds(1.0, 180.0, 2.0, -170.0), 5..5))
    }

    @Test
    fun singlePoint_isOneTilePerZoom() = assertEquals(15, tiles(RegionBounds(0.0, 180.0, 0.0, 180.0), 0..14))

    @Test
    fun sizeRange_holdsTheRealCebuDownload() {
        val estimate = estimateRegion(cebu, 0..14)
        assertTrue("$estimate", 4_600_000L in estimate.lowBytes..estimate.highBytes)
        assertFalse(estimate.mayReachSizeLimit)
    }

    @Test
    fun providerLimits() {
        assertTrue(RegionEstimate(3_000, 0, 50_000_000).run { withinTileLimit && !mayReachSizeLimit })
        assertFalse(RegionEstimate(3_001, 0, 0).withinTileLimit)
        assertTrue(RegionEstimate(1, 0, 50_000_001).mayReachSizeLimit)
    }

    @Test
    fun impossibleAreasAndZooms_areRefused() {
        assertThrows(IllegalArgumentException::class.java) { RegionBounds(10.0, 0.0, 9.0, 1.0) }
        assertThrows(IllegalArgumentException::class.java) { RegionBounds(0.0, 0.0, 1.0, 180.1) }
        assertThrows(IllegalArgumentException::class.java) { RegionBounds(Double.NaN, 0.0, 1.0, 1.0) }
        assertThrows(IllegalArgumentException::class.java) { estimateRegion(cebu, 0..15) }
    }
}
