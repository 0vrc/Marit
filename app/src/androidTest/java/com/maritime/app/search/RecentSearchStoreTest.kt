package com.maritime.app.search

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchStoreTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File.createTempFile("recent", ".preferences_pb").also { it.delete() }
    private val data = PreferenceDataStoreFactory.create(scope = scope) { file }
    private val store = DataStoreRecentSearches(data)

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    @Test
    fun repeatedWritesKeepTheNewestAndClearEmptiesIt() = runBlocking {
        val a = SearchPick("A|b", 1.0, 2.0)
        val b = SearchPick(null, 3.0, 4.0)
        store.set(addRecent(store.value.first(), a))
        store.set(addRecent(store.value.first(), b))
        store.set(addRecent(store.value.first(), a))
        assertEquals(listOf(a, b), store.value.first())
        store.set(emptyList())
        assertEquals(emptyList<SearchPick>(), store.value.first())
    }

    @Test
    fun aDamagedValueReadsAsEmpty() = runBlocking {
        data.edit { it[stringPreferencesKey("recent_searches")] = "\u0000not|a|list" }
        assertEquals(emptyList<SearchPick>(), store.value.first())
    }
}
