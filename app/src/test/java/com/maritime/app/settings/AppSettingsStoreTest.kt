package com.maritime.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppSettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun file(job: Job) =
        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { folder.root.resolve("settings.preferences_pb") }

    @Test
    fun startsDarkAndOnline_andChoicesSurviveARestart() = runBlocking {
        val first = Job()
        val store = DataStoreAppSettings(file(first))
        assertEquals(AppSettings(ThemeChoice.Dark, TimeFormat.System, CoordinateFormat.Minutes, onlineMap = true), store.value.first())
        // One write only: DataStore cannot replace its file on Windows.
        store.update { it.copy(ThemeChoice.Light, TimeFormat.Hours12, CoordinateFormat.Decimal, onlineMap = false, speedUnit = SpeedUnit.MilesPerHour) }
        first.cancelAndJoin()

        val second = Job()
        val expected = AppSettings(ThemeChoice.Light, TimeFormat.Hours12, CoordinateFormat.Decimal, onlineMap = false, speedUnit = SpeedUnit.MilesPerHour)
        assertEquals(expected, DataStoreAppSettings(file(second)).value.first())
        second.cancelAndJoin()
    }

    @Test
    fun speedUnitConvertsFromMetresPerSecond() {
        assertEquals(19.44f, 10f * SpeedUnit.Knots.perMetrePerSecond, 0.01f)
        assertEquals(SpeedUnit.Knots, AppSettings().speedUnit)
        assertEquals(36f, 10f * SpeedUnit.KilometresPerHour.perMetrePerSecond, 0.001f)
        assertEquals(22.37f, 10f * SpeedUnit.MilesPerHour.perMetrePerSecond, 0.01f)
    }

    @Test
    fun choiceFromANewerVersion_fallsBackToTheDefault() = runBlocking {
        val job = Job()
        val file = file(job)
        file.edit { it[stringPreferencesKey("theme")] = "Sepia" }
        assertEquals(ThemeChoice.Dark, DataStoreAppSettings(file).value.first().theme)
        job.cancelAndJoin()
    }
}
