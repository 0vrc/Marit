package com.maritime.app.shell

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maritime.engine.resolveZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EngineState {
    data object Starting : EngineState
    data object Ready : EngineState
    data class Failed(val reason: String) : EngineState
}

/** Loads the Rust engine once per app start. The first zone lookup also loads the boundary data. */
class AppViewModel(private val load: () -> Unit = { resolveZone(0.0, 0.0) }) : ViewModel() {
    private val _engine = MutableStateFlow<EngineState>(EngineState.Starting)
    val engine: StateFlow<EngineState> = _engine.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val start = SystemClock.elapsedRealtime()
            // UnsatisfiedLinkError is an Error, not an Exception, so catch Throwable.
            _engine.value = runCatching(load).fold(
                onSuccess = {
                    Log.i(TAG, "engine ready in ${SystemClock.elapsedRealtime() - start} ms")
                    EngineState.Ready
                },
                onFailure = {
                    Log.e(TAG, "engine failed to load", it)
                    EngineState.Failed(it.toString())
                },
            )
        }
    }

    private companion object {
        const val TAG = "MariTime"
    }
}
