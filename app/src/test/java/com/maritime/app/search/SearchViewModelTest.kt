package com.maritime.app.search

import com.maritime.app.places.SavedPlace
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val cebu = IndexedPlace(PlaceKind.Port, "Cebu", "", "PH", 10.3, 123.9)
    private val anchorage = SavedPlace(1, "Señor Anchorage", 10.0, 123.0, "Asia/Manila", null, 0, Instant.EPOCH)
    private val home = anchorage.copy(id = 2, name = "Home")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun stateAfter(text: String, index: PlaceIndex): SearchUiState {
        lateinit var result: SearchUiState
        runTest(dispatcher) {
            val model = SearchViewModel(index, MutableStateFlow(listOf(anchorage, home)), worker = dispatcher)
            backgroundScope.launch { model.state.collect {} }
            model.search(text)
            runCurrent()
            result = model.state.value
        }
        return result
    }

    @Test
    fun namesSearchTheIndexAndSavedPlaces() {
        assertEquals(SearchUiState.Results(listOf(anchorage), listOf(cebu)), stateAfter("senor anch", { listOf(cebu) }))
        assertEquals(SearchUiState.Results(emptyList(), emptyList()), stateAfter("chorage", { emptyList() }))
    }

    @Test
    fun unreadableDataStillFindsSavedPlaces() {
        assertEquals(SearchUiState.Results(listOf(home), null), stateAfter("home", { null }))
    }

    @Test
    fun coordinatesNeverReachTheIndex() {
        val index = PlaceIndex { error("searched for $it") }
        assertEquals(SearchUiState.Coordinates(10.5, -20.0), stateAfter("10.5 N 20 W", index))
        assertEquals(SearchUiState.UnclearCoordinates, stateAfter("10.5 N", index))
        assertEquals(SearchUiState.Idle(), stateAfter("  ", index))
    }

    private class FakeRecents(var list: List<SearchPick> = emptyList(), val failing: Boolean = false) : RecentSearchStore {
        override val value = flow { emit(list) }
        override suspend fun set(value: List<SearchPick>) {
            if (failing) throw java.io.IOException("disk full")
            list = value
        }
    }

    @Test
    fun rememberedPicksShowOnTheEmptyScreen_andClear() {
        val fiji = SearchPick("Fiji", -17.8, 177.9, isCountry = true)
        val store = FakeRecents(listOf(SearchPick("Cebu", 10.3, 123.9)))
        runTest(dispatcher) {
            val model = SearchViewModel({ null }, MutableStateFlow(emptyList()), store, dispatcher)
            backgroundScope.launch { model.state.collect {} }
            model.remember(fiji)
            runCurrent()
            assertEquals(listOf(fiji, SearchPick("Cebu", 10.3, 123.9)), store.list)
            model.clearRecent()
            runCurrent()
            assertEquals(emptyList<SearchPick>(), store.list)
        }
    }

    @Test
    fun aFailedWriteDoesNotCrash() {
        runTest(dispatcher) {
            val model = SearchViewModel({ null }, MutableStateFlow(emptyList()), FakeRecents(failing = true), dispatcher)
            model.remember(SearchPick("Fiji", 1.0, 2.0))
            runCurrent()
        }
    }
}
