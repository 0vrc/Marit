package com.maritime.app.map

import android.util.Log
import com.maritime.engine.HorizonDay
import com.maritime.engine.SunDay
import com.maritime.engine.SunException
import com.maritime.engine.sunDay
import java.time.Instant

/** The sun over one local day. [zones] holds one entry for each offset in force, because clocks can change that day. */
data class SunToday(val day: SunDay, val zones: List<ZoneTime>) {
    val end: Instant get() = Instant.ofEpochSecond(day.endUnixSeconds)
}

/** Blocking. Null when the sun cannot be computed for that zone and time. */
fun interface SunLookup {
    fun at(latitude: Double, longitude: Double, zone: String, now: Instant): SunToday?
}

object EngineSunLookup : SunLookup {
    override fun at(latitude: Double, longitude: Double, zone: String, now: Instant): SunToday? = try {
        val day = sunDay(latitude, normalizeLongitude(longitude), zone, now.epochSecond)
        EngineZoneLookup.between(zone, Instant.ofEpochSecond(day.startUnixSeconds), Instant.ofEpochSecond(day.endUnixSeconds))
            .takeIf { it.isNotEmpty() }
            ?.let { SunToday(day, it) }
    } catch (e: SunException) {
        Log.w("MariTime", "sun lookup failed: ${e.javaClass.simpleName}")
        null
    }
}

/** Twilight here is all three kinds together, until the sun is 18° below the horizon. */
enum class SunPhase { Day, Twilight, Night }

/** In Unix seconds. */
data class SunSpan(val from: Long, val to: Long, val phase: SunPhase)

/** The whole day in order, without gaps. */
fun SunDay.spans(): List<SunSpan> =
    (listOf(startUnixSeconds, endUnixSeconds) + sunriseSunset.times() + astronomical.times()).distinct().sorted()
        .zipWithNext { from, to ->
            val middle = (from + to) / 2
            val phase = when {
                sunriseSunset.isAbove(middle) -> SunPhase.Day
                astronomical.isAbove(middle) -> SunPhase.Twilight
                else -> SunPhase.Night
            }
            SunSpan(from, to, phase)
        }

fun List<SunSpan>.daylightSeconds(): Long = filter { it.phase == SunPhase.Day }.sumOf { it.to - it.from }

private fun HorizonDay.times(): List<Long> = if (this is HorizonDay.Crosses) risesUnixSeconds + setsUnixSeconds else emptyList()

private fun HorizonDay.isAbove(at: Long): Boolean = when (this) {
    HorizonDay.AlwaysAbove -> true
    HorizonDay.AlwaysBelow -> false
    is HorizonDay.Crosses -> {
        val crossings = (risesUnixSeconds.map { it to true } + setsUnixSeconds.map { it to false }).sortedBy { it.first }
        // Before the first crossing the sun is on the side that crossing leaves.
        crossings.lastOrNull { it.first <= at }?.second ?: !crossings.first().second
    }
}
