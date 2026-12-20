package com.maritime.app

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.maritime.app.map.DataStoreMapLayers
import com.maritime.app.map.MapLayersStore
import com.maritime.app.places.PlacesDatabase
import com.maritime.app.places.PlacesRepository
import com.maritime.app.position.DataStoreOperationalTime
import com.maritime.app.position.LocationSource
import com.maritime.app.position.OperationalTimeStore
import com.maritime.app.position.PlatformLocationSource
import com.maritime.app.regions.MapLibreAreas
import com.maritime.app.regions.OfflineAreas
import com.maritime.app.search.SqlitePlaceIndex
import com.maritime.app.settings.AppSettingsStore
import com.maritime.app.settings.DataStoreAppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds the one object that must outlive every activity. The database opens on first use. */
class MariTimeApplication : Application() {
    val places: PlacesRepository by lazy {
        val database = Room.databaseBuilder(this, PlacesDatabase::class.java, "maritime.db")
            .setDriver(AndroidSQLiteDriver())
            .build()
        PlacesRepository(database)
    }

    /** One instance, because a download goes on after the activity that started it is gone. */
    val offlineAreas: OfflineAreas by lazy { MapLibreAreas(this) }

    val placeIndex: SqlitePlaceIndex by lazy { SqlitePlaceIndex(this) }

    /** One instance, so the map and the Position screen share the last fix. */
    val location: LocationSource by lazy { PlatformLocationSource(this) }

    // DataStore allows one instance per file, so every setting shares this one.
    internal val settings by lazy {
        PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
            filesDir.resolve("settings.preferences_pb")
        }
    }

    val operationalTime: OperationalTimeStore by lazy { DataStoreOperationalTime(settings) }

    val appSettings: AppSettingsStore by lazy { DataStoreAppSettings(settings) }

    val mapLayers: MapLayersStore by lazy { DataStoreMapLayers(settings) }
}
