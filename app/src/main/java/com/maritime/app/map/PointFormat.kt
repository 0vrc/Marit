package com.maritime.app.map

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Degrees and decimal minutes, such as `10°18.94′ N`. Dots are used as the decimal mark in every locale. */
fun formatLatitude(latitude: Double): String = degreesMinutes(latitude, "N", "S")

fun formatLongitude(longitude: Double): String = degreesMinutes(normalizeLongitude(longitude), "E", "W")

private fun degreesMinutes(value: Double, positive: String, negative: String): String {
    val hundredthsOfMinute = (abs(value) * 60 * 100).roundToLong()
    val degrees = hundredthsOfMinute / 6000
    val minutes = (hundredthsOfMinute % 6000) / 100.0
    return String.format(Locale.ROOT, "%d°%05.2f′ %s", degrees, minutes, if (value < 0) negative else positive)
}

/** `UTC+5:45`, `UTC−4` with a true minus sign, and `UTC±0`. Seconds are dropped. */
fun formatOffset(offsetSeconds: Int): String {
    val minutes = abs(offsetSeconds) / 60
    if (minutes == 0) return "UTC±0"
    val sign = if (offsetSeconds < 0) "−" else "+"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "UTC$sign$hours" else String.format(Locale.ROOT, "UTC%s%d:%02d", sign, hours, rest)
}

fun formatLocalTime(instant: Instant, offsetSeconds: Int, is24Hour: Boolean, locale: Locale): String {
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, locale).format(instant.atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds)))
}

/** The full date with the weekday, in the order the locale uses. */
fun formatDate(instant: Instant, offsetSeconds: Int, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        .format(instant.atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds)))

/**
 * How far a zone is from the device, in whole minutes, as `2 h 45 min` pieces inside the given templates.
 * [ahead] and [behind] are format strings with one `%s` for the duration.
 */
fun formatDifference(zoneOffsetSeconds: Int, deviceOffsetSeconds: Int, same: String, ahead: String, behind: String): String {
    val minutes = (zoneOffsetSeconds - deviceOffsetSeconds) / 60
    if (minutes == 0) return same
    val hours = abs(minutes) / 60
    val rest = abs(minutes) % 60
    val duration = listOfNotNull(hours.takeIf { it > 0 }?.let { "$it h" }, rest.takeIf { it > 0 }?.let { "$it min" }).joinToString(" ")
    return String.format(Locale.ROOT, if (minutes > 0) ahead else behind, duration)
}
