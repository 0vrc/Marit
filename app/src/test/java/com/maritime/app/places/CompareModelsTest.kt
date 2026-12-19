package com.maritime.app.places

import com.maritime.app.map.ZoneTime
import com.maritime.app.map.between
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class CompareModelsTest {
    private val start = Instant.parse("2026-12-20T00:00:00Z")

    /** Uses the JVM's rules. `PlacesViewModel` passes the engine's for saved places. */
    private fun row(zone: String, from: Instant = start) =
        CompareRow(CompareLabel.Utc, deviceZoneSnapshots.between(zone, from, from.plusSeconds(86_400)))

    private fun midnight(zone: String, from: Instant = start): Int {
        val state = CompareUiState(from, emptyList())
        val row = row(zone, from)
        return state.hourMarks(row).single { (it.at.epochSecond + row.at(it.at).offsetSeconds) % 86_400 == 0L }.quarter
    }

    @Test
    fun halfAndQuarterHourZonesLineUp() {
        // Midnight comes 24 h minus the offset after 00:00 UTC, counted in quarter hours.
        assertEquals(0, midnight("UTC"))
        assertEquals(74, midnight("Asia/Kolkata")) // 18:30 UTC
        assertEquals(73, midnight("Asia/Kathmandu")) // 18:15 UTC
        assertEquals(64, midnight("Asia/Manila")) // 16:00 UTC
        assertEquals(14, midnight("America/St_Johns")) // 03:30 UTC
        assertEquals(41, midnight("Pacific/Chatham")) // 10:15 UTC, with daylight saving
    }

    @Test
    fun theDayPartIsSixToSixOnTheRowsOwnClock() {
        val state = CompareUiState(start, emptyList())
        assertEquals(listOf(DayPart(0, 24, false), DayPart(24, 72, true), DayPart(72, 96, false)), state.dayParts(row("UTC")))
        // 00:00 UTC is 05:45 in Kathmandu.
        assertEquals(listOf(DayPart(0, 1, false), DayPart(1, 49, true), DayPart(49, 96, false)), state.dayParts(row("Asia/Kathmandu")))
    }

    @Test
    fun aClockChangeInsideTheDayMovesOnlyWhatComesAfterIt() {
        // London moves from UTC+0 to UTC+1 at 01:00 UTC on 29 March 2026.
        val from = Instant.parse("2026-03-29T00:00:00Z")
        val london = row("Europe/London", from)

        assertEquals(listOf(0, 3600), london.zones.map { it.offsetSeconds })
        assertEquals(0, london.at(from.plusSeconds(3_599)).offsetSeconds)
        assertEquals(3600, london.at(from.plusSeconds(3_600)).offsetSeconds)
        assertEquals(listOf(0, 20, 44, 68, 92), CompareUiState(from, emptyList()).hourMarks(london).map { it.quarter })
    }

    @Test
    fun theScaleStartsOnTheDevicesWholeHour() {
        val now = Instant.parse("2026-12-20T10:50:00Z")
        assertEquals(Instant.parse("2026-12-20T10:00:00Z"), compareStart(now, 0))
        assertEquals(Instant.parse("2026-12-20T10:30:00Z"), compareStart(now, 19_800))
        assertEquals(Instant.parse("2026-12-20T10:15:00Z"), compareStart(now, 20_700))
    }

    @Test
    fun unreadableRulesGiveNoZones() {
        assertEquals(emptyList<ZoneTime>(), com.maritime.app.map.ZoneSnapshotSource { _, _ -> null }.between("X/Y", start, start.plusSeconds(1)))
    }
}
