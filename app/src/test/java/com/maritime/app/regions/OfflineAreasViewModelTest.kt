package com.maritime.app.regions

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineAreasViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val cebu = RegionBounds(10.25, 123.85, 10.35, 123.95)

    private class FakeAreas(private val broken: Boolean = false) : OfflineAreas {
        val started = mutableListOf<String>()
        override val areas = MutableStateFlow<List<OfflineArea>?>(null)
        override suspend fun load() = Unit
        override suspend fun start(name: String, bounds: RegionBounds, detail: RegionDetail) {
            if (broken) throw IOException()
            started += name
        }
        override fun pause(id: String) = Unit
        override fun resume(id: String) = Unit
        override suspend fun delete(id: String) = Unit
        override val cacheClears = MutableStateFlow(0)
        override suspend fun cacheBytes() = if (cacheClears.value == 0) 2_000_000L else 0L
        override suspend fun clearCache() {
            cacheClears.value++
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun model(areas: OfflineAreas, largest: String? = null, free: Long = 10_000_000_000) =
        OfflineAreasViewModel(areas, { largest }, { free }, dispatcher)

    @Test
    fun areaIsNamedAfterThePickedPlaceThenTheLargestThenTheCentre() = runTest(dispatcher) {
        val areas = FakeAreas()
        for ((picked, largest) in listOf("Port of Cebu" to "Cebu City", null to "Cebu City", null to null)) {
            val model = model(areas, largest)
            model.download(cebu, RegionDetail.Full, picked)
            assertEquals(AreaEvent.Started, model.events.first())
        }
        assertEquals(listOf("Port of Cebu", "Cebu City", "10°18.00′ N, 123°54.00′ E"), areas.started)
    }

    @Test
    fun withoutEnoughSpace_nothingStartsAndTheMissingSpaceIsSaid() = runTest(dispatcher) {
        val areas = FakeAreas()
        val needed = estimateRegion(cebu, 6..14).highBytes + MapLibreAreas.SPARE_BYTES
        val model = model(areas, free = needed - 7_000_000)
        model.download(cebu, RegionDetail.Full, null)
        assertEquals(AreaEvent.NotEnoughSpace(7_000_000), model.events.first())
        assertEquals(emptyList<String>(), areas.started)
    }

    @Test
    fun tappingDownloadTwice_savesOneArea() = runTest(dispatcher) {
        val areas = FakeAreas()
        val model = model(areas)
        repeat(2) { model.download(cebu, RegionDetail.Full, "Cebu") }
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Cebu"), areas.started)
    }

    @Test
    fun cacheSize_isMeasuredOnceTheAreasAreReadAndAgainAfterClearing() = runTest(dispatcher) {
        val areas = FakeAreas()
        val model = model(areas)
        val sizes = mutableListOf<Long?>()
        backgroundScope.launch { model.cacheBytes.collect { sizes += it } }
        testScheduler.runCurrent()
        areas.areas.value = emptyList()
        testScheduler.runCurrent()
        model.clearCache()
        testScheduler.runCurrent()
        assertEquals(listOf(null, 2_000_000L, 0L), sizes)
    }

    @Test
    fun storageError_isReported() = runTest(dispatcher) {
        val model = model(FakeAreas(broken = true))
        model.download(cebu, RegionDetail.Full, "Cebu")
        assertEquals(AreaEvent.Failed, model.events.first())
    }

    /** A saved tile is found by its address, so the download and the map must ask for the same one. */
    @Test
    fun mapStyles_useTheDownloadAddress() {
        for (theme in listOf("dark", "light")) {
            assertTrue(theme, "\"${MapProvider.TILES}\"" in File("src/main/assets/map/style-$theme.json").readText())
        }
    }
}
