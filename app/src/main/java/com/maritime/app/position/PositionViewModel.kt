package com.maritime.app.position

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import com.maritime.app.map.EngineZoneLookup
import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneLookup
import com.maritime.app.map.ZoneSnapshotSource
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PositionViewModel(
    private val source: LocationSource,
    private val store: OperationalTimeStore,
    private val lookup: ZoneLookup,
    private val snapshots: ZoneSnapshotSource,
    private val clock: Clock,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private data class Gate(val permitted: Boolean, val denied: Boolean, val enabled: Boolean)

    private data class Located(val fix: Fix, val zone: PointZone, val movement: Movement)

    private val gate = MutableStateFlow(Gate(source.hasPermission(), denied = false, enabled = source.isLocationEnabled()))
    private val active = MutableStateFlow(false)
    private val located = MutableStateFlow<Located?>(null)
    private val tracker = MovementTracker()
    private val searchingSince = MutableStateFlow<Instant>(clock.instant())

    val state: StateFlow<PositionUiState> = combine(gate, located, searchingSince, store.value) { gate, located, since, setting ->
        Inputs(gate, located, since, setting)
    }
        .map(::build)
        .flowOn(worker)
        .stateIn(viewModelScope, SharingStarted.Eagerly, PositionUiState(initialPosition(), ShipTime(OperationalTime.NotSet, null)))

    private class Inputs(val gate: Gate, val located: Located?, val since: Instant, val setting: OperationalTime)

    init {
        viewModelScope.launch {
            combine(gate, active) { gate, active -> gate.permitted && gate.enabled && active }
                .distinctUntilChanged()
                .collectLatest { run ->
                    if (!run) return@collectLatest
                    searchingSince.value = clock.instant()
                    tracker.reset()
                    source.updates()
                        .catch { error ->
                            if (error is CancellationException) throw error
                            Log.w(TAG, "location updates stopped: ${error.javaClass.simpleName}")
                            refresh()
                        }
                        .collectLatest { fix ->
                            val movement = tracker.update(fix, clock.instant())
                            val zone = withContext(worker) { lookup.at(fix.latitude, fix.longitude, clock.instant()) }
                            located.value = Located(fix, zone, movement)
                        }
                }
        }
    }

    /** True while the Position screen is on screen and the app is in the foreground. Updates run only then. */
    fun setActive(active: Boolean) {
        this.active.value = active
    }

    /** Re-reads the permission and the location switch, which the user may have changed in settings. */
    fun refresh() {
        gate.update { it.copy(permitted = source.hasPermission(), denied = it.denied && !source.hasPermission(), enabled = source.isLocationEnabled()) }
    }

    /** Call after the system permission prompt closes. */
    fun permissionAnswered() {
        val permitted = source.hasPermission()
        gate.update { it.copy(permitted = permitted, denied = !permitted, enabled = source.isLocationEnabled()) }
    }

    /** Stores [value] unless it is a zone the engine cannot read. Returns whether it was stored. */
    suspend fun setOperational(value: OperationalTime): Boolean {
        if (value is OperationalTime.Zone && withContext(worker) { snapshots.snapshot(value.id, clock.instant()) } == null) return false
        store.set(value)
        return true
    }

    private fun initialPosition(): PositionState = position(gate.value, null, searchingSince.value)

    private fun position(gate: Gate, located: Located?, since: Instant): PositionState = when {
        !gate.permitted -> if (gate.denied) PositionState.Denied else PositionState.NeedsPermission
        !gate.enabled -> PositionState.LocationOff
        located != null -> PositionState.Located(located.fix, located.zone, located.movement)
        else -> PositionState.Searching(since)
    }

    private fun build(inputs: Inputs): PositionUiState {
        val zone = (inputs.setting as? OperationalTime.Zone)?.let { snapshots.snapshot(it.id, clock.instant()) }
        return PositionUiState(position(inputs.gate, inputs.located, inputs.since), ShipTime(inputs.setting, zone))
    }

    companion object {
        private const val TAG = "MariTime"

        fun factory(clock: Clock): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                PositionViewModel(app.location, app.operationalTime, EngineZoneLookup, EngineZoneLookup, clock)
            }
        }
    }
}
