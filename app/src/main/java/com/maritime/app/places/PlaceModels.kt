package com.maritime.app.places

import com.maritime.app.map.PointState
import com.maritime.app.map.PointZone
import com.maritime.app.map.formatLatitude
import com.maritime.app.map.formatLongitude
import com.maritime.app.map.normalizeLongitude
import java.time.Instant

data class PlaceGroup(val id: Long, val name: String, val sortOrder: Int)

data class SavedPlace(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val groupId: Long?,
    val sortOrder: Int,
    val createdAt: Instant,
)

const val MAX_NAME_LENGTH = 60

/** Thrown before anything is written, so the database never holds a value the UI cannot show. */
class InvalidPlaceException(message: String) : IllegalArgumentException(message)

fun isValidName(name: String): Boolean = name.trim().let { it.isNotEmpty() && it.length <= MAX_NAME_LENGTH }

internal fun requireName(name: String): String {
    if (!isValidName(name)) throw InvalidPlaceException("name must be 1 to $MAX_NAME_LENGTH characters")
    return name.trim()
}

internal fun requireCoordinates(latitude: Double, longitude: Double) {
    if (!(latitude in -90.0..90.0)) throw InvalidPlaceException("latitude out of range")
    if (!(longitude in -180.0..180.0)) throw InvalidPlaceException("longitude out of range")
}

/** What the Save action on the point panel proposes. [zoneId] is the one the engine gave for the point. */
data class PlaceDraft(val name: String, val latitude: Double, val longitude: Double, val zoneId: String)

/** [name] replaces the suggested one. Null while the zone is still being looked up or has no data, because a place needs a zone to show a time. */
fun draftFor(point: PointState, name: String? = null): PlaceDraft? {
    // normalizeLongitude shifts by 180 and back, which would change in-range values in the last bits.
    val longitude = if (point.longitude >= -180.0 && point.longitude < 180.0) point.longitude else normalizeLongitude(point.longitude)
    val draft = when (val zone = point.zone) {
        is PointZone.Land -> PlaceDraft(cityOf(zone.time.zone), point.latitude, longitude, zone.time.zone)
        is PointZone.Nautical -> PlaceDraft(
            "${formatLatitude(point.latitude)}, ${formatLongitude(longitude)}",
            point.latitude,
            longitude,
            zone.time.zone,
        )
        is PointZone.Overlapping -> zone.candidates.firstOrNull()
            ?.let { PlaceDraft(cityOf(it.zone), point.latitude, longitude, it.zone) }
        PointZone.Looking, PointZone.Unresolved -> null
    }
    return if (name == null) draft else draft?.copy(name = name.take(MAX_NAME_LENGTH))
}

/** `Asia/Ho_Chi_Minh` becomes `Ho Chi Minh`. */
fun cityOf(zoneId: String): String = zoneId.substringAfterLast('/').replace('_', ' ')

/** `Etc/GMT-8` is UTC+8, so showing its id would mislead. */
fun isNauticalZone(zoneId: String): Boolean = zoneId.startsWith("Etc/GMT")
