package com.maritime.app.regions

import com.maritime.app.map.MapTile

/**
 * Counts a download as its tiles arrive. MapLibre reports tiles only once it has stored them, 64 at a time, so its own count stands
 * still for long and can be several megabytes behind the provider's limit.
 */
internal class DownloadCount(private val totalTiles: Int) {
    var storedTiles = 0
        private set
    var storedBytes = 0L
        private set
    private val waiting = LinkedHashMap<MapTile, Long>()

    val tiles: Int get() = storedTiles + waiting.size
    val bytes: Long get() = storedBytes + waiting.values.sum()

    fun arrived(tile: MapTile, bytes: Long) {
        waiting[tile] = bytes
        dropWaiting(tiles - totalTiles)
    }

    fun stored(tiles: Int, bytes: Long) {
        val added = tiles - storedTiles
        storedTiles = tiles
        storedBytes = bytes
        // One more tile is usually one the phone already had. A batch is what was waiting.
        if (added > 1) dropWaiting(added)
        dropWaiting(this.tiles - totalTiles)
    }

    fun forgetWaiting() = waiting.clear()

    private fun dropWaiting(count: Int) {
        repeat(minOf(count, waiting.size)) { waiting.remove(waiting.keys.first()) }
    }
}
