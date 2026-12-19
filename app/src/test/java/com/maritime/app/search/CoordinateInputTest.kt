package com.maritime.app.search

import com.maritime.app.map.formatLatitude
import com.maritime.app.map.formatLongitude
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateInputTest {
    private fun assertPoint(latitude: Double, longitude: Double, vararg texts: String) = texts.forEach { text ->
        val point = parseCoordinates(text)
        assertTrue("$text gave $point", point is CoordinateInput.Point)
        point as CoordinateInput.Point
        assertEquals(text, latitude, point.latitude, 1e-6)
        assertEquals(text, longitude, point.longitude, 1e-6)
    }

    @Test
    fun readsDecimalDegrees() {
        assertPoint(
            10.3157, 123.8854,
            "10.3157, 123.8854", "10.3157,123.8854", "10.3157 123.8854", "10.3157° N, 123.8854° E", "N10.3157 E123.8854",
            "10.3157n 123.8854e", "123.8854 E 10.3157 N", "10,3157 123,8854", "10,3157, 123,8854", "10,3157; 123,8854", "10.3157N,123.8854E",
        )
        assertPoint(-33.5, -70.25, "-33.5, -70.25", "−33.5 −70.25", "-33.5-70.25", "33.5 S 70.25 W")
        assertPoint(0.0, -0.5, "0 -0.5", "0N 0.5W")
        assertPoint(90.0, 180.0, "90, 180")
    }

    @Test
    fun readsDegreesAndDecimalMinutes() {
        assertPoint(
            10.315, 123.8875,
            "10 18.9 123 53.25", "10°18.9′ N, 123°53.25′ E", "10°18.9'N 123°53.25'E", "10-18.9N 123-53.25E", "N 10 18.9 E 123 53.25",
            "10 18.9, 123 53.25", "10°18,9'N 123°53,25'E",
        )
        assertPoint(-0.5, 10.0, "-0 30, 10 0", "0 30 S 10 E")
    }

    @Test
    fun readsDegreesMinutesAndSeconds() {
        assertPoint(
            10.51, -123.0125,
            "10 30 36, -123 0 45", "10°30′36″ N, 123°00′45″ W", "10°30'36\"N 123°0'45\"W", "10°30'36''N 123°0'45''W",
            "10:30:36 N 123:00:45 W",
        )
    }

    @Test
    fun readsWhatTheAppItselfShows() {
        assertPoint(
            10.315666666, -123.884666666,
            "${formatLatitude(10.315666666)}, ${formatLongitude(-123.884666666)}",
        )
    }

    @Test
    fun refusesWhatIsNotOneClearPosition() {
        listOf(
            "10", "10.3157,", "10.3157 N", "10 18.9 123", "91, 10", "10, 181", "123.8854, 10.3157 N", "123.8854, 10.3157",
            "10 75, 123 10", "10 18 61 123 10 10", "10.5 18 123.5 10", "10 N 20 N", "-10 S 20 E", "10, 5 12", "10,5,123,9",
            "10°18″ N 123° E", "1234 N 10 E", "10-18 123-54", "1.2.3, 4",
        ).forEach { assertEquals(it, CoordinateInput.Unclear, parseCoordinates(it)) }
    }

    @Test
    fun leavesNamesToTheSearch() {
        listOf("Cebu", "100 Mile House", "N'Djamena", "E", "Sao Paulo", "").forEach {
            assertEquals(it, CoordinateInput.NotCoordinates, parseCoordinates(it))
        }
    }
}
