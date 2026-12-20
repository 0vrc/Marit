package com.maritime.app.regions

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

/**
 * MapLibre decides what a download requests, so its own count is the reference.
 * The regions are never started: without the INTERNET permission, a tile request crashes the process.
 */
@RunWith(AndroidJUnit4::class)
class MapLibreTileCountTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun assertSameCount(bounds: RegionBounds, zooms: IntRange) =
        assertEquals("$bounds $zooms", mapLibreCount(bounds, zooms), estimateRegion(bounds, zooms).tiles.toLong())

    @Test
    fun cebu() = assertSameCount(RegionBounds(10.25, 123.85, 10.35, 123.95), 0..14)

    @Test
    fun southWestHemispheres() = assertSameCount(RegionBounds(-23.1, -43.4, -22.7, -43.0), 0..13)

    @Test
    fun acrossThe180Meridian() {
        // MapLibre refuses an area that crosses the meridian, so it has to be saved as two.
        val halves = mapLibreCount(RegionBounds(-17.2, 179.6, -16.4, 180.0), 0..12) +
            mapLibreCount(RegionBounds(-17.2, -180.0, -16.4, -179.7), 0..12)
        val sharedAtZoom0 = 1
        assertEquals(halves - sharedAtZoom0, estimateRegion(RegionBounds(-17.2, 179.6, -16.4, -179.7), 0..12).tiles.toLong())
    }

    @Test
    fun wholeWorld() = assertSameCount(RegionBounds(-90.0, -180.0, 90.0, 180.0), 0..4)

    private fun mapLibreCount(bounds: RegionBounds, zooms: IntRange): Long {
        val required = CompletableFuture<Long>()
        var region: OfflineRegion? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            MapLibre.getInstance(context)
            val manager = OfflineManager.getInstance(context)
            val now = System.currentTimeMillis() / 1000
            manager.putResourceWithUrl(STYLE_URL, STYLE.toByteArray(), now, now + 3600, null, false)
            val area = LatLngBounds.from(bounds.north, bounds.east, bounds.south, bounds.west)
            val definition = OfflineTilePyramidRegionDefinition(STYLE_URL, area, zooms.first.toDouble(), zooms.last.toDouble(), 1f)
            manager.createOfflineRegion(
                definition,
                ByteArray(0),
                object : OfflineManager.CreateOfflineRegionCallback {
                    override fun onCreate(offlineRegion: OfflineRegion) {
                        region = offlineRegion
                        offlineRegion.getStatus(
                            object : OfflineRegion.OfflineRegionStatusCallback {
                                override fun onStatus(status: OfflineRegionStatus?) {
                                    // The style itself is one of the resources. Not precise means MapLibre could not read it.
                                    if (status?.isRequiredResourceCountPrecise == true) required.complete(status.requiredResourceCount - 1)
                                    else required.completeExceptionally(IllegalStateException("No exact count"))
                                }
                                override fun onError(error: String?) {
                                    required.completeExceptionally(IllegalStateException(error))
                                }
                            },
                        )
                    }
                    override fun onError(error: String) {
                        required.completeExceptionally(IllegalStateException(error))
                    }
                },
            )
        }
        try {
            return required.get(30, TimeUnit.SECONDS)
        } finally {
            val deleted = CompletableFuture<Unit>()
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                region?.delete(
                    object : OfflineRegion.OfflineRegionDeleteCallback {
                        override fun onDelete() { deleted.complete(Unit) }
                        override fun onError(error: String) { deleted.complete(Unit) }
                    },
                ) ?: deleted.complete(Unit)
            }
            deleted.get(30, TimeUnit.SECONDS)
        }
    }

    private companion object {
        // `.invalid` never resolves, so the style can only come from MapLibre's database.
        const val STYLE_URL = "https://maritime.invalid/tile-count-test.json"
        const val STYLE = """{"version":8,"sources":{"detail":{"type":"vector","minzoom":0,"maxzoom":14,
            "tiles":["https://maritime.invalid/{z}/{x}/{y}.pbf"]}},
            "layers":[{"id":"water","type":"fill","source":"detail","source-layer":"water"}]}"""
    }
}
