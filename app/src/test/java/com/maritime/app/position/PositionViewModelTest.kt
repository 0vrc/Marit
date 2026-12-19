package com.maritime.app.position

import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneLookup
import com.maritime.app.map.ZoneSnapshotSource
import com.maritime.app.map.ZoneTime
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PositionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-19T06:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val manila = ZoneTime("Asia/Manila", 28800, "PST", false, null)
    private val lookup = ZoneLookup { _, _, _ -> PointZone.Land(manila) }
    private val snapshots = ZoneSnapshotSource { zone, _ -> if (zone == "Bad/Zone") null else ZoneTime(zone, 14400, "+04", false, null) }
    private val source = FakeLocationSource()
    private val store = FakeOperationalTimeStore()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun model() = PositionViewModel(source, store, lookup, snapshots, clock, dispatcher)
    private fun fix(ageSeconds: Long = 0) = Fix(10.3157, 123.8854, 12f, now.minusSeconds(ageSeconds))

    @Test
    fun noPermission_needsPermission() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        assertEquals(PositionState.NeedsPermission, model.state.value.position)
    }

    @Test
    fun permissionButLocationOff_locationOff() = runTest(dispatcher) {
        source.permitted = true
        source.enabled = false
        val model = model()
        runCurrent()
        assertEquals(PositionState.LocationOff, model.state.value.position)
    }

    @Test
    fun permissionAndOnWithoutFix_searchingSinceTheUpdatesStarted() = runTest(dispatcher) {
        source.permitted = true
        val model = model()
        model.setActive(true)
        runCurrent()
        assertEquals(PositionState.Searching(now), model.state.value.position)
    }

    @Test
    fun fixInCebu_isLocatedWithItsZone() = runTest(dispatcher) {
        source.permitted = true
        val model = model()
        model.setActive(true)
        runCurrent()
        source.emitted.emit(fix())
        runCurrent()
        assertEquals(PositionState.Located(fix(), PointZone.Land(manila)), model.state.value.position)
    }

    @Test
    fun fixOlderThan30Seconds_isStale() {
        assertTrue(fix(31).isStale(now))
        assertFalse(fix(29).isStale(now))
        assertFalse(fix(30).isStale(now))
    }

    @Test
    fun updatesRunOnlyWhileActive() = runTest(dispatcher) {
        source.permitted = true
        val model = model()
        runCurrent()
        assertEquals(0, source.subscribers)
        model.setActive(true)
        runCurrent()
        assertEquals(1, source.subscribers)
        model.setActive(false)
        runCurrent()
        assertEquals(0, source.subscribers)
    }

    @Test
    fun updatesDoNotRunWithoutPermissionEvenWhenActive() = runTest(dispatcher) {
        val model = model()
        model.setActive(true)
        runCurrent()
        assertEquals(0, source.subscribers)
    }

    @Test
    fun refusedPrompt_isDenied_andGrantingInSettingsLeadsToSearching() = runTest(dispatcher) {
        val model = model()
        model.setActive(true)
        model.permissionAnswered()
        runCurrent()
        assertEquals(PositionState.Denied, model.state.value.position)
        source.permitted = true
        model.refresh()
        runCurrent()
        assertEquals(PositionState.Searching(now), model.state.value.position)
        assertEquals(1, source.subscribers)
    }

    @Test
    fun shipTime_zoneIsReadByTheEngineAndUnreadableZonesAreRejected() = runTest(dispatcher) {
        val model = model()
        assertFalse(model.setOperational(OperationalTime.Zone("Bad/Zone")))
        assertTrue(model.setOperational(OperationalTime.Zone("Asia/Dubai")))
        runCurrent()
        assertEquals(ShipTime(OperationalTime.Zone("Asia/Dubai"), ZoneTime("Asia/Dubai", 14400, "+04", false, null)), model.state.value.ship)
        assertEquals(14400, model.state.value.ship.offsetSeconds)
        assertTrue(model.setOperational(OperationalTime.FixedOffset(19800)))
        runCurrent()
        assertEquals(19800, model.state.value.ship.offsetSeconds)
    }
}
