package com.maritime.app.places

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacesRepositoryTest {
    private lateinit var database: PlacesDatabase
    private lateinit var repository: PlacesRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, PlacesDatabase::class.java).setDriver(AndroidSQLiteDriver()).build()
        repository = PlacesRepository(database)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun add(name: String, group: String? = null) = repository.add(name, 10.0, 120.0, "Asia/Manila", group)

    private suspend fun names() = repository.places.first().map { it.name }

    private fun assertRejected(block: suspend () -> Unit) = runBlocking {
        try {
            block()
            fail("expected InvalidPlaceException")
        } catch (_: InvalidPlaceException) {
        }
    }

    @Test
    fun newPlaces_areListedInTheOrderTheyWereAdded() = runBlocking {
        add("A")
        add("B")
        add("C")

        assertEquals(listOf("A", "B", "C"), names())
    }

    @Test
    fun moveUpAndDown_swapNeighbours_andStopAtTheEnds() = runBlocking {
        val a = add("A")
        val b = add("B")
        val c = add("C")

        repository.move(c, up = true)
        assertEquals(listOf("A", "C", "B"), names())

        repository.move(a, up = false)
        assertEquals(listOf("C", "A", "B"), names())

        repository.move(c, up = true)
        repository.move(b, up = false)
        assertEquals(listOf("C", "A", "B"), names())
    }

    @Test
    fun move_staysInsideTheGroupOfThePlace() = runBlocking {
        val a = add("A", "Pacific")
        add("Loose")
        val b = add("B", "Pacific")

        repository.move(b, up = true)

        assertEquals(listOf("B", "Loose", "A"), names())
        repository.move(a, up = false)
        assertEquals(listOf("B", "Loose", "A"), names())
    }

    @Test
    fun addingWithANewGroupName_createsTheGroup_andAnExistingNameIsReused() = runBlocking {
        add("A", "Pacific")
        add("B", "Pacific")

        val groups = repository.groups.first()
        val places = repository.places.first()

        assertEquals(listOf("Pacific"), groups.map { it.name })
        assertEquals(listOf(groups[0].id, groups[0].id), places.map { it.groupId })
    }

    @Test
    fun deletingAGroup_keepsItsPlacesWithoutAGroup() = runBlocking {
        add("A", "Pacific")
        add("B", "Pacific")
        val groupId = repository.groups.first().single().id

        repository.deleteGroup(groupId)

        assertEquals(emptyList<PlaceGroup>(), repository.groups.first())
        assertEquals(listOf("A", "B"), names())
        assertEquals(listOf<Long?>(null, null), repository.places.first().map { it.groupId })
    }

    @Test
    fun aGroupLeftEmptyByDeleteOrUpdate_isRemoved() = runBlocking {
        val a = add("A", "One")
        val b = add("B", "Two")

        repository.delete(a)
        assertEquals(listOf("Two"), repository.groups.first().map { it.name })

        repository.update(b, "B", null)
        assertEquals(emptyList<PlaceGroup>(), repository.groups.first())
    }

    @Test
    fun restore_putsADeletedPlaceBackWithItsGroupAndPosition() = runBlocking {
        add("A")
        val b = add("B", "Pacific")
        add("C")
        val deleted = repository.places.first().first { it.id == b }

        repository.delete(b)
        assertEquals(emptyList<PlaceGroup>(), repository.groups.first())
        repository.restore(deleted, "Pacific")

        val restored = repository.places.first()
        assertEquals(listOf("A", "B", "C"), restored.map { it.name })
        assertEquals("Pacific", repository.groups.first().single().name)
        assertEquals(repository.groups.first().single().id, restored[1].groupId)
    }

    @Test
    fun update_renamesAndRegroups() = runBlocking {
        val a = add("A")

        repository.update(a, "  Alpha ", "Pacific")

        val place = repository.places.first().single()
        assertEquals("Alpha", place.name)
        assertEquals(repository.groups.first().single().id, place.groupId)
    }

    @Test
    fun aBlankGroupName_meansNoGroup() = runBlocking {
        add("A", "   ")

        assertNull(repository.places.first().single().groupId)
        assertEquals(emptyList<PlaceGroup>(), repository.groups.first())
    }

    @Test
    fun invalidPlaces_areRejectedBeforeAnythingIsWritten() {
        assertRejected { repository.add("A", 91.0, 0.0, "Etc/UTC", null) }
        assertRejected { repository.add("A", 0.0, 181.0, "Etc/UTC", null) }
        assertRejected { repository.add("A", Double.NaN, 0.0, "Etc/UTC", null) }
        assertRejected { repository.add("   ", 0.0, 0.0, "Etc/UTC", null) }
        assertRejected { repository.add("x".repeat(61), 0.0, 0.0, "Etc/UTC", null) }
        assertRejected { repository.add("A", 0.0, 0.0, "Etc/UTC", "g".repeat(61)) }

        runBlocking {
            assertEquals(emptyList<SavedPlace>(), repository.places.first())
            assertEquals(emptyList<PlaceGroup>(), repository.groups.first())
        }
    }

    @Test
    fun savedCoordinatesAndZone_roundTrip() = runBlocking {
        repository.add("Fiji", -17.7134, -178.065, "Pacific/Fiji", null)

        val place = repository.places.first().single()

        assertEquals(-17.7134, place.latitude, 0.0)
        assertEquals(-178.065, place.longitude, 0.0)
        assertEquals("Pacific/Fiji", place.zoneId)
    }
}
