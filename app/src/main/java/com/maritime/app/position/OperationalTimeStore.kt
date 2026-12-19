package com.maritime.app.position

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** The user's own ship's time. A setting, not position data, so it is kept. */
interface OperationalTimeStore {
    val value: Flow<OperationalTime>
    suspend fun set(value: OperationalTime)
}

class DataStoreOperationalTime(private val store: DataStore<Preferences>) : OperationalTimeStore {
    override val value: Flow<OperationalTime> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { decode(it[KIND], it[VALUE]) }

    override suspend fun set(value: OperationalTime) {
        store.edit { prefs ->
            when (value) {
                OperationalTime.NotSet -> {
                    prefs.remove(KIND)
                    prefs.remove(VALUE)
                }
                is OperationalTime.Zone -> {
                    prefs[KIND] = ZONE
                    prefs[VALUE] = value.id
                }
                is OperationalTime.FixedOffset -> {
                    prefs[KIND] = OFFSET
                    prefs[VALUE] = value.seconds.toString()
                }
            }
        }
    }

    private companion object {
        val KIND = stringPreferencesKey("operational_kind")
        val VALUE = stringPreferencesKey("operational_value")
        const val ZONE = "zone"
        const val OFFSET = "offset"

        fun decode(kind: String?, value: String?): OperationalTime = when {
            value.isNullOrBlank() -> OperationalTime.NotSet
            kind == ZONE -> OperationalTime.Zone(value)
            kind == OFFSET -> value.toIntOrNull()
                ?.takeIf { it in MIN_FIXED_OFFSET_SECONDS..MAX_FIXED_OFFSET_SECONDS }
                ?.let(OperationalTime::FixedOffset) ?: OperationalTime.NotSet
            else -> OperationalTime.NotSet
        }
    }
}
