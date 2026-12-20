package com.maritime.app.search

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import com.maritime.app.regions.RegionBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the bundled index on the device's own SQLite. */
@RunWith(AndroidJUnit4::class)
class SqlitePlaceIndexTest {
    private val index = SqlitePlaceIndex(InstrumentationRegistry.getInstrumentation().targetContext)

    private fun first(query: String) = index.find(query)!!.first().let { Triple(it.kind, it.name, it.country) }

    @Test
    fun accentsDoNotMatter() {
        val saoPaulo = Triple(PlaceKind.Settlement, "São Paulo", "BR")
        assertEquals(saoPaulo, first("sao paulo"))
        assertEquals(saoPaulo, first("São Paulo"))
        assertEquals(Triple(PlaceKind.Settlement, "Łódź", "PL"), first("lodz"))
        assertEquals(Triple(PlaceKind.Settlement, "Tokyo", "JP"), first("東京"))
        assertEquals(Triple(PlaceKind.Settlement, "Seoul", "KR"), first("서울"))
        assertEquals(Triple(PlaceKind.Settlement, "Delhi", "IN"), first("दिल्ली"))
    }

    @Test
    fun partialNamesMatch() {
        assertEquals(Triple(PlaceKind.Settlement, "London", "GB"), first("lon"))
        assertEquals(Triple(PlaceKind.Settlement, "Cebu City", "PH"), first("cebu phil"))
        assertEquals(Triple(PlaceKind.Country, "Philippines", "PH"), first("philip"))
    }

    @Test
    fun portsAndOtherNamesMatch() {
        assertEquals(Triple(PlaceKind.Port, "Rotterdam", "NL"), first("port of rotterdam"))
        assertEquals(Triple(PlaceKind.Settlement, "Ho Chi Minh City", "VN"), first("saigon"))
        assertEquals(Triple(PlaceKind.Country, "Germany", "DE"), first("deutschland"))
    }

    @Test
    fun positionIsTheRealOne() {
        val cebu = index.find("cebu city")!!.first()
        assertEquals(10.3, cebu.latitude, 0.1)
        assertEquals(123.9, cebu.longitude, 0.1)
        assertEquals("Central Visayas, Philippines", cebu.detail("Country", "Port", Locale.US))
    }

    @Test
    fun oddInputIsSafe() {
        listOf("\"", "*", "cebu\" OR *", "NOT", "a NEAR b", "'; DROP TABLE place", "-", "terms:x", "🚢").forEach {
            assertNotNull(it, index.find(it))
        }
        assertTrue(index.find("qzxv")!!.isEmpty())
    }

    @Test
    fun largestPlaceInAnArea_alsoAcrossThe180Meridian() {
        assertEquals("Cebu City", index.largestPlaceIn(RegionBounds(10.15, 123.7, 10.45, 124.1)))
        assertEquals("Labasa", index.largestPlaceIn(RegionBounds(-17.0, 179.2, -16.3, -179.8)))
        assertEquals(null, index.largestPlaceIn(RegionBounds(-40.0, -120.0, -39.0, -119.0)))
    }
}
