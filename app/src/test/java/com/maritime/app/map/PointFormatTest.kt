package com.maritime.app.map

import com.maritime.app.settings.CoordinateFormat
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PointFormatTest {
    private val kathmanduNight = Instant.parse("2026-12-16T20:30:00Z")

    @Test
    fun latitude_cebu_isDegreesAndDecimalMinutesNorth() = assertEquals("10°18.94′ N", formatLatitude(10.3157))

    @Test
    fun longitude_cebu_isDegreesAndDecimalMinutesEast() = assertEquals("123°53.12′ E", formatLongitude(123.8854))

    @Test
    fun latitude_negative_usesSouth() = assertEquals("33°52.13′ S", formatLatitude(-33.8688))

    @Test
    fun coordinates_inSeconds_carryWhenTheyRoundUp() {
        assertEquals("10°18′56.5″ N", formatLatitude(10.3157, CoordinateFormat.Seconds))
        assertEquals("11°00′00.0″ S", formatLatitude(-10.99999999, CoordinateFormat.Seconds))
    }

    @Test
    fun coordinates_inDecimalDegrees_nameTheSide() {
        assertEquals("10.31570° N", formatLatitude(10.3157, CoordinateFormat.Decimal))
        assertEquals("170.00000° W", formatLongitude(190.0, CoordinateFormat.Decimal))
    }

    @Test
    fun latitude_zero_isPaddedMinutes() = assertEquals("0°00.00′ N", formatLatitude(0.0))

    @Test
    fun longitude_minutesRoundingUpToSixty_carriesIntoDegrees() = assertEquals("180°00.00′ W", formatLongitude(-179.99999))

    @Test
    fun longitude_pastTheAntimeridian_isWrapped() = assertEquals("170°00.00′ W", formatLongitude(190.0))

    @Test
    fun offset_wholeHourEast() = assertEquals("UTC+8", formatOffset(28800))

    @Test
    fun offset_nepal_hasMinutes() = assertEquals("UTC+5:45", formatOffset(20700))

    @Test
    fun offset_halfHourWest_usesMinusSignAndMinutes() = assertEquals("UTC−3:30", formatOffset(-12600))

    @Test
    fun offset_wholeHourWest_usesMinusSign() = assertEquals("UTC−4", formatOffset(-14400))

    @Test
    fun offset_zero_isPlusMinusZero() = assertEquals("UTC±0", formatOffset(0))

    @Test
    fun time_24Hour_addsTheOffset() = assertEquals("02:15", formatLocalTime(kathmanduNight, 20700, true, Locale.US))

    @Test
    fun time_12Hour_showsAmPm() = assertEquals("2:15 AM", formatLocalTime(kathmanduNight, 20700, false, Locale.US))

    @Test
    fun date_crossesToTheNextDayWithTheOffset() =
        assertEquals("Thursday, December 17, 2026", formatDate(kathmanduNight, 20700, Locale.US))

    @Test
    fun date_sameInstantWestOfUtc_isThePreviousDay() =
        assertEquals("Wednesday, December 16, 2026", formatDate(kathmanduNight, -14400, Locale.US))

    private fun difference(zone: Int, device: Int) =
        formatDifference(zone, device, same = "Same time as this device", ahead = "%s ahead", behind = "%s behind")

    @Test
    fun difference_equalOffsets_isSameTime() = assertEquals("Same time as this device", difference(28800, 28800))

    @Test
    fun difference_hoursAndMinutesAhead() = assertEquals("2 h 45 min ahead", difference(20700, 10800))

    @Test
    fun difference_wholeHoursBehind() = assertEquals("4 h behind", difference(-14400, 0))

    @Test
    fun difference_minutesOnlyAhead() = assertEquals("45 min ahead", difference(20700, 18000))
}
