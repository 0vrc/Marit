package com.maritime.app.position

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

class FakeLocationSource : LocationSource {
    var permitted = false
    var enabled = true
    var current: Fix? = null

    /** Collectors of [updates] right now. */
    var subscribers = 0
        private set

    val emitted = MutableSharedFlow<Fix>()
    override val lastFix: StateFlow<Fix?> = MutableStateFlow(null)

    override fun hasPermission() = permitted
    override fun isLocationEnabled() = enabled
    override fun updates(): Flow<Fix> = emitted.onStart { subscribers++ }.onCompletion { subscribers-- }
    override suspend fun currentFix() = current
}

class FakeOperationalTimeStore(initial: OperationalTime = OperationalTime.NotSet) : OperationalTimeStore {
    private val state = MutableStateFlow(initial)
    override val value: Flow<OperationalTime> = state
    override suspend fun set(value: OperationalTime) {
        state.value = value
    }
}
