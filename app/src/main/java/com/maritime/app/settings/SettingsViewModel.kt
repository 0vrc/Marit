package com.maritime.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import com.maritime.app.map.MapHttp
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [allowMapRequests] runs before the screens see a changed setting. */
class SettingsViewModel(private val store: AppSettingsStore, allowMapRequests: (Boolean) -> Unit) : ViewModel() {
    /** Null until it has been read, which takes a moment at launch. */
    val settings: StateFlow<AppSettings?> = store.value
        .onEach { allowMapRequests(it.onlineMap) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val failedChannel = Channel<Unit>(Channel.BUFFERED)
    val saveFailed: Flow<Unit> = failedChannel.receiveAsFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            try {
                store.update(change)
            } catch (_: IOException) {
                failedChannel.trySend(Unit)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                SettingsViewModel(app.appSettings, MapHttp::allowRequests)
            }
        }
    }
}
