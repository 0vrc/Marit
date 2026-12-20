package com.maritime.app.regions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import com.maritime.app.map.DetailCover
import com.maritime.app.map.formatLatitude
import com.maritime.app.map.formatLongitude
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AreaEvent {
    data object Started : AreaEvent
    data class NotEnoughSpace(val neededBytes: Long) : AreaEvent
    data object Failed : AreaEvent
}

/** Blocking. The name of the largest town or port in an area, or null when there is none. */
fun interface AreaNamer {
    fun largestPlaceIn(bounds: RegionBounds): String?
}

class OfflineAreasViewModel(
    private val store: OfflineAreas,
    private val namer: AreaNamer,
    private val freeBytes: () -> Long,
    private val worker: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    val areas: StateFlow<List<OfflineArea>?> = store.areas

    /** Measured again whenever a screen starts showing it, an area changes state, or the cache is cleared. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val cacheBytes: StateFlow<Long?> = combine(
        store.areas.filterNotNull().map { areas -> areas.map { it.id to it.status } }.distinctUntilChanged(),
        store.cacheClears,
    ) { _, _ -> }
        .mapLatest { store.cacheBytes() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val cacheClears: StateFlow<Int> = store.cacheClears

    private val eventChannel = Channel<AreaEvent>(Channel.BUFFERED)
    val events: Flow<AreaEvent> = eventChannel.receiveAsFlow()

    private var starting: Job? = null

    /** Not done at launch: reading the areas needs MapLibre, and most launches never ask for them. */
    fun load() {
        run { store.load() }
    }

    /** [pickedName] is the place the user searched for, when it lies in the area. */
    fun download(bounds: RegionBounds, detail: RegionDetail, pickedName: String?) {
        // A second tap while the first is still being stored would save the area twice.
        if (starting?.isActive == true) return
        starting = run { startIfThereIsRoom(bounds, detail, pickedName) }
    }

    private suspend fun startIfThereIsRoom(bounds: RegionBounds, detail: RegionDetail, pickedName: String?) {
        val estimate = estimateRegion(bounds, DetailCover.DETAIL_MIN_ZOOM..detail.maxZoom)
        val needed = minOf(estimate.highBytes, MapProvider.MAX_BYTES) + MapLibreAreas.SPARE_BYTES
        val (free, name) = withContext(worker) { freeBytes() to (pickedName ?: namer.largestPlaceIn(bounds)) }
        if (free < needed) {
            eventChannel.trySend(AreaEvent.NotEnoughSpace(needed - free))
        } else {
            store.start(name ?: centreOf(bounds), bounds, detail)
            eventChannel.trySend(AreaEvent.Started)
        }
    }

    fun pause(id: String) = store.pause(id)

    fun resume(id: String) = store.resume(id)

    fun delete(id: String) {
        run { store.delete(id) }
    }

    fun clearCache() {
        run { store.clearCache() }
    }

    private fun run(action: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            action()
        } catch (_: IOException) {
            eventChannel.trySend(AreaEvent.Failed)
        }
    }

    private fun centreOf(bounds: RegionBounds) =
        "${formatLatitude((bounds.south + bounds.north) / 2)}, ${formatLongitude(bounds.centreLongitude)}"

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                OfflineAreasViewModel(app.offlineAreas, app.placeIndex, { freeSpace(app) })
            }
        }
    }
}
