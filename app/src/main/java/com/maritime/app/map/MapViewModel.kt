package com.maritime.app.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle
import com.maritime.app.MariTimeApplication
import com.maritime.app.position.Fix
import com.maritime.app.position.LocationSource
import java.io.IOException
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MapViewModel(
    private val savedState: SavedStateHandle,
    private val lookup: ZoneLookup,
    private val sunLookup: SunLookup,
    private val clock: Clock,
    private val location: LocationSource,
    private val layersStore: MapLayersStore,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Where the map starts. It is the last camera the map settled on, also after process death. */
    val camera: MapCamera
        get() = savedState.get<DoubleArray>(CAMERA_KEY)?.let { MapCamera(it[0], it[1], it[2], it[3]) } ?: INITIAL_CAMERA

    private val _point = MutableStateFlow(PointState(camera.latitude, camera.longitude, PointZone.Looking))
    val point: StateFlow<PointState> = _point.asStateFlow()

    // `generation` makes a repeat request for the same position a new value, so a refresh is not dropped as equal.
    private data class Request(val latitude: Double, val longitude: Double, val generation: Int)

    private val commands = Channel<CameraCommand>(Channel.BUFFERED)
    val cameraCommands: Flow<CameraCommand> = commands.receiveAsFlow()

    fun send(command: CameraCommand) {
        commands.trySend(command)
    }

    /** Starts choosing an area around the crosshair, zoomed in far enough for a harbour and its approaches. */
    fun frameArea() = send(CameraCommand.FrameArea(_point.value.latitude, _point.value.longitude, maxOf(camera.zoom, AREA_MIN_ZOOM)))

    /** The newest fix from the locate button or the Position screen. */
    val gps: StateFlow<Fix?> = location.lastFix

    private val _layers = MutableStateFlow(MapLayers())
    val layers: StateFlow<MapLayers> = _layers.asStateFlow()

    fun setLayers(layers: MapLayers) {
        _layers.value = layers
        viewModelScope.launch {
            try {
                layersStore.set(layers)
            } catch (_: IOException) {
                // Not worth a message: the choice still applies until the app closes.
            }
        }
    }

    private val unavailableEvents = Channel<Unit>(Channel.BUFFERED)
    val locationUnavailable: Flow<Unit> = unavailableEvents.receiveAsFlow()

    fun locationFailed() {
        unavailableEvents.trySend(Unit)
    }

    /** Call once the permission is granted. Moves the camera to the phone's position without zooming out. */
    fun locate() {
        viewModelScope.launch {
            val fix = withContext(worker) { location.currentFix() }
            if (fix == null) locationFailed() else send(CameraCommand.MoveTo(fix.latitude, fix.longitude, maxOf(camera.zoom, LOCATE_MIN_ZOOM)))
        }
    }

    private val requests = MutableStateFlow(Request(camera.latitude, camera.longitude, 0))
    private var refresh: Job? = null

    init {
        viewModelScope.launch {
            val saved = layersStore.value.first()
            // Keeps a choice made before the saved one was read.
            _layers.compareAndSet(MapLayers(), saved)
        }
        viewModelScope.launch {
            // Collecting a StateFlow keeps only the newest request, so the pause after each lookup caps the rate
            // and the last position is still looked up when the camera stops.
            requests.collect { request ->
                val (zone, sun) = withContext(worker) {
                    val now = clock.instant()
                    val zone = lookup.at(request.latitude, request.longitude, now)
                    zone to zone.single?.let { sunLookup.at(request.latitude, request.longitude, it.zone, now) }
                }
                _point.update { it.copy(zone = zone, sun = sun) }
                scheduleRefresh(zone, sun)
                delay(LOOKUP_PAUSE_MS)
            }
        }
    }

    fun crosshairMoved(latitude: Double, longitude: Double) {
        _point.update { it.copy(latitude = latitude, longitude = longitude) }
        requests.update { it.copy(latitude = latitude, longitude = longitude) }
    }

    fun cameraSettled(camera: MapCamera) {
        savedState[CAMERA_KEY] = doubleArrayOf(camera.latitude, camera.longitude, camera.zoom, camera.bearing)
        crosshairMoved(camera.latitude, camera.longitude)
    }

    private fun scheduleRefresh(zone: PointZone, sun: SunToday?) {
        refresh?.cancel()
        val times = when (zone) {
            is PointZone.Land -> listOf(zone.time)
            is PointZone.Overlapping -> zone.candidates
            else -> emptyList()
        }
        val next = (times.map { it.validUntil } + sun?.end).filterNotNull().minOrNull() ?: return
        refresh = viewModelScope.launch {
            delay(maxOf(Duration.between(clock.instant(), next).toMillis(), MIN_REFRESH_MS))
            requests.update { it.copy(generation = it.generation + 1) }
        }
    }

    companion object {
        val INITIAL_CAMERA = MapCamera(latitude = 20.0, longitude = 0.0, zoom = 1.0, bearing = 0.0)
        private const val CAMERA_KEY = "camera"
        private const val LOOKUP_PAUSE_MS = 100L
        private const val MIN_REFRESH_MS = 1_000L
        private const val LOCATE_MIN_ZOOM = 10.0
        private const val AREA_MIN_ZOOM = 9.0

        fun factory(clock: Clock): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                MapViewModel(createSavedStateHandle(), EngineZoneLookup, EngineSunLookup, clock, app.location, app.mapLayers)
            }
        }
    }
}
