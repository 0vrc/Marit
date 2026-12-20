package com.maritime.app.regions

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import com.maritime.app.map.DetailCover
import com.maritime.app.map.MapHttp
import com.maritime.app.map.MapTile
import com.maritime.app.map.setUpMapLibre
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

/**
 * Keeps everything in MapLibre's own database, with the name and bounds in each region's metadata. A second table could
 * disagree with it after a crash or a restored backup. An area across the 180° meridian is two MapLibre regions with one id.
 */
class MapLibreAreas(
    private val context: Context,
    private val clock: Clock = Clock.systemUTC(),
    private val freeBytes: () -> Long = { freeSpace(context) },
) : OfflineAreas {
    private data class Notes(
        val id: String,
        val name: String,
        val detail: RegionDetail,
        val bounds: RegionBounds,
        val createdAt: Long,
        /** [AreaStatus.Complete], [AreaStatus.SizeLimit], or null while there is more to download. */
        val ended: AreaStatus? = null,
    ) {
        val zooms = DetailCover.DETAIL_MIN_ZOOM..detail.maxZoom
        val totalTiles = estimateRegion(bounds, zooms).tiles
    }

    private class Part(val region: OfflineRegion, val bounds: RegionBounds, zooms: IntRange) {
        val count = DownloadCount(estimateRegion(bounds, zooms).tiles)
        var complete = false
    }

    private class Area(val notes: Notes, val parts: List<Part>, var status: AreaStatus) {
        var providerErrors = 0

        // MapLibre counts from zero again on every resume, so the screen keeps the highest count.
        var shownTiles = 0
        var shownBytes = 0L
        val bytes get() = parts.sumOf { it.count.bytes }

        fun show() {
            shownTiles = maxOf(shownTiles, parts.sumOf { it.count.tiles })
            shownBytes = maxOf(shownBytes, bytes)
        }

        /** Only what works offline. */
        fun showStored() {
            parts.forEach { it.count.forgetWaiting() }
            shownTiles = parts.sumOf { it.count.storedTiles }
            shownBytes = bytes
        }
    }

    private val _areas = MutableStateFlow<List<OfflineArea>?>(null)
    override val areas: StateFlow<List<OfflineArea>?> = _areas.asStateFlow()

    private val _cacheClears = MutableStateFlow(0)
    override val cacheClears: StateFlow<Int> = _cacheClears.asStateFlow()

    private var known: MutableList<Area>? = null
    private val loading = Mutex()
    private val manager by lazy { OfflineManager.getInstance(context) }

    override suspend fun load() = withContext(Dispatchers.Main.immediate) {
        loading.withLock {
            if (known != null) return@withLock
            withContext(Dispatchers.Default) { System.loadLibrary("maplibre") }
            setUpMapLibre(context)
            val main = Handler(Looper.getMainLooper())
            MapHttp.onTile = { tile, bytes -> main.post { tileArrived(tile, bytes) } }
            val regions = listRegions().mapNotNull { region -> notesOf(region)?.let { it to region } }
            known = regions.groupBy { it.first.id }.values.map { parts ->
                val notes = parts.first().first
                // The app may have closed between creating the two halves.
                val halves = notes.bounds.halves().map { half ->
                    val saved = parts.firstOrNull { it.second.covers(half) }?.second
                    Part(saved ?: createRegion(notes, half), half, notes.zooms).also { part ->
                        statusOf(part.region)?.let { part.count.stored(it.completedTileCount.toInt(), it.completedResourceSize) }
                    }
                }
                val ended = notes.ended?.takeIf { end -> parts.size == halves.size && parts.all { it.first.ended == end } }
                Area(notes, halves, ended ?: AreaStatus.Paused).apply { show() }
            }.toMutableList()
            publish()
        }
    }

    override suspend fun start(name: String, bounds: RegionBounds, detail: RegionDetail) = withContext(Dispatchers.Main.immediate) {
        load()
        val notes = Notes(UUID.randomUUID().toString(), name, detail, bounds, clock.millis())
        val created = mutableListOf<Part>()
        try {
            bounds.halves().forEach { created += Part(createRegion(notes, it), it, notes.zooms) }
        } catch (e: IOException) {
            created.forEach { deleteRegion(it.region) }
            throw e
        }
        known!!.add(Area(notes, created, AreaStatus.Paused))
        resume(notes.id)
    }

    override fun pause(id: String) {
        val area = find(id) ?: return
        if (area.status == AreaStatus.Downloading) stop(area, AreaStatus.Paused)
    }

    override fun resume(id: String) {
        val area = find(id) ?: return
        if (area.status == AreaStatus.Downloading || area.status == AreaStatus.Complete) return
        area.status = AreaStatus.Downloading
        area.providerErrors = 0
        storeStyle()
        area.parts.forEach { part ->
            part.count.forgetWaiting()
            part.region.setObserver(observer(area, part))
            part.region.setDownloadState(OfflineRegion.STATE_ACTIVE)
        }
        publish()
    }

    override suspend fun delete(id: String): Unit = withContext(Dispatchers.Main.immediate) {
        val area = find(id) ?: return@withContext
        if (area.status == AreaStatus.Downloading) stop(area, AreaStatus.Paused)
        area.parts.forEach { deleteRegion(it.region) }
        known!!.remove(area)
        publish()
        // MapLibre keeps a deleted region's tiles as cache, so without this the phone gets no space back.
        try {
            clearCache()
        } catch (_: IOException) {
            // The area is gone either way, and the user can still clear the cache by hand.
        }
    }

    override suspend fun cacheBytes(): Long = withContext(Dispatchers.Main.immediate) {
        val saved = known.orEmpty().sumOf { area -> area.parts.sumOf { it.count.storedBytes } }
        val files = withContext(Dispatchers.IO) {
            File(context.filesDir, "mbgl-offline.db").length() + (MapHttp.client(context).cache?.size() ?: 0L)
        }
        // Two areas that overlap share their tiles, so together they can count for more than the file.
        (files - saved).coerceAtLeast(0L)
    }

    override suspend fun clearCache(): Unit = withContext(Dispatchers.Main.immediate) {
        load()
        clearViewedTiles()
        withContext(Dispatchers.IO) {
            try {
                MapHttp.client(context).cache?.evictAll()
            } catch (_: IOException) {
                // Android clears this folder itself when space runs out.
            }
        }
        _cacheClears.value++
    }

    private fun tileArrived(tile: MapTile, bytes: Long) {
        known?.forEach { area ->
            if (area.status != AreaStatus.Downloading || tile.zoom !in area.notes.zooms) return@forEach
            val part = area.parts.firstOrNull { it.bounds.overlaps(tile) } ?: return@forEach
            part.count.arrived(tile, bytes)
            checkLimits(area)
        }
    }

    private fun checkLimits(area: Area) {
        area.show()
        when {
            area.bytes >= STOP_BYTES -> end(area, AreaStatus.SizeLimit)
            freeBytes() < SPARE_BYTES -> stop(area, AreaStatus.StorageFull)
            else -> publish()
        }
    }

    private fun observer(area: Area, part: Part) = object : OfflineRegion.OfflineRegionObserver {
        override fun onStatusChanged(status: OfflineRegionStatus) {
            if (area.status != AreaStatus.Downloading) return
            part.count.stored(status.completedTileCount.toInt(), status.completedResourceSize)
            part.complete = status.isRequiredResourceCountPrecise && status.isComplete
            if (area.parts.all { it.complete }) end(area, AreaStatus.Complete) else checkLimits(area)
        }

        override fun onError(error: OfflineRegionError) {
            // Without a connection MapLibre waits for one and goes on by itself.
            if (error.reason == OfflineRegionError.REASON_CONNECTION || area.status != AreaStatus.Downloading) return
            if (++area.providerErrors >= MAX_PROVIDER_ERRORS) stop(area, AreaStatus.ProviderError)
        }

        override fun mapboxTileCountLimitExceeded(limit: Long) = Unit
    }

    private fun stop(area: Area, status: AreaStatus) {
        area.status = status
        area.parts.forEach { it.region.setDownloadState(OfflineRegion.STATE_INACTIVE) }
        publish()
    }

    /** Recorded, because the status MapLibre gives for a region at rest can ask for more tiles than the download did. */
    private fun end(area: Area, status: AreaStatus) {
        area.showStored()
        stop(area, status)
        val metadata = area.notes.copy(ended = status).toBytes()
        area.parts.forEach {
            it.region.updateMetadata(
                metadata,
                object : OfflineRegion.OfflineRegionUpdateMetadataCallback {
                    override fun onUpdate(metadata: ByteArray) = Unit
                    // The area then comes back paused, and resuming it finds every tile already there.
                    override fun onError(error: String) = Unit
                },
            )
        }
    }

    private fun find(id: String) = known?.firstOrNull { it.notes.id == id }

    private fun publish() {
        _areas.value = known!!.sortedByDescending { it.notes.createdAt }.map { area ->
            OfflineArea(
                id = area.notes.id,
                name = area.notes.name,
                detail = area.notes.detail,
                bounds = area.notes.bounds,
                tiles = area.shownTiles.coerceAtMost(area.notes.totalTiles),
                totalTiles = area.notes.totalTiles,
                bytes = area.shownBytes,
                status = area.status,
            )
        }
    }

    /** MapLibre can only read a download's style over the web, so the app puts one in its database under an address that never resolves.
     * Before every start, because clearing the cache removes it. */
    private fun storeStyle() {
        val now = clock.instant().epochSecond
        manager.putResourceWithUrl(STYLE_URL, STYLE.toByteArray(), now, now + TEN_YEARS_SECONDS, null, false)
    }

    private suspend fun listRegions(): List<OfflineRegion> = suspendCancellableCoroutine { result ->
        manager.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) = result.resume(offlineRegions.orEmpty().toList())
                override fun onError(error: String) = result.fail(error)
            },
        )
    }

    private suspend fun createRegion(notes: Notes, bounds: RegionBounds): OfflineRegion = suspendCancellableCoroutine { result ->
        val definition = OfflineTilePyramidRegionDefinition(
            STYLE_URL, bounds.toLatLngBounds(), DetailCover.DETAIL_MIN_ZOOM.toDouble(), notes.detail.maxZoom.toDouble(), 1f,
        )
        manager.createOfflineRegion(
            definition,
            notes.toBytes(),
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) = result.resume(offlineRegion)
                override fun onError(error: String) = result.fail(error)
            },
        )
    }

    private suspend fun statusOf(region: OfflineRegion): OfflineRegionStatus? = suspendCancellableCoroutine { result ->
        region.getStatus(
            object : OfflineRegion.OfflineRegionStatusCallback {
                override fun onStatus(status: OfflineRegionStatus?) = result.resume(status)
                override fun onError(error: String?) = result.resume(null)
            },
        )
    }

    private suspend fun deleteRegion(region: OfflineRegion): Unit = suspendCancellableCoroutine { result ->
        region.delete(
            object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() = result.resume(Unit)
                override fun onError(error: String) = result.fail(error)
            },
        )
    }

    private suspend fun clearViewedTiles(): Unit = suspendCancellableCoroutine { result ->
        manager.clearAmbientCache(
            object : OfflineManager.FileSourceCallback {
                override fun onSuccess() = result.resume(Unit)
                override fun onError(message: String) = result.fail(message)
            },
        )
    }

    private fun CancellableContinuation<*>.fail(message: String?) = resumeWithException(IOException(message))

    private fun Notes.toBytes(): ByteArray = JSONObject()
        .put("id", id).put("name", name).put("detail", detail.name).put("createdAt", createdAt).put("ended", ended?.name)
        .put("south", bounds.south).put("west", bounds.west).put("north", bounds.north).put("east", bounds.east)
        .toString().toByteArray()

    /** Null for a region this app did not make. */
    private fun notesOf(region: OfflineRegion): Notes? = try {
        val json = JSONObject(String(region.metadata))
        Notes(
            json.getString("id"), json.getString("name"), RegionDetail.valueOf(json.getString("detail")),
            RegionBounds(json.getDouble("south"), json.getDouble("west"), json.getDouble("north"), json.getDouble("east")),
            json.getLong("createdAt"), json.optString("ended").takeIf { it.isNotEmpty() }?.let(AreaStatus::valueOf),
        )
    } catch (_: JSONException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        /** Kept free for the rest of the phone. */
        const val SPARE_BYTES = 200_000_000L

        // MapLibre queues 20 requests, and all of them can still arrive after the app stops a download. A tile is under 250 KB.
        const val STOP_BYTES = MapProvider.MAX_BYTES - 5_000_000

        private const val MAX_PROVIDER_ERRORS = 3
        private const val TEN_YEARS_SECONDS = 10L * 365 * 24 * 3600
        private const val STYLE_URL = "https://maritime.invalid/styles/detail-1.json"
        private const val STYLE = """{"version":8,"sources":{"detail":{"type":"vector","tiles":["${MapProvider.TILES}"],
            "minzoom":${DetailCover.DETAIL_MIN_ZOOM},"maxzoom":${MapProvider.MAX_ZOOM}}},
            "layers":[{"id":"water","type":"fill","source":"detail","source-layer":"water"}]}"""
    }
}

fun freeSpace(context: Context): Long = StatFs(context.filesDir.path).availableBytes

private fun OfflineRegion.covers(half: RegionBounds) = abs((definition.bounds?.longitudeWest ?: 0.0) - half.west) < 1e-6

private fun RegionBounds.toLatLngBounds() = LatLngBounds.from(north, east, south, west)
