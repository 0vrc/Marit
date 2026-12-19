package com.maritime.app.places

import com.maritime.app.map.ZoneSnapshotSource
import com.maritime.app.map.ZoneTime
import com.maritime.app.map.formatDifference
import com.maritime.app.map.formatLocalTime
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlacesViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeStore : PlacesStore {
        override val places = MutableStateFlow<List<SavedPlace>>(emptyList())
        override val groups = MutableStateFlow<List<PlaceGroup>>(emptyList())
        override suspend fun add(name: String, latitude: Double, longitude: Double, zoneId: String, groupName: String?) = TODO()
        override suspend fun update(id: Long, name: String, groupName: String?) = TODO()
        override suspend fun delete(id: Long) = TODO()
        override suspend fun restore(place: SavedPlace, groupName: String?) = TODO()
        override suspend fun move(id: Long, up: Boolean) = TODO()
        override suspend fun deleteGroup(id: Long) = TODO()
    }

    private class FakeSnapshots(private val zones: Map<String, ZoneTime>) : ZoneSnapshotSource {
        var calls = 0
        override fun snapshot(zone: String, now: Instant): ZoneTime? {
            calls++
            return zones[zone]
        }
    }

    private val manila = ZoneTime("Asia/Manila", 28800, "PST", false, null)
    private val kiritimati = ZoneTime("Pacific/Kiritimati", 50400, "+14", false, null)

    private fun place(id: Long, name: String, zoneId: String, groupId: Long? = null, order: Int = id.toInt()) =
        SavedPlace(id, name, 0.0, 0.0, zoneId, groupId, order, Instant.EPOCH)

    private fun clockAt(instant: String) = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)

    private fun rows(model: PlacesViewModel) = (model.state.value as PlacesUiState.Content).sections.flatMap { it.rows }

    @Test
    fun manilaAgainstAUtcDevice_is8HoursAheadOnTheSameDay() = runTest(dispatcher) {
        val clock = clockAt("2026-12-19T03:58:00Z")
        val store = FakeStore().apply { places.value = listOf(place(1, "Manila", "Asia/Manila")) }
        val model = PlacesViewModel(store, FakeSnapshots(mapOf("Asia/Manila" to manila)), clock, dispatcher)
        runCurrent()

        val zone = rows(model).single().zone!!
        val now = clock.instant()
        val deviceOffset = clock.zone.rules.getOffset(now).totalSeconds

        assertEquals("11:58", formatLocalTime(now, zone.offsetSeconds, true, Locale.US))
        assertEquals(
            "8 h ahead of your device",
            formatDifference(zone.offsetSeconds, deviceOffset, "same", "%s ahead of your device", "%s behind your device"),
        )
        assertEquals(DayRelation.Same, dayRelation(now, zone.offsetSeconds, deviceOffset))
    }

    @Test
    fun kiritimatiAtNoonUtc_isAlreadyTomorrow() = runTest(dispatcher) {
        val clock = clockAt("2026-12-19T12:00:00Z")
        val store = FakeStore().apply { places.value = listOf(place(1, "Kiritimati", "Pacific/Kiritimati")) }
        val model = PlacesViewModel(store, FakeSnapshots(mapOf("Pacific/Kiritimati" to kiritimati)), clock, dispatcher)
        runCurrent()

        val zone = rows(model).single().zone!!

        assertEquals("02:00", formatLocalTime(clock.instant(), zone.offsetSeconds, true, Locale.US))
        assertEquals(DayRelation.Tomorrow, dayRelation(clock.instant(), zone.offsetSeconds, 0))
    }

    @Test
    fun aZoneBehindTheDevice_isYesterdayWhenTheDateIsEarlier() {
        assertEquals(DayRelation.Yesterday, dayRelation(Instant.parse("2026-12-19T03:00:00Z"), -18000, 0))
    }

    @Test
    fun anEmptyStore_isEmpty_andBeforeTheFirstReadItIsLoading() = runTest(dispatcher) {
        val model = PlacesViewModel(FakeStore(), FakeSnapshots(emptyMap()), clockAt("2026-12-19T00:00:00Z"), dispatcher)
        assertEquals(PlacesUiState.Loading, model.state.value)

        runCurrent()

        assertEquals(PlacesUiState.Empty, model.state.value)
    }

    @Test
    fun ungroupedPlacesComeFirst_thenGroupsInOrder_andMovesStopAtTheEdges() = runTest(dispatcher) {
        val store = FakeStore().apply {
            groups.value = listOf(PlaceGroup(7, "Pacific", 0), PlaceGroup(8, "Asia", 1))
            places.value = listOf(
                place(1, "Fiji", "Pacific/Fiji", groupId = 7),
                place(2, "Manila", "Asia/Manila", groupId = 8),
                place(3, "Lisbon", "Europe/Lisbon"),
                place(4, "Samoa", "Pacific/Apia", groupId = 7),
            )
        }
        val model = PlacesViewModel(store, FakeSnapshots(emptyMap()), clockAt("2026-12-19T00:00:00Z"), dispatcher)
        runCurrent()

        val sections = (model.state.value as PlacesUiState.Content).sections
        assertEquals(listOf(null, "Pacific", "Asia"), sections.map { it.name })
        assertEquals(listOf("Fiji", "Samoa"), sections[1].rows.map { it.place.name })
        assertEquals(listOf(false, true), sections[1].rows.map { it.canMoveUp })
        assertEquals(listOf(true, false), sections[1].rows.map { it.canMoveDown })
        assertEquals(listOf(false, false), sections[0].rows.map { it.canMoveUp } + sections[2].rows.map { it.canMoveDown })
    }

    @Test
    fun aZoneTheEngineCannotRead_hasNoSnapshot() = runTest(dispatcher) {
        val store = FakeStore().apply { places.value = listOf(place(1, "Lost", "Mars/Olympus")) }
        val model = PlacesViewModel(store, FakeSnapshots(emptyMap()), clockAt("2026-12-19T00:00:00Z"), dispatcher)
        runCurrent()

        assertEquals(null, rows(model).single().zone)
    }

    @Test
    fun snapshotsAreReusedUntilTheyExpire_thenReadAgain() = runTest(dispatcher) {
        val until = Instant.parse("2026-12-19T06:00:00Z")
        var calls = 0
        val snapshots = ZoneSnapshotSource { _, now ->
            calls++
            if (now.isBefore(until)) manila.copy(validUntil = until) else manila.copy(offsetSeconds = 32400, validUntil = null)
        }
        val start = Instant.parse("2026-12-19T03:00:00Z")
        val clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: java.time.ZoneId) = this
            override fun instant(): Instant = start.plusMillis(dispatcher.scheduler.currentTime)
        }
        val store = FakeStore().apply { places.value = listOf(place(1, "A", "Asia/Manila")) }
        val model = PlacesViewModel(store, snapshots, clock, dispatcher)
        runCurrent()

        store.places.value = listOf(place(1, "A", "Asia/Manila"), place(2, "B", "Asia/Manila"))
        runCurrent()
        assertEquals(2, rows(model).size)
        assertEquals(1, calls)
        assertEquals(28800, rows(model)[0].zone?.offsetSeconds)

        advanceTimeBy(3 * 3_600_000L + 2_000L)
        runCurrent()

        assertEquals(2, calls)
        assertEquals(32400, rows(model)[0].zone?.offsetSeconds)
    }

    @Test
    fun compare_putsTheDeviceAndUtcFirst_andFlagsAPlaceWithoutRules() = runTest(dispatcher) {
        val store = FakeStore().apply { places.value = listOf(place(1, "Manila", "Asia/Manila"), place(2, "Lost", "X/Y")) }
        val model = PlacesViewModel(store, FakeSnapshots(mapOf("Asia/Manila" to manila)), clockAt("2026-12-19T03:58:00Z"), dispatcher)
        backgroundScope.launch { model.compare.collect {} }
        runCurrent()

        val state = model.compare.value!!
        assertEquals(Instant.parse("2026-12-19T03:00:00Z"), state.start)
        assertEquals(
            listOf(CompareLabel.Device, CompareLabel.Utc, CompareLabel.Place(1, "Manila"), CompareLabel.Place(2, "Lost")),
            state.rows.map { it.label },
        )
        assertEquals(listOf(true, true, true, false), state.rows.map { it.hasData })
        assertEquals(listOf(0, 0, 28800, 0), state.rows.map { it.at(state.start).offsetSeconds })
    }
}
