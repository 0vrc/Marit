package com.maritime.app.map

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailCoverTest {
    private val cover = DetailCover(limit = 3)

    @Test
    fun tileInsideALoadedTile_changesNothing() {
        assertTrue(cover.add(MapTile(6, 54, 30)))
        assertFalse(cover.add(MapTile(6, 54, 30)))
        assertFalse(cover.add(MapTile(8, 219, 123)))
        assertEquals(listOf(MapTile(6, 54, 30)), cover.tiles())
    }

    @Test
    fun largerTile_replacesTheTilesInsideIt() {
        cover.add(MapTile(8, 219, 123))
        cover.add(MapTile(8, 220, 123))
        assertTrue(cover.add(MapTile(6, 54, 30)))
        assertEquals(listOf(MapTile(8, 220, 123), MapTile(6, 54, 30)), cover.tiles())
    }

    @Test
    fun pastTheLimit_dropsTheOldest() {
        (0..3).forEach { cover.add(MapTile(10, it, 0)) }
        assertEquals((1..3).map { MapTile(10, it, 0) }, cover.tiles())
    }

    @Test
    fun detailIsMissing_outsideEveryLoadedTile() {
        cover.add(MapTile(14, 13829, 7719))
        assertFalse(cover.lacksDetailAt(MapCamera(10.32, 123.87, 14.0, 0.0)))
        assertFalse("the map counts past 180", cover.lacksDetailAt(MapCamera(10.32, 123.87 - 360, 14.0, 0.0)))
        assertTrue(cover.lacksDetailAt(MapCamera(14.58, 120.95, 10.0, 0.0)))
    }

    @Test
    fun detailIsMissing_whereOnlyATileForAWiderViewIsStretched() {
        cover.add(MapTile(6, 54, 30))
        assertFalse(cover.lacksDetailAt(MapCamera(10.32, 123.87, 8.9, 0.0)))
        assertTrue(cover.lacksDetailAt(MapCamera(10.32, 123.87, 9.0, 0.0)))
        cover.add(MapTile(14, 13829, 7719))
        assertFalse(cover.lacksDetailAt(MapCamera(10.32, 123.87, 16.0, 0.0)))
        assertTrue("next to the saved area", cover.lacksDetailAt(MapCamera(10.32, 124.5, 14.0, 0.0)))
    }

    @Test
    fun detailIsNeverMissingWhileTheOverviewIsTheWholeMap() = assertFalse(cover.lacksDetailAt(MapCamera(0.0, 0.0, 5.9, 0.0)))

    /** Expected values from the Python library `mercantile`. */
    @Test
    fun bounds_matchTheReference() {
        assertArrayEquals(doubleArrayOf(-180.0, 0.0, 0.0, 85.0511287798066), MapTile(1, 0, 0).bounds(), 1e-9)
        assertArrayEquals(doubleArrayOf(123.85986328125, 10.314919285813154, 123.8818359375, 10.33653608708297), MapTile(14, 13829, 7719).bounds(), 1e-9)
    }
}
