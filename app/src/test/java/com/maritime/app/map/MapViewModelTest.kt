package com.maritime.app.map

import androidx.lifecycle.SavedStateHandle
import com.maritime.app.position.FakeLocationSource
import com.maritime.app.position.Fix
import com.maritime.engine.HorizonDay
import com.maritime.engine.SunDay
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val start = Instant.parse("2026-03-29T00:00:00Z")

    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = start.plusMillis(dispatcher.scheduler.currentTime)
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val noSun = SunLookup { _, _, _, _ -> null }

    private class CountingLookup : ZoneLookup {
        val calls = mutableListOf<Pair<Double, Double>>()
        override fun at(latitude: Double, longitude: Double, now: Instant): PointZone {
            calls += latitude to longitude
            return PointZone.Land(ZoneTime("Test/Zone", latitude.toInt(), null, false, null))
        }
    }

    @Test
    fun fiftyMovesInOneSecond_makeAtMostTenLookups_andTheLastPositionWins() = runTest(dispatcher) {
        val lookup = CountingLookup()
        val model = MapViewModel(SavedStateHandle(), lookup, noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)
        runCurrent()
        val initial = lookup.calls.size

        repeat(50) { i ->
            model.crosshairMoved(i.toDouble(), i.toDouble())
            advanceTimeBy(20)
        }
        val whileMoving = lookup.calls.size - initial
        advanceTimeBy(300)

        assertTrue("lookups while moving: $whileMoving", whileMoving in 5..10)
        assertEquals(49.0 to 49.0, lookup.calls.last())
        assertEquals(PointState(49.0, 49.0, PointZone.Land(ZoneTime("Test/Zone", 49, null, false, null))), model.point.value)
    }

    @Test
    fun coordinatesFollowTheCrosshairBeforeTheLookupFinishes() = runTest(dispatcher) {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)
        runCurrent()

        model.crosshairMoved(12.5, -45.0)

        assertEquals(12.5, model.point.value.latitude, 0.0)
        assertEquals(-45.0, model.point.value.longitude, 0.0)
    }

    @Test
    fun beforeTheFirstLookup_theZoneIsLooking() {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        assertEquals(PointState(20.0, 0.0, PointZone.Looking), model.point.value)
    }

    @Test
    fun whenTheOffsetExpires_theSamePointIsLookedUpAgain() = runTest(dispatcher) {
        val transition = start.plusSeconds(3600)
        val lookup = ZoneLookup { _, _, now ->
            val after = !now.isBefore(transition)
            PointZone.Land(ZoneTime("Europe/Lisbon", if (after) 3600 else 0, null, after, if (after) null else transition))
        }
        val model = MapViewModel(SavedStateHandle(), lookup, noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)
        runCurrent()
        assertEquals(0, (model.point.value.zone as PointZone.Land).time.offsetSeconds)

        advanceTimeBy(3_599_000)
        assertEquals(0, (model.point.value.zone as PointZone.Land).time.offsetSeconds)

        advanceTimeBy(2_000)
        assertEquals(3600, (model.point.value.zone as PointZone.Land).time.offsetSeconds)
    }

    @Test
    fun withoutASavedCamera_theMapStartsOverTheAtlantic() {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        assertEquals(MapCamera(20.0, 0.0, 1.0, 0.0), model.camera)
    }

    @Test
    fun aSettledCamera_isRestoredByTheNextViewModel() {
        val handle = SavedStateHandle()
        MapViewModel(handle, CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher).cameraSettled(MapCamera(10.3, 123.9, 5.0, 30.0))

        val restored = MapViewModel(handle, CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        assertEquals(MapCamera(10.3, 123.9, 5.0, 30.0), restored.camera)
        assertEquals(10.3, restored.point.value.latitude, 0.0)
    }

    @Test
    fun aSettledCamera_isWhereTheNextMapStarts_whenTheViewModelSurvivesRotation() {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        model.cameraSettled(MapCamera(41.2, -136.3, 3.0, 0.0))

        assertEquals(MapCamera(41.2, -136.3, 3.0, 0.0), model.camera)
    }

    @Test
    fun cameraCommands_reachTheMapInTheOrderSent() = runTest(dispatcher) {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        model.send(CameraCommand.MoveTo(14.6, 121.0, 8.0))
        model.send(CameraCommand.ZoomIn)
        model.send(CameraCommand.MoveTo(-33.9, 18.4, null))

        assertEquals(
            listOf(CameraCommand.MoveTo(14.6, 121.0, 8.0), CameraCommand.ZoomIn, CameraCommand.MoveTo(-33.9, 18.4, null)),
            model.cameraCommands.take(3).toList(),
        )
    }

    @Test
    fun locate_movesToTheFixWithoutZoomingOut() = runTest(dispatcher) {
        val location = FakeLocationSource().apply { current = Fix(35.6895, 139.6917, 5f, start) }
        val handle = SavedStateHandle()
        val model = MapViewModel(handle, CountingLookup(), noSun, clock, location, FakeLayers(), dispatcher)

        model.locate()
        runCurrent()
        model.cameraSettled(MapCamera(0.0, 0.0, 12.0, 0.0))
        model.locate()
        runCurrent()

        assertEquals(
            listOf(CameraCommand.MoveTo(35.6895, 139.6917, 10.0), CameraCommand.MoveTo(35.6895, 139.6917, 12.0)),
            model.cameraCommands.take(2).toList(),
        )
    }

    @Test
    fun locate_withoutAFix_reportsUnavailable() = runTest(dispatcher) {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(), dispatcher)

        model.locate()
        runCurrent()

        assertEquals(listOf(Unit), model.locationUnavailable.take(1).toList())
    }

    private class FakeLayers(saved: MapLayers = MapLayers(), private val failing: Boolean = false) : MapLayersStore {
        override val value = MutableStateFlow(saved)
        override suspend fun set(value: MapLayers) {
            if (failing) throw IOException("disk full")
            this.value.value = value
        }
    }

    @Test
    fun savedLayers_areUsedAndAChoiceIsKeptForTheNextStart() = runTest(dispatcher) {
        val store = FakeLayers(MapLayers(night = false, zoneBorders = false))
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), store, dispatcher)
        runCurrent()
        assertEquals(MapLayers(night = false, zoneBorders = false), model.layers.value)

        model.setLayers(MapLayers(night = false, zoneBorders = true))
        runCurrent()

        val next = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), store, dispatcher)
        runCurrent()
        assertEquals(MapLayers(night = false, zoneBorders = true), next.layers.value)
    }

    @Test
    fun aLayerChoice_stillAppliesWhenItCannotBeSaved() = runTest(dispatcher) {
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), noSun, clock, FakeLocationSource(), FakeLayers(failing = true), dispatcher)
        runCurrent()

        model.setLayers(MapLayers(night = true, zoneBorders = true))
        runCurrent()

        assertEquals(MapLayers(night = true, zoneBorders = true), model.layers.value)
    }

    @Test
    fun sunTimesFollowThePoint_andRefreshWhenTheLocalDayEnds() = runTest(dispatcher) {
        val calls = mutableListOf<Instant>()
        val sun = SunLookup { _, _, zone, now ->
            calls += now
            // runTest keeps running the model until nothing is scheduled, so the days must end.
            if (calls.size > 2) return@SunLookup null
            val from = now.epochSecond
            val all = HorizonDay.AlwaysAbove
            SunToday(SunDay(from, from + 600, emptyList(), all, all, all, all), listOf(ZoneTime(zone, 0, null, false, null)))
        }
        val model = MapViewModel(SavedStateHandle(), CountingLookup(), sun, clock, FakeLocationSource(), FakeLayers(), dispatcher)
        runCurrent()
        assertEquals(start.epochSecond, model.point.value.sun?.day?.startUnixSeconds)

        advanceTimeBy(601_000)

        assertEquals(listOf(start, start.plusSeconds(600)), calls)
        assertEquals(start.epochSecond + 600, model.point.value.sun?.day?.startUnixSeconds)
    }
}
