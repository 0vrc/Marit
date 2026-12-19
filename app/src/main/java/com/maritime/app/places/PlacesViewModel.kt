package com.maritime.app.places

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import com.maritime.app.map.EngineZoneLookup
import com.maritime.app.map.between
import com.maritime.app.map.ZoneSnapshotSource
import com.maritime.app.map.ZoneTime
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [zone] is null when the engine could not read the zone's rules. The row then shows UTC with a warning. */
data class PlaceRow(val place: SavedPlace, val zone: ZoneTime?, val canMoveUp: Boolean, val canMoveDown: Boolean)

/** [name] is null for the places that have no group. */
data class PlaceSection(val groupId: Long?, val name: String?, val rows: List<PlaceRow>)

sealed interface PlacesUiState {
    data object Loading : PlacesUiState
    data object Empty : PlacesUiState
    data class Content(val sections: List<PlaceSection>) : PlacesUiState
}

sealed interface PlacesEvent {
    data class Saved(val name: String) : PlacesEvent
    data class Deleted(val place: SavedPlace, val groupName: String?) : PlacesEvent
    data object Failed : PlacesEvent
}

class PlacesViewModel(
    private val repository: PlacesStore,
    private val snapshots: ZoneSnapshotSource,
    private val clock: Clock,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _state = MutableStateFlow<PlacesUiState>(PlacesUiState.Loading)
    val state: StateFlow<PlacesUiState> = _state.asStateFlow()

    /** The places on one 24-hour scale. Null until it is worked out. Nothing runs while no screen shows it. */
    val compare: StateFlow<CompareUiState?> = combine(state, compareStarts()) { places, start -> compareRows(places, start) }
        .flowOn(worker)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private fun deviceOffset(at: Instant) = clock.zone.rules.getOffset(at).totalSeconds

    private fun compareStarts(): Flow<Instant> = flow {
        while (true) {
            val now = clock.instant()
            val start = compareStart(now, deviceOffset(now))
            emit(start)
            delay(maxOf(Duration.between(now, start.plus(Duration.ofHours(1))).toMillis(), MIN_REFRESH_MS))
        }
    }

    private fun compareRows(places: PlacesUiState, start: Instant): CompareUiState {
        val empty = CompareUiState(start, emptyList())
        val utc = ZoneTime("UTC", 0, "UTC", false, null)
        val saved = (places as? PlacesUiState.Content)?.sections.orEmpty().flatMap { it.rows }.map { (place) ->
            val zones = snapshots.between(place.zoneId, start, empty.end)
            CompareRow(CompareLabel.Place(place.id, place.name), zones.ifEmpty { listOf(utc) }, hasData = zones.isNotEmpty())
        }
        val device = CompareRow(CompareLabel.Device, deviceZoneSnapshots.between(clock.zone.id, start, empty.end))
        return empty.copy(rows = listOf(device, CompareRow(CompareLabel.Utc, listOf(utc))) + saved)
    }

    private val _places = MutableStateFlow<List<SavedPlace>>(emptyList())
    val places: StateFlow<List<SavedPlace>> = _places.asStateFlow()

    private val _groups = MutableStateFlow<List<PlaceGroup>>(emptyList())
    val groups: StateFlow<List<PlaceGroup>> = _groups.asStateFlow()

    private val channel = Channel<PlacesEvent>(Channel.BUFFERED)
    val events: Flow<PlacesEvent> = channel.receiveAsFlow()

    // Snapshots stay valid until the zone's next offset change. Only the collector below touches this.
    private val cache = HashMap<String, ZoneTime>()
    private val refresh = MutableStateFlow(0)
    private var nextRefresh: Job? = null

    init {
        viewModelScope.launch {
            combine(repository.places, repository.groups, refresh) { places, groups, _ -> Triple(places, groups, build(places, groups)) }
                .flowOn(worker)
                .collect { (places, groups, state) ->
                    _places.value = places
                    _groups.value = groups
                    _state.value = state
                    scheduleRefresh(state)
                }
        }
    }

    fun add(draft: PlaceDraft, name: String, groupName: String?) = write {
        repository.add(name, draft.latitude, draft.longitude, draft.zoneId, groupName)
        PlacesEvent.Saved(name.trim())
    }

    fun update(id: Long, name: String, groupName: String?) = write {
        repository.update(id, name, groupName)
        null
    }

    fun move(id: Long, up: Boolean) = write {
        repository.move(id, up)
        null
    }

    fun delete(id: Long) = write {
        val section = (state.value as? PlacesUiState.Content)?.sections?.firstOrNull { s -> s.rows.any { it.place.id == id } }
        val place = section?.rows?.first { it.place.id == id }?.place ?: return@write null
        repository.delete(id)
        PlacesEvent.Deleted(place, section.name)
    }

    fun undoDelete(event: PlacesEvent.Deleted) = write {
        repository.restore(event.place, event.groupName)
        null
    }

    private fun write(block: suspend () -> PlacesEvent?) = viewModelScope.launch {
        val event = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "saving places failed: ${e.javaClass.simpleName}")
            PlacesEvent.Failed
        }
        if (event != null) channel.send(event)
    }

    private fun build(places: List<SavedPlace>, groups: List<PlaceGroup>): PlacesUiState {
        if (places.isEmpty()) return PlacesUiState.Empty
        val now = clock.instant()
        val byGroup = places.groupBy { it.groupId }
        fun rows(list: List<SavedPlace>) =
            list.mapIndexed { i, place -> PlaceRow(place, zoneAt(place.zoneId, now), i > 0, i < list.lastIndex) }
        val sections = buildList {
            byGroup[null]?.let { add(PlaceSection(null, null, rows(it))) }
            // A group can be missing for a moment: the two queries rerun separately after a write.
            groups.forEach { g -> byGroup[g.id]?.let { add(PlaceSection(g.id, g.name, rows(it))) } }
        }
        return if (sections.isEmpty()) PlacesUiState.Loading else PlacesUiState.Content(sections)
    }

    private fun zoneAt(zoneId: String, now: Instant): ZoneTime? {
        cache[zoneId]?.let { if (it.validUntil == null || now < it.validUntil) return it }
        return snapshots.snapshot(zoneId, now)?.also { cache[zoneId] = it }
    }

    private fun scheduleRefresh(state: PlacesUiState) {
        nextRefresh?.cancel()
        val next = (state as? PlacesUiState.Content)?.sections.orEmpty()
            .flatMap { it.rows }.mapNotNull { it.zone?.validUntil }.minOrNull() ?: return
        nextRefresh = viewModelScope.launch {
            delay(maxOf(Duration.between(clock.instant(), next).toMillis(), MIN_REFRESH_MS))
            refresh.update { it + 1 }
        }
    }

    companion object {
        private const val TAG = "MariTime"
        private const val MIN_REFRESH_MS = 1_000L

        fun factory(clock: Clock): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                PlacesViewModel(app.places, EngineZoneLookup, clock)
            }
        }
    }
}

enum class DayRelation { Same, Tomorrow, Yesterday }

/** Compares calendar dates, not 24 hour spans, so 23:00 against 01:00 the next day is "Tomorrow". */
fun dayRelation(now: Instant, zoneOffsetSeconds: Int, deviceOffsetSeconds: Int): DayRelation {
    val place = now.atOffset(ZoneOffset.ofTotalSeconds(zoneOffsetSeconds)).toLocalDate()
    val device = now.atOffset(ZoneOffset.ofTotalSeconds(deviceOffsetSeconds)).toLocalDate()
    return when {
        place.isAfter(device) -> DayRelation.Tomorrow
        place.isBefore(device) -> DayRelation.Yesterday
        else -> DayRelation.Same
    }
}
