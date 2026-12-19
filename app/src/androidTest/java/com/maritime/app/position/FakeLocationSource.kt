package com.maritime.app.position

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/** A phone without location permission. */
class FakeLocationSource : LocationSource {
    override val lastFix: StateFlow<Fix?> = MutableStateFlow(null)
    override fun hasPermission() = false
    override fun isLocationEnabled() = true
    override fun updates(): Flow<Fix> = emptyFlow()
    override suspend fun currentFix(): Fix? = null
}

class FakeOperationalTimeStore : OperationalTimeStore {
    private val state = MutableStateFlow<OperationalTime>(OperationalTime.NotSet)
    override val value: Flow<OperationalTime> = state
    override suspend fun set(value: OperationalTime) {
        state.value = value
    }
}
