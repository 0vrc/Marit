package com.maritime.app.onboarding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.maritime.app.MariTimeApplication
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

interface WelcomeStore {
    val seen: Flow<Boolean>

    /** Throws [IOException] when it cannot be written. */
    suspend fun markSeen()
}

class DataStoreWelcome(private val store: DataStore<Preferences>) : WelcomeStore {
    override val seen: Flow<Boolean> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[SEEN] ?: false }

    override suspend fun markSeen() {
        store.edit { it[SEEN] = true }
    }

    private companion object {
        val SEEN = booleanPreferencesKey("welcome_seen")
    }
}

class WelcomeViewModel(private val store: WelcomeStore) : ViewModel() {
    private val started = MutableStateFlow(false)

    /** Null until it has been read, which takes a moment at launch. */
    val showWelcome: StateFlow<Boolean?> = combine(started, store.seen) { started, seen -> !started && !seen }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun start() {
        started.value = true
        viewModelScope.launch {
            try {
                store.markSeen()
            } catch (_: IOException) {
                // Not worth a message: the screen only comes back at the next start.
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MariTimeApplication
                WelcomeViewModel(DataStoreWelcome(app.settings))
            }
        }
    }
}
