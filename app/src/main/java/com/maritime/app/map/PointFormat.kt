package com.maritime.app.map

import com.maritime.app.settings.CoordinateFormat
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** `10°18.94′ N`, `10°18′56.4″ N` or `10.31567° N`. Dots are used as the decimal mark in every locale. */
fun formatLatitude(latitude: Double, format: CoordinateFormat = CoordinateFormat.Minutes): String = degrees(latitude, "N", "S", format)

fun formatLongitude(longitude: Double, format: CoordinateFormat = CoordinateFormat.Minutes): String =
    degrees(normalizeLongitude(longitude), "E", "W", format)

private fun degrees(value: Double, positive: String, negative: String, format: CoordinateFormat): String {
    val side = if (value < 0) negative else positive
    // Rounded before it is split, so it never reads 60 minutes or 60 seconds.
    return when (format) {
        CoordinateFormat.Minutes -> {
            val hundredths = (abs(value) * 60 * 100).roundToLong()
            String.format(Locale.ROOT, "%d°%05.2f′ %s", hundredths / 6_000, hundredths % 6_000 / 100.0, side)
        }
        CoordinateFormat.Seconds -> {
            val tenths = (abs(value) * 3_600 * 10).roundToLong()
            String.format(Locale.ROOT, "%d°%02d′%04.1f″ %s", tenths / 36_000, tenths % 36_000 / 600, tenths % 600 / 10.0, side)
        }
        CoordinateFormat.Decimal -> String.format(Locale.ROOT, "%.5f° %s", abs(value), side)
    }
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
