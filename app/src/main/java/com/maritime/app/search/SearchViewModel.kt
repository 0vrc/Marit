package com.maritime.app.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import com.maritime.app.places.SavedPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    /** [recent] are the last picks, newest first. */
    data class Idle(val recent: List<SearchPick> = emptyList()) : SearchUiState
    data object UnclearCoordinates : SearchUiState
    data class Coordinates(val latitude: Double, val longitude: Double) : SearchUiState

    /** [places] is null when the bundled place data cannot be read. Saved places still work then. */
    data class Results(val saved: List<SavedPlace>, val places: List<IndexedPlace>?) : SearchUiState
}

class SearchViewModel(
    private val index: PlaceIndex,
    savedPlaces: Flow<List<SavedPlace>>,
    private val recents: RecentSearchStore = NoRecentSearches,
    worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val query = MutableStateFlow("")

    // While one search runs, fast typing replaces the waiting query instead of queueing every letter.
    val state: StateFlow<SearchUiState> = combine(query, savedPlaces, recents.value.catch { emit(emptyList()) }, ::Triple)
        .conflate()
        .map { (text, saved, recent) -> search(text, saved, recent) }
        .flowOn(worker)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), SearchUiState.Idle())

    fun search(text: String) {
        query.value = text
    }

    /** Call when the user picks a result. A failed write must not stop the pick. */
    fun remember(pick: SearchPick) = save { addRecent(it, pick) }

    fun clearRecent() = save { emptyList() }

    private fun save(change: (List<SearchPick>) -> List<SearchPick>) {
        viewModelScope.launch {
            try {
                recents.set(change(recents.value.first()))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun search(text: String, saved: List<SavedPlace>, recent: List<SearchPick>): SearchUiState {
        if (text.isBlank()) return SearchUiState.Idle(recent)
        return when (val input = parseCoordinates(text)) {
            CoordinateInput.Unclear -> SearchUiState.UnclearCoordinates
            is CoordinateInput.Point -> SearchUiState.Coordinates(input.latitude, input.longitude)
            CoordinateInput.NotCoordinates -> {
                val words = foldForSearch(text).split(' ').filter { it.isNotEmpty() }
                SearchUiState.Results(saved.filter { words.isNotEmpty() && it.matches(words) }, index.find(text))
            }
        }
    }

    private fun SavedPlace.matches(words: List<String>): Boolean {
        val own = foldForSearch(name).split(' ')
        return words.all { word -> own.any { it.startsWith(word) } }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                SearchViewModel(app.placeIndex, app.places.places, DataStoreRecentSearches(app.settings))
            }
        }
    }
}
