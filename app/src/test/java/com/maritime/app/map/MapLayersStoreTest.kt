package com.maritime.app.map

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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

class MapLayersStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun open(job: Job) = DataStoreMapLayers(
        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { folder.root.resolve("settings.preferences_pb") },
    )

    @Test
    fun layersStartWithNightOnly_andAChoiceSurvivesRestart() = runBlocking {
        val first = Job()
        val store = open(first)
        assertEquals(MapLayers(night = true, zoneBorders = false), store.value.first())
        store.set(MapLayers(night = false, zoneBorders = true))
        first.cancelAndJoin()

        val second = Job()
        assertEquals(MapLayers(night = false, zoneBorders = true), open(second).value.first())
        second.cancelAndJoin()
    }
}
