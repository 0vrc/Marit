package com.maritime.app.map

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val MIN_DECLINATION_DEGREES = 0.01
private const val STEP_DEGREES = 2

/** NOAA's solar position approximation. Returns (latitude, longitude) in degrees where the sun is overhead. */
fun subsolarPoint(at: Instant): Pair<Double, Double> {
    val utc = at.atZone(ZoneOffset.UTC)
    val minutes = utc.hour * 60.0 + utc.minute + utc.second / 60.0
    val gamma = 2 * Math.PI / 365 * (utc.dayOfYear - 1 + (minutes - 720) / 1440)
    val equationOfTime = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
        0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
    val declination = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
        0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
        0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
    return Math.toDegrees(declination) to normalizeLongitude((720 - minutes - equationOfTime) / 4)
}

/** A closed ring of (longitude, latitude) around the night side, closed over whichever pole is in darkness. */
fun nightPolygon(at: Instant): List<Pair<Double, Double>> {
    val (rawLatitude, longitude) = subsolarPoint(at)
    val declination = if (abs(rawLatitude) < MIN_DECLINATION_DEGREES) {
        if (rawLatitude < 0) -MIN_DECLINATION_DEGREES else MIN_DECLINATION_DEGREES
    } else rawLatitude
    val tanDeclination = tan(Math.toRadians(declination))
    val edge = (-180..180 step STEP_DEGREES).map { lon ->
        lon.toDouble() to Math.toDegrees(atan(-cos(Math.toRadians(lon - longitude)) / tanDeclination))
    }
    val pole = if (declination > 0) -90.0 else 90.0
    return edge + (180.0 to pole) + (-180.0 to pole) + edge.first()
}
