package com.maritime.app.regions

import com.maritime.app.map.MapTile
import com.maritime.app.map.latitudeAt
import com.maritime.app.map.normalizeLongitude
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.tan

/** OpenFreeMap's limits for one offline download. Sources and terms are in docs/map-provider-evaluation.md. */
object MapProvider {
    const val MAX_TILES = 3_000
    const val MAX_BYTES = 50_000_000L
    const val MAX_PARALLEL_REQUESTS = 4
    const val MAX_ZOOM = 14

    /** The same address as in the map styles. A saved tile is found again by its address. */
    const val TILES = "https://tiles.openfreemap.org/planet/latest/{z}/{x}/{y}.pbf"
}

/** Degrees. [west] is greater than [east] when the area crosses the 180° meridian. */
data class RegionBounds(val south: Double, val west: Double, val north: Double, val east: Double) {
    init {
        require(south in -90.0..90.0 && north in -90.0..90.0 && south <= north) { "Latitudes out of range or order" }
        require(west in -180.0..180.0 && east in -180.0..180.0) { "Longitudes out of range" }
    }

    /** MapLibre refuses an area that crosses the 180° meridian, so such an area is saved as the part on each side. */
    fun halves(): List<RegionBounds> = if (west > east) listOf(copy(east = 180.0), copy(west = -180.0)) else listOf(this)

    fun hasLongitude(longitude: Double): Boolean = if (west > east) longitude >= west || longitude <= east else longitude in west..east

    /** For an area on one side of the 180° meridian. Sharing only an edge does not count, as in [estimateRegion]. */
    fun overlaps(tile: MapTile): Boolean {
        val (tileWest, tileSouth, tileEast, tileNorth) = tile.bounds()
        return tileWest < east && tileEast > west && tileSouth < north && tileNorth > south
    }

    /** The zoom at which the area is about 300 dp wide, so all of it shows on a phone. */
    fun zoomToFit(): Double = log2(300.0 / 512.0 * 360.0 / (if (west > east) east + 360.0 - west else east - west).coerceAtLeast(0.001)).coerceIn(1.0, 16.0)

    val centreLongitude: Double get() = normalizeLongitude(west + (if (west > east) east + 360.0 - west else east - west) / 2)
}

/** The area inside a frame around the centre of a map that points north. MapLibre draws the world 512 dp wide at zoom 0. */
fun regionInFrame(latitude: Double, longitude: Double, zoom: Double, widthDp: Double, heightDp: Double): RegionBounds {
    val worldDp = 512.0 * 2.0.pow(zoom)
    val centre = tileY(latitude, 1)
    val halfHeight = heightDp / worldDp / 2.0
    val halfWidth = widthDp / worldDp * 180.0
    val wholeWorld = halfWidth >= 180.0
    val east = if (wholeWorld) 180.0 else normalizeLongitude(longitude + halfWidth)
    return RegionBounds(
        south = latitudeAt((centre + halfHeight).coerceAtMost(1.0)),
        west = if (wholeWorld) -180.0 else normalizeLongitude(longitude - halfWidth),
        north = latitudeAt((centre - halfHeight).coerceAtLeast(0.0)),
        east = if (east == -180.0) 180.0 else east,
    )
}

/** [tiles] is exact. The size is a range, because a tile of a city can hold 40 times as much as a tile of open coast. */
data class RegionEstimate(val tiles: Int, val lowBytes: Long, val highBytes: Long) {
    val withinTileLimit: Boolean get() = tiles <= MapProvider.MAX_TILES
    val mayReachSizeLimit: Boolean get() = highBytes > MapProvider.MAX_BYTES
}

fun estimateRegion(bounds: RegionBounds, zooms: IntRange): RegionEstimate {
    require(!zooms.isEmpty() && zooms.first >= 0 && zooms.last <= MapProvider.MAX_ZOOM) { "No tiles at zoom $zooms" }
    val counts = zooms.associateWith { tileCount(bounds, it) }
    return RegionEstimate(
        tiles = counts.values.sum(),
        lowBytes = counts.entries.sumOf { (zoom, count) -> count * LOW_TILE_BYTES[zoom] },
        highBytes = counts.entries.sumOf { (zoom, count) -> count * HIGH_TILE_BYTES[zoom] },
    )
}

/** An area that ends exactly on a tile edge does not include the next tile, as in MapLibre. */
private fun tileCount(bounds: RegionBounds, zoom: Int): Int {
    val perSide = 1 shl zoom
    val acrossWorld = if (bounds.west > bounds.east) perSide else 0
    val columns = ceil(tileX(bounds.east, perSide)).toInt() - floor(tileX(bounds.west, perSide)).toInt() + acrossWorld
    val rows = ceil(tileY(bounds.south, perSide)).toInt() - floor(tileY(bounds.north, perSide)).toInt()
    // At low zooms both sides of the 180° meridian can fall in the same column.
    return columns.coerceIn(1, perSide) * rows.coerceAtLeast(1)
}

private fun tileX(longitude: Double, perSide: Int): Double = (longitude + 180.0) / 360.0 * perSide

/** Web Mercator ends at about 85° north and south, so latitudes past that count as its edge. */
private fun tileY(latitude: Double, perSide: Int): Double =
    ((1.0 - asinh(tan(latitude * PI / 180.0)) / PI) / 2.0 * perSide).coerceIn(0.0, perSide.toDouble())

// Bytes for one tile at zooms 0 to 14, from tools/regions/measure_tile_sizes.py: the 10th percentile around 60 ports of every size,
// and the 95th around 60 of the largest, because those hold far more and are what people mostly download.
private val LOW_TILE_BYTES = longArrayOf(
    49_100, 107_800, 372_400, 168_200, 67_400, 49_300, 39_900, 35_100, 21_600, 14_700, 8_300, 4_900, 2_900, 1_700, 1_000,
)
private val HIGH_TILE_BYTES = longArrayOf(
    49_100, 128_200, 845_400, 654_200, 441_300, 313_900, 218_400, 202_100, 164_800, 183_100, 113_300, 74_400, 78_900, 69_300, 125_700,
)
