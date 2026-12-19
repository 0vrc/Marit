package com.maritime.app.places

import androidx.room3.withWriteTransaction
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What the UI layer needs from storage. It exists so view-model tests can use an in-memory fake. */
interface PlacesStore {
    val places: Flow<List<SavedPlace>>
    val groups: Flow<List<PlaceGroup>>

    /** [groupName] null or blank leaves the place ungrouped. A name that does not exist yet creates the group. */
    suspend fun add(name: String, latitude: Double, longitude: Double, zoneId: String, groupName: String?): Long
    suspend fun update(id: Long, name: String, groupName: String?)
    suspend fun delete(id: Long)

    /** Puts a deleted place back with its old id. Its group may be gone, so [groupName] recreates it. */
    suspend fun restore(place: SavedPlace, groupName: String?)

    /** Swaps with the nearest place in the same group. */
    suspend fun move(id: Long, up: Boolean)

    /** The group goes; its places stay, ungrouped. */
    suspend fun deleteGroup(id: Long)
}

class PlacesRepository(private val database: PlacesDatabase, private val clock: Clock = Clock.systemUTC()) : PlacesStore {
    private val dao = database.dao()

    override val places: Flow<List<SavedPlace>> = dao.observePlaces().map { list -> list.map { it.toPlace() } }
    override val groups: Flow<List<PlaceGroup>> = dao.observeGroups().map { list -> list.map { PlaceGroup(it.id, it.name, it.sortOrder) } }

    override suspend fun add(name: String, latitude: Double, longitude: Double, zoneId: String, groupName: String?): Long {
        val clean = requireName(name)
        requireCoordinates(latitude, longitude)
        val group = groupName?.let(::requireGroupName)
        return database.withWriteTransaction {
            val groupId = group?.let { groupIdFor(it) }
            dao.insertPlace(
                SavedPlaceEntity(
                    name = clean,
                    latitude = latitude,
                    longitude = longitude,
                    zoneId = zoneId,
                    groupId = groupId,
                    sortOrder = dao.nextPlaceOrder(),
                    createdAt = clock.millis(),
                ),
            )
        }
    }

    override suspend fun update(id: Long, name: String, groupName: String?) {
        val clean = requireName(name)
        val group = groupName?.let(::requireGroupName)
        database.withWriteTransaction {
            dao.updatePlace(id, clean, group?.let { groupIdFor(it) })
            dao.deleteEmptyGroups()
        }
    }

    override suspend fun delete(id: Long) {
        database.withWriteTransaction {
            dao.deletePlace(id)
            dao.deleteEmptyGroups()
        }
    }

    override suspend fun restore(place: SavedPlace, groupName: String?) {
        database.withWriteTransaction {
            val groupId = when {
                place.groupId == null -> null
                dao.groupExists(place.groupId) > 0 -> place.groupId
                groupName != null -> groupIdFor(groupName)
                else -> null
            }
            dao.insertPlace(place.toEntity().copy(groupId = groupId))
        }
    }

    /** Swaps with the nearest place in the same group, then renumbers every place so tied orders cannot stick. */
    override suspend fun move(id: Long, up: Boolean) {
        database.withWriteTransaction {
            val all = dao.allPlaces().toMutableList()
            val from = all.indexOfFirst { it.id == id }
            if (from < 0) return@withWriteTransaction
            val groupId = all[from].groupId
            val candidates = if (up) from - 1 downTo 0 else from + 1 until all.size
            val to = candidates.firstOrNull { all[it].groupId == groupId } ?: return@withWriteTransaction
            all[from] = all[to].also { all[to] = all[from] }
            all.forEachIndexed { index, place -> if (place.sortOrder != index) dao.setPlaceOrder(place.id, index) }
        }
    }

    override suspend fun deleteGroup(id: Long) {
        database.withWriteTransaction { dao.deleteGroup(id) }
    }

    private fun requireGroupName(name: String): String? = if (name.isBlank()) null else requireName(name)

    private suspend fun groupIdFor(name: String): Long =
        dao.groupByName(name)?.id ?: dao.insertGroup(PlaceGroupEntity(name = name, sortOrder = dao.nextGroupOrder()))
}

private fun SavedPlaceEntity.toPlace() =
    SavedPlace(id, name, latitude, longitude, zoneId, groupId, sortOrder, Instant.ofEpochMilli(createdAt))

private fun SavedPlace.toEntity() =
    SavedPlaceEntity(id, name, latitude, longitude, zoneId, groupId, sortOrder, createdAt.toEpochMilli())
