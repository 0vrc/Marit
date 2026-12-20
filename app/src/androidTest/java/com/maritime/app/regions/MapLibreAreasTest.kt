package com.maritime.app.regions

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.maritime.app.map.MapHttp
import java.io.File
import java.io.IOException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpIdentifier
import org.maplibre.android.module.http.HttpRequestUtil

/** The real MapLibre downloader with made-up tiles, so nothing is asked of the map provider. */
@RunWith(AndroidJUnit4::class)
class MapLibreAreasTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val cebu = RegionBounds(10.25, 123.85, 10.35, 123.95)
    private val aroundCebu = RegionBounds(10.0, 123.6, 10.4, 124.1)
    private val taveuni = RegionBounds(-17.0, 179.8, -16.6, -179.8)

    private var tileBytes = 1_000
    private var responseCode = 200
    private var free = 10_000_000_000L
    private val paths: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val open = AtomicInteger()
    private val mostOpen = AtomicInteger()
    private lateinit var store: MapLibreAreas

    private val fakeTiles = MapHttp.client(context).newBuilder().addInterceptor { chain ->
        // MapLibre queues 20 requests. OkHttp drops a cancelled one before it reaches the network.
        if (chain.call().isCanceled()) throw IOException("Canceled")
        if (chain.request().url.host.endsWith(".invalid")) throw UnknownHostException()
        mostOpen.accumulateAndGet(open.incrementAndGet(), ::maxOf)
        paths += chain.request().url.encodedPath
        Thread.sleep(15)
        open.decrementAndGet()
        // Random, because MapLibre compresses what it stores and the size limit counts stored bytes.
        val body = kotlin.random.Random.nextBytes(tileBytes).toResponseBody("application/x-protobuf".toMediaType())
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(responseCode).message("")
            .header("Content-Length", "$tileBytes").body(body).build()
    }.build()

    private suspend fun openStore() = MapLibreAreas(context, freeBytes = { free }).also {
        it.load()
        HttpRequestUtil.setOkHttpClient(fakeTiles)
    }

    private fun onMain(test: suspend () -> Unit) = runBlocking { withContext(Dispatchers.Main) { withTimeout(60_000) { test() } } }

    private suspend fun await(status: AreaStatus) = store.areas.first { it?.singleOrNull()?.status == status }!!.single()

    private suspend fun deleteAll() = store.areas.value!!.forEach { store.delete(it.id) }

    @Before
    fun setUp() = onMain {
        MapHttp.allowRequests(true)
        store = openStore()
        deleteAll()
    }

    @After
    fun tearDown() = onMain {
        deleteAll()
        HttpRequestUtil.setOkHttpClient(MapHttp.client(context))
    }

    @Test
    fun download_fetchesEveryCountedTileOnceAndStaysWithinFourRequests() = onMain {
        store.start("Cebu", cebu, RegionDetail.Full)
        val area = await(AreaStatus.Complete)
        assertEquals(estimateRegion(cebu, 6..14).tiles, area.tiles)
        assertEquals(area.totalTiles, area.tiles)
        assertEquals(area.tiles, paths.size)
        assertEquals(area.tiles, paths.toSet().size)
        assertTrue("${mostOpen.get()} at once", mostOpen.get() <= MapProvider.MAX_PARALLEL_REQUESTS)
    }

    @Test
    fun finishedArea_isStillFinishedAfterARestart() = onMain {
        store.start("Cebu", cebu, RegionDetail.Harbour)
        val before = await(AreaStatus.Complete)
        assertEquals(listOf(before), openStore().areas.value)
    }

    @Test
    fun acrossThe180Meridian_isOneAreaWithBothSides() = onMain {
        store.start("Taveuni", taveuni, RegionDetail.Harbour)
        val area = await(AreaStatus.Complete)
        assertEquals(taveuni, area.bounds)
        assertEquals(estimateRegion(taveuni, 6..12).tiles, area.tiles)
        store = openStore()
        assertEquals(AreaStatus.Complete, store.areas.value!!.single().status)
    }

    @Test
    fun pausedDownload_stopsAndGoesOnFromWhereItWas() = onMain {
        store.start("Cebu", cebu, RegionDetail.Full)
        store.areas.first { it!!.single().tiles >= 5 }
        store.pause(store.areas.value!!.single().id)
        delay(500)
        val asked = paths.size
        delay(700)
        assertEquals(AreaStatus.Paused, store.areas.value!!.single().status)
        assertEquals("a paused download asks for nothing", asked, paths.size)

        store.resume(store.areas.value!!.single().id)
        val area = await(AreaStatus.Complete)
        assertEquals(area.totalTiles, area.tiles)
    }

    @Test
    fun onlineMapOff_holdsADownloadAndOnLetsItFinish() = onMain {
        store.start("Cebu", cebu, RegionDetail.Full)
        store.areas.first { it!!.single().tiles >= 5 }
        MapHttp.allowRequests(false)
        delay(500)
        val asked = paths.size
        delay(1_500)
        assertEquals("nothing goes out while it is off", asked, paths.size)
        assertEquals(AreaStatus.Downloading, store.areas.value!!.single().status)

        MapHttp.allowRequests(true)
        val area = await(AreaStatus.Complete)
        assertEquals(area.totalTiles, area.tiles)
    }

    @Test
    fun unfinishedDownload_comesBackPausedAfterARestart() = onMain {
        store.start("Cebu", aroundCebu, RegionDetail.Full)
        store.areas.first { it!!.single().tiles >= 80 }
        store.pause(store.areas.value!!.single().id)
        delay(500)
        store = openStore()
        val area = store.areas.value!!.single()
        assertEquals(AreaStatus.Paused, area.status)
        assertTrue("${area.tiles} tiles kept", area.tiles in 64 until area.totalTiles)
        store.resume(area.id)
        await(AreaStatus.Complete)
    }

    @Test
    fun sizeLimit_stopsTheDownloadBelowFiftyMegabytes() = onMain {
        tileBytes = 250_000
        store.start("Cebu", aroundCebu, RegionDetail.Full)
        await(AreaStatus.SizeLimit)
        delay(1_000)
        val fetched = paths.size * tileBytes.toLong()
        assertTrue("$fetched bytes", fetched in 40_000_000..MapProvider.MAX_BYTES)
        assertEquals(AreaStatus.SizeLimit, openStore().areas.value!!.single().status)
    }

    @Test
    fun almostFullPhone_stopsTheDownloadAndResumesOnceThereIsSpace() = onMain {
        free = MapLibreAreas.SPARE_BYTES - 1
        store.start("Cebu", cebu, RegionDetail.Harbour)
        val area = await(AreaStatus.StorageFull)
        free = 10_000_000_000L
        store.resume(area.id)
        await(AreaStatus.Complete)
    }

    /** MapLibre itself reports nothing until it has stored 64 tiles. */
    @Test
    fun progress_movesTileByTile() = onMain {
        store.start("Cebu", aroundCebu, RegionDetail.Full)
        val area = store.areas.first { it!!.single().tiles in 1..60 }!!.single()
        assertEquals(AreaStatus.Downloading, area.status)
        store.areas.first { it!!.single().tiles > area.tiles }
    }

    @Test
    fun refusingProvider_isNotAskedAgainAndAgain() = onMain {
        responseCode = 503
        store.start("Cebu", cebu, RegionDetail.Full)
        await(AreaStatus.ProviderError)
        delay(500)
        val asked = paths.size
        delay(3_000)
        assertEquals(asked, paths.size)
        assertTrue("$asked requests", asked <= 12)
    }

    @Test
    fun deletedArea_isGoneAfterARestart() = onMain {
        store.start("Cebu", cebu, RegionDetail.Coast)
        store.delete(await(AreaStatus.Complete).id)
        assertEquals(emptyList<OfflineArea>(), store.areas.value)
        assertEquals(emptyList<OfflineArea>(), openStore().areas.value)
    }

    /** Clearing also removes the style that a download reads first. */
    @Test
    fun afterClearingTheCache_downloadsStillWork() = onMain {
        store.start("Cebu", aroundCebu, RegionDetail.Full)
        store.areas.first { it!!.single().tiles >= 5 }
        store.pause(store.areas.value!!.single().id)
        store.clearCache()
        store.resume(store.areas.value!!.single().id)
        store.delete(await(AreaStatus.Complete).id)
        store.start("Cebu", cebu, RegionDetail.Coast)
        val area = await(AreaStatus.Complete)
        assertEquals(area.totalTiles, area.tiles)
    }

    @Test
    fun storage_matchesTheFileAndClearingKeepsTheSavedArea() = onMain {
        tileBytes = 20_000
        store.start("Cebu", cebu, RegionDetail.Full)
        val area = await(AreaStatus.Complete)
        val file = File(context.filesDir, "mbgl-offline.db")
        assertEquals(file.length() + MapHttp.client(context).cache!!.size(), area.bytes + store.cacheBytes())

        store.clearCache()
        assertTrue("${store.cacheBytes()} bytes left", store.cacheBytes() < 1_000_000)
        store = openStore()
        assertEquals(listOf(area), store.areas.value)
    }

    /** MapLibre limits its cache to 50 MB. Saved areas must not count towards that, or the second would push out the first. */
    @Test
    fun savedAreas_surviveMoreThanTheCacheLimit() = onMain {
        tileBytes = 200_000
        repeat(6) { store.start("Cebu $it", cebu.copy(south = 10.25 - it, north = 10.35 - it), RegionDetail.Full) }
        store.areas.first { areas -> areas!!.all { it.status == AreaStatus.Complete } }
        assertTrue(File(context.filesDir, "mbgl-offline.db").length() > 55_000_000)
        store = openStore()
        store.areas.value!!.forEach { assertEquals(it.name, it.totalTiles, it.tiles) }
    }

    /** The provider asks for a User-Agent that names the app. */
    @Test
    fun requestsNameTheApp() = assertTrue(HttpIdentifier.getIdentifier(), HttpIdentifier.getIdentifier().startsWith("app.maritime.worldtime/"))
}
