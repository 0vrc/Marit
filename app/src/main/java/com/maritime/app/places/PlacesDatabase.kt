package com.maritime.app.places

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "place_group", indices = [Index(value = ["name"], unique = true)])
data class PlaceGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(
    tableName = "saved_place",
    foreignKeys = [
        ForeignKey(
            entity = PlaceGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("group_id")],
)
data class SavedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "zone_id") val zoneId: String,
    @ColumnInfo(name = "group_id") val groupId: Long?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Dao
interface PlacesDao {
    @Query("SELECT * FROM saved_place ORDER BY sort_order, id")
    fun observePlaces(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM place_group ORDER BY sort_order, id")
    fun observeGroups(): Flow<List<PlaceGroupEntity>>

    @Query("SELECT * FROM saved_place ORDER BY sort_order, id")
    suspend fun allPlaces(): List<SavedPlaceEntity>

    @Query("SELECT * FROM saved_place WHERE id = :id")
    suspend fun place(id: Long): SavedPlaceEntity?

    @Query("SELECT * FROM place_group WHERE name = :name")
    suspend fun groupByName(name: String): PlaceGroupEntity?

    @Query("SELECT COUNT(*) FROM place_group WHERE id = :id")
    suspend fun groupExists(id: Long): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM saved_place")
    suspend fun nextPlaceOrder(): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM place_group")
    suspend fun nextGroupOrder(): Int

    @Insert
    suspend fun insertGroup(group: PlaceGroupEntity): Long

    @Insert
    suspend fun insertPlace(place: SavedPlaceEntity): Long

    @Query("UPDATE saved_place SET name = :name, group_id = :groupId WHERE id = :id")
    suspend fun updatePlace(id: Long, name: String, groupId: Long?)

    @Query("UPDATE saved_place SET sort_order = :sortOrder WHERE id = :id")
    suspend fun setPlaceOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM saved_place WHERE id = :id")
    suspend fun deletePlace(id: Long)

    @Query("DELETE FROM place_group WHERE id = :id")
    suspend fun deleteGroup(id: Long)

    @Query("DELETE FROM place_group WHERE id NOT IN (SELECT group_id FROM saved_place WHERE group_id IS NOT NULL)")
    suspend fun deleteEmptyGroups()
}

@Database(entities = [PlaceGroupEntity::class, SavedPlaceEntity::class], version = 1)
abstract class PlacesDatabase : RoomDatabase() {
    abstract fun dao(): PlacesDao
}
