package com.maritime.app.places

import com.maritime.app.map.NamedPoint
import com.maritime.app.map.PointState
import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceDraftTest {
    private fun zone(id: String, offset: Int = 0) = ZoneTime(id, offset, null, false, null)

    @Test
    fun landZone_isNamedAfterTheLastSegmentWithSpaces() {
        val draft = draftFor(PointState(10.8, 106.7, PointZone.Land(zone("Asia/Ho_Chi_Minh", 25200))))

        assertEquals(PlaceDraft("Ho Chi Minh", 10.8, 106.7, "Asia/Ho_Chi_Minh"), draft)
    }

    @Test
    fun aPickedNameReplacesTheZoneCity() {
        val point = PointState(10.3, 123.9, PointZone.Land(zone("Asia/Manila", 28800)))

        assertEquals(PlaceDraft("Cebu City", 10.3, 123.9, "Asia/Manila"), draftFor(point, "Cebu City"))
        assertEquals(60, draftFor(point, "x".repeat(80))?.name?.length)
    }

    @Test
    fun aPickedPlaceIsLeftOnceTheMapMoves() {
        val suva = NamedPoint("Suva", -18.1, 180.0)

        assertTrue(suva.isAt(PointState(-18.1, -180.0, PointZone.Looking)))
        assertFalse(suva.isAt(PointState(-18.1, -179.99, PointZone.Looking)))
    }

    @Test
    fun landZoneWithThreeSegments_usesOnlyTheLast() {
        val draft = draftFor(PointState(-51.6, -69.2, PointZone.Land(zone("America/Argentina/Rio_Gallegos", -10800))))

        assertEquals("Rio Gallegos", draft?.name)
    }

    @Test
    fun nauticalZone_isNamedAfterItsCoordinatesAndKeepsTheEtcId() {
        val draft = draftFor(PointState(10.3157, 123.8854, PointZone.Nautical(zone("Etc/GMT-8", 28800))))

        assertEquals(PlaceDraft("10°18.94′ N, 123°53.12′ E", 10.3157, 123.8854, "Etc/GMT-8"), draft)
    }

    @Test
    fun overlappingZones_useTheFirstCandidate() {
        val candidates = listOf(zone("Asia/Kolkata", 19800), zone("Asia/Kathmandu", 20700))

        val draft = draftFor(PointState(27.0, 88.0, PointZone.Overlapping(candidates)))

        assertEquals(PlaceDraft("Kolkata", 27.0, 88.0, "Asia/Kolkata"), draft)
    }

    @Test
    fun aLongitudePastTheAntimeridian_isStoredInsideTheValidRange() {
        val draft = draftFor(PointState(-17.0, 190.0, PointZone.Land(zone("Pacific/Fiji", 43200))))

        assertEquals(-170.0, draft?.longitude ?: 0.0, 1e-9)
    }

    @Test
    fun withoutAZone_thereIsNothingToSave() {
        assertNull(draftFor(PointState(1.0, 2.0, PointZone.Looking)))
        assertNull(draftFor(PointState(1.0, 2.0, PointZone.Unresolved)))
    }

    @Test
    fun aName_isValidFromOneToSixtyCharactersAfterTrimming() {
        assertTrue(isValidName("A"))
        assertTrue(isValidName("x".repeat(60)))
        assertTrue(isValidName("  Manila  "))
        assertFalse(isValidName("   "))
        assertFalse(isValidName(""))
        assertFalse(isValidName("x".repeat(61)))
    }

    @Test
    fun onlyEtcGmtZonesAreNautical() {
        assertTrue(isNauticalZone("Etc/GMT+5"))
        assertFalse(isNauticalZone("Asia/Manila"))
    }
}
