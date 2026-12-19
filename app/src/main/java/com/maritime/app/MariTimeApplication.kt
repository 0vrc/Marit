package com.maritime.app

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.maritime.app.places.PlacesDatabase
import com.maritime.app.places.PlacesRepository

/** Holds the one object that must outlive every activity. The database opens on first use. */
class MariTimeApplication : Application() {
    val places: PlacesRepository by lazy {
        val database = Room.databaseBuilder(this, PlacesDatabase::class.java, "maritime.db")
            .setDriver(AndroidSQLiteDriver())
            .build()
        PlacesRepository(database)
    }
}
