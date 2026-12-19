package com.maritime.app.map

import com.maritime.engine.HorizonDay
import com.maritime.engine.SunDay
import org.junit.Assert.assertEquals
import org.junit.Test

class SunModelsTest {
    private val day = 24 * 3_600L

    private fun sunDay(sun: HorizonDay, astronomical: HorizonDay) =
        SunDay(0, day, emptyList(), sun, astronomical, astronomical, astronomical)

    private fun hours(spans: List<SunSpan>) = spans.map { Triple(it.from / 3_600, it.to / 3_600, it.phase) }

    @Test
    fun anOrdinaryDay_goesFromNightThroughTwilightToDayAndBack() {
        val spans = sunDay(
            HorizonDay.Crosses(listOf(6 * 3_600L), listOf(18 * 3_600L)),
            HorizonDay.Crosses(listOf(5 * 3_600L), listOf(19 * 3_600L)),
        ).spans()
        assertEquals(
            listOf(
                Triple(0L, 5L, SunPhase.Night),
                Triple(5L, 6L, SunPhase.Twilight),
                Triple(6L, 18L, SunPhase.Day),
                Triple(18L, 19L, SunPhase.Twilight),
                Triple(19L, 24L, SunPhase.Night),
            ),
            hours(spans),
        )
        assertEquals(12 * 3_600L, spans.daylightSeconds())
    }

    @Test
    fun polarDay_isOneSpanOfDaylight() {
        val spans = sunDay(HorizonDay.AlwaysAbove, HorizonDay.AlwaysAbove).spans()
        assertEquals(listOf(Triple(0L, 24L, SunPhase.Day)), hours(spans))
        assertEquals(day, spans.daylightSeconds())
    }

    @Test
    fun polarNight_stillShowsTwilight() {
        val spans = sunDay(HorizonDay.AlwaysBelow, HorizonDay.Crosses(listOf(8 * 3_600L), listOf(16 * 3_600L))).spans()
        assertEquals(
            listOf(Triple(0L, 8L, SunPhase.Night), Triple(8L, 16L, SunPhase.Twilight), Triple(16L, 24L, SunPhase.Night)),
            hours(spans),
        )
        assertEquals(0L, spans.daylightSeconds())
    }

    @Test
    fun aSunsetJustAfterMidnight_countsTheMinutesOfDaylightBeforeIt() {
        val spans = sunDay(
            HorizonDay.Crosses(listOf(2 * 3_600L), listOf(3_600L)),
            HorizonDay.AlwaysAbove,
        ).spans()
        assertEquals(
            listOf(Triple(0L, 1L, SunPhase.Day), Triple(1L, 2L, SunPhase.Twilight), Triple(2L, 24L, SunPhase.Day)),
            hours(spans),
        )
        assertEquals(23 * 3_600L, spans.daylightSeconds())
    }
}
