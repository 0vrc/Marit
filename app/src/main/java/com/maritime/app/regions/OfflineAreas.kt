package com.maritime.app.regions

import kotlinx.coroutines.flow.StateFlow

enum class AreaStatus { Downloading, Paused, Complete, SizeLimit, StorageFull, ProviderError }

data class OfflineArea(
    val id: String,
    val name: String,
    val detail: RegionDetail,
    val bounds: RegionBounds,
    val tiles: Int,
    val totalTiles: Int,
    val bytes: Long,
    val status: AreaStatus,
)

/** Call from the main thread. */
interface OfflineAreas {
    /** Newest first. Null until [load] has read them. */
    val areas: StateFlow<List<OfflineArea>?>

    /** Reads the saved areas once. An unfinished one comes back paused, so a restart never uses the network by itself. */
    suspend fun load()

    /** Throws [java.io.IOException] when the area cannot be stored. */
    suspend fun start(name: String, bounds: RegionBounds, detail: RegionDetail)

    fun pause(id: String)

    fun resume(id: String)

    /** Throws [java.io.IOException] when the area is still there. Clears the cache too, because MapLibre frees space only that way. */
    suspend fun delete(id: String)

    /** Counts up each time tiles were cleared, so the map can let go of them. */
    val cacheClears: StateFlow<Int>

    /** What the map files take on the phone beyond the saved areas. */
    suspend fun cacheBytes(): Long

    /** Keeps the saved areas. Throws [java.io.IOException] when nothing was cleared. */
    suspend fun clearCache()
}
