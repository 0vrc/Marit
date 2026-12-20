package com.maritime.app.settings

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.maritime.app.R
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeChoice(@StringRes val label: Int) {
    Dark(R.string.theme_dark),
    Light(R.string.theme_light),
    System(R.string.setting_same_as_phone),
}

enum class TimeFormat(@StringRes val label: Int) {
    System(R.string.setting_same_as_phone),
    Hours12(R.string.time_12),
    Hours24(R.string.time_24),
}

enum class CoordinateFormat(@StringRes val label: Int) {
    Minutes(R.string.coordinates_minutes),
    Seconds(R.string.coordinates_seconds),
    Decimal(R.string.coordinates_decimal),
}

enum class SpeedUnit(@StringRes val label: Int, @StringRes val short: Int, val perMetrePerSecond: Float) {
    Knots(R.string.speed_unit_knots, R.string.speed_short_knots, 1.943844f),
    KilometresPerHour(R.string.speed_unit_kmh, R.string.speed_short_kmh, 3.6f),
    MilesPerHour(R.string.speed_unit_mph, R.string.speed_short_mph, 2.236936f),
}

data class AppSettings(
    val theme: ThemeChoice = ThemeChoice.Dark,
    val timeFormat: TimeFormat = TimeFormat.System,
    val coordinates: CoordinateFormat = CoordinateFormat.Minutes,
    /** False stops every map request, downloads included. */
    val onlineMap: Boolean = true,
    val speedUnit: SpeedUnit = SpeedUnit.Knots,
)

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

@Composable
fun use24Hour(): Boolean = when (LocalAppSettings.current.timeFormat) {
    TimeFormat.System -> DateFormat.is24HourFormat(LocalContext.current)
    TimeFormat.Hours12 -> false
    TimeFormat.Hours24 -> true
}

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.Dark -> true
    ThemeChoice.Light -> false
    ThemeChoice.System -> isSystemInDarkTheme()
}

interface AppSettingsStore {
    val value: Flow<AppSettings>

    /** Throws [IOException] when the settings cannot be written. */
    suspend fun update(change: (AppSettings) -> AppSettings)
}

class DataStoreAppSettings(private val store: DataStore<Preferences>) : AppSettingsStore {
    override val value: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)

    override suspend fun update(change: (AppSettings) -> AppSettings) {
        store.edit {
            val new = change(read(it))
            it[THEME] = new.theme.name
            it[TIME_FORMAT] = new.timeFormat.name
            it[COORDINATES] = new.coordinates.name
            it[SPEED_UNIT] = new.speedUnit.name
            it[ONLINE_MAP] = new.onlineMap
        }
    }

    private fun read(prefs: Preferences): AppSettings {
        val default = AppSettings()
        return AppSettings(
            theme = prefs[THEME].toChoice(default.theme),
            timeFormat = prefs[TIME_FORMAT].toChoice(default.timeFormat),
            coordinates = prefs[COORDINATES].toChoice(default.coordinates),
            speedUnit = prefs[SPEED_UNIT].toChoice(default.speedUnit),
            onlineMap = prefs[ONLINE_MAP] ?: default.onlineMap,
        )
    }

    /** A backup from a newer version can hold a name this one does not know. */
    private inline fun <reified T : Enum<T>> String?.toChoice(default: T): T = enumValues<T>().firstOrNull { it.name == this } ?: default

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val COORDINATES = stringPreferencesKey("coordinates")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val ONLINE_MAP = booleanPreferencesKey("online_map")
    }
}
