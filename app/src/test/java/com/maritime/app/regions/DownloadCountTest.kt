package com.maritime.app.regions

import com.maritime.app.map.MapTile
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadCountTest {
    private val count = DownloadCount(totalTiles = 200)

    private fun arrive(tiles: IntRange) = tiles.forEach { count.arrived(MapTile(14, it, 0), 100) }

    private fun assertCount(tiles: Int, bytes: Long) = assertEquals(tiles to bytes, count.tiles to count.bytes)

    @Test
    fun tilesCountBeforeAndAfterMapLibreStoresThem() {
        arrive(1..70)
        assertCount(70, 7_000)
        count.stored(64, 6_400)
        assertCount(70, 7_000)
        arrive(71..80)
        assertCount(80, 8_000)
    }

    @Test
    fun tilesThePhoneAlreadyHad_doNotHideTheOnesThatWait() {
        arrive(1..10)
        (1..30).forEach { count.stored(it, it * 100L) }
        assertCount(40, 4_000)
    }

    @Test
    fun tileThatArrivesTwice_countsOnce() {
        repeat(2) { arrive(1..10) }
        assertCount(10, 1_000)
    }

    @Test
    fun endOfTheDownload_neverCountsMoreThanTheArea() {
        arrive(1..200)
        count.stored(181, 18_100)
        (182..200).forEach { count.stored(it, it * 100L) }
        assertCount(200, 20_000)
    }
}
