package com.maritime.app.places

import com.maritime.app.map.ZoneSnapshotSource
import com.maritime.app.map.ZoneTime
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** How many quarter hours the scale covers. Every zone in use today is a whole number of quarters from UTC. */
const val COMPARE_QUARTERS = 96
private val QUARTER: Duration = Duration.ofMinutes(15)
private const val HOUR_SECONDS = 3_600L
private const val MARK_SECONDS = 6 * HOUR_SECONDS

/** The same 24 real hours for every row, starting at [start]. */
data class CompareUiState(val start: Instant, val rows: List<CompareRow>) {
    val end: Instant get() = quarter(COMPARE_QUARTERS)

    fun quarter(index: Int): Instant = start.plus(QUARTER.multipliedBy(index.toLong()))

    fun fraction(at: Instant): Float =
        (Duration.between(start, at).toMillis().toFloat() / Duration.between(start, end).toMillis()).coerceIn(0f, 1f)
}

/** [zones] has more than one entry when the clocks change within the 24 hours. [hasData] is false when UTC stands in. */
data class CompareRow(val label: CompareLabel, val zones: List<ZoneTime>, val hasData: Boolean = true) {
    fun at(instant: Instant): ZoneTime = zones.firstOrNull { it.validUntil == null || instant < it.validUntil } ?: zones.last()
}

sealed interface CompareLabel {
    data object Device : CompareLabel
    data object Utc : CompareLabel
    data class Place(val id: Long, val name: String) : CompareLabel
}

/** Where a row's own clock passes midnight, 6, 12 or 18 hours. */
data class HourMark(val quarter: Int, val at: Instant)

/** Part of a bar, in quarter hours. [isDay] means 6:00 to 18:00 on that row's clock. It says nothing about the sun. */
data class DayPart(val from: Int, val to: Int, val isDay: Boolean)

/** The start of the device's current hour, so the scale begins on a whole hour of the first row. */
fun compareStart(now: Instant, deviceOffsetSeconds: Int): Instant {
    val local = now.epochSecond + deviceOffsetSeconds
    return Instant.ofEpochSecond(Math.floorDiv(local, HOUR_SECONDS) * HOUR_SECONDS - deviceOffsetSeconds)
}

/** Blocking. The zone's rules from [start] to [end], one entry for each offset in force. Empty when they cannot be read. */
fun ZoneSnapshotSource.between(zone: String, start: Instant, end: Instant): List<ZoneTime> = buildList {
    var from: Instant? = start
    while (from != null && from < end) {
        val time = snapshot(zone, from) ?: return emptyList()
        add(time)
        from = time.validUntil?.takeIf { it > from }
    }
}

/** Android's own rules, so the device row always matches the status bar. */
val deviceZoneSnapshots = ZoneSnapshotSource { zone, now ->
    val rules = ZoneId.of(zone).rules
    ZoneTime(zone, rules.getOffset(now).totalSeconds, null, rules.isDaylightSavings(now), rules.nextTransition(now)?.instant)
}

private fun CompareRow.localSeconds(at: Instant): Long = at.epochSecond + at(at).offsetSeconds

fun CompareUiState.hourMarks(row: CompareRow): List<HourMark> = (0 until COMPARE_QUARTERS).mapNotNull { index ->
    val at = quarter(index)
    fun part(instant: Instant) = Math.floorDiv(row.localSeconds(instant), MARK_SECONDS)
    HourMark(index, at).takeIf { part(at) != part(at.minus(QUARTER)) }
}

fun CompareUiState.dayParts(row: CompareRow): List<DayPart> = buildList {
    for (index in 0 until COMPARE_QUARTERS) {
        val isDay = Math.floorMod(Math.floorDiv(row.localSeconds(quarter(index)), HOUR_SECONDS), 24L) in 6L..17L
        val last = lastOrNull()
        if (last?.isDay == isDay) set(lastIndex, last.copy(to = index + 1)) else add(DayPart(index, index + 1, isDay))
    }
}
