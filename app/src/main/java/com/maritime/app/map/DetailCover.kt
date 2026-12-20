package com.maritime.app.map

import com.maritime.app.regions.MapProvider
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

data class MapTile(val zoom: Int, val x: Int, val y: Int) {
    /** West, south, east and north in degrees. */
    fun bounds(): DoubleArray = doubleArrayOf(longitude(x), latitude(y + 1), longitude(x + 1), latitude(y))

    fun contains(other: MapTile): Boolean {
        val steps = other.zoom - zoom
        return steps >= 0 && other.x shr steps == x && other.y shr steps == y
    }

    fun holds(latitude: Double, longitude: Double): Boolean {
        val (west, south, east, north) = bounds()
        return longitude in west..east && latitude in south..north
    }

    private fun longitude(column: Int) = column.toDouble() / (1 shl zoom) * 360.0 - 180.0

    private fun latitude(row: Int) = latitudeAt(row.toDouble() / (1 shl zoom))
}

/** Web Mercator. [y] runs from 0 at the top of the map to 1 at the bottom. */
fun latitudeAt(y: Double): Double = atan(sinh(PI * (1.0 - 2.0 * y))) * 180.0 / PI

/** The detail tiles loaded so far, without those inside a larger one. The map hides the coarse overview under them. */
class DetailCover(private val limit: Int = 2_000) {
    private val tiles = LinkedHashSet<MapTile>()
    private val loaded = LinkedHashSet<MapTile>()

    /** True when the covered area changed. */
    fun add(tile: MapTile): Boolean {
        if (loaded.add(tile) && loaded.size > limit) loaded.remove(loaded.first())
        if (tiles.any { it.contains(tile) }) return false
        tiles.removeAll { tile.contains(it) }
        tiles += tile
        // The oldest is far off screen by now, and is added again when the map reloads it.
        if (tiles.size > limit) tiles.remove(tiles.first())
        return true
    }

    fun tiles(): List<MapTile> = tiles.toList()

    /**
     * True where the map shows the overview, or a tile made for a view at least [COARSE_STEPS] zooms further out, stretched. Up to its
     * last zoom the overview is the whole map, so nothing is missing there.
     */
    fun lacksDetailAt(camera: MapCamera): Boolean {
        if (camera.zoom < DETAIL_MIN_ZOOM) return false
        val wanted = minOf(camera.zoom.toInt(), MapProvider.MAX_ZOOM)
        val longitude = normalizeLongitude(camera.longitude)
        return loaded.none { it.zoom > wanted - COARSE_STEPS && it.holds(camera.latitude, longitude) }
    }

    companion object {
        /** The detail source's first zoom, set in tools/overview/make_styles.py. */
        const val DETAIL_MIN_ZOOM = 6

        private const val COARSE_STEPS = 3
    }
}
