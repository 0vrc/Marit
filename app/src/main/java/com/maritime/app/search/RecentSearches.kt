package com.maritime.app.search

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private const val MAX_RECENT = 20

/** [pick] first, an earlier pick of the same place removed, and no more than 20 kept. */
internal fun addRecent(recent: List<SearchPick>, pick: SearchPick): List<SearchPick> =
    (listOf(pick) + recent.filterNot { it == pick }).take(MAX_RECENT)

// One line per pick: name|latitude|longitude|country. The name is percent-encoded, so any character is safe; "!" stands for no name.
internal fun encodeRecent(recent: List<SearchPick>): String = recent.joinToString("\n") {
    listOf(it.name?.let { name -> URLEncoder.encode(name, "UTF-8") } ?: "!", it.latitude, it.longitude, it.isCountry).joinToString("|")
}

/** A damaged line is skipped, so a damaged value gives an empty list at worst. */
internal fun decodeRecent(text: String?): List<SearchPick> = text.orEmpty().lines().mapNotNull { line ->
    runCatching {
        val (name, lat, lon, country) = line.split('|').also { require(it.size == 4) }
        SearchPick(
            name = if (name == "!") null else URLDecoder.decode(name, "UTF-8"),
            latitude = lat.toDouble().also { require(it in -90.0..90.0) },
            longitude = lon.toDouble().also { require(it in -180.0..180.0) },
            isCountry = country.toBooleanStrict(),
        )
    }.getOrNull()
}.take(MAX_RECENT)

interface RecentSearchStore {
    val value: Flow<List<SearchPick>>
    suspend fun set(value: List<SearchPick>)
}

object NoRecentSearches : RecentSearchStore {
    override val value: Flow<List<SearchPick>> = flowOf(emptyList())
    override suspend fun set(value: List<SearchPick>) = Unit
}

class DataStoreRecentSearches(private val store: DataStore<Preferences>) : RecentSearchStore {
    override val value: Flow<List<SearchPick>> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { decodeRecent(it[KEY]) }

    override suspend fun set(value: List<SearchPick>) {
        store.edit { if (value.isEmpty()) it.remove(KEY) else it[KEY] = encodeRecent(value) }
    }

    private companion object {
        val KEY = stringPreferencesKey("recent_searches")
    }
}
