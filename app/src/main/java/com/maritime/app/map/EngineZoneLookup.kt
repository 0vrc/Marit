package com.maritime.app.map

import android.util.Log
import com.maritime.engine.CoordinateException
import com.maritime.engine.ZoneException
import com.maritime.engine.ZoneResolution
import com.maritime.engine.resolveZone
import com.maritime.engine.zoneSnapshot
import java.time.Instant

object EngineZoneLookup : ZoneLookup, ZoneSnapshotSource {
    override fun at(latitude: Double, longitude: Double, now: Instant): PointZone = try {
        when (val resolved = resolveZone(latitude, normalizeLongitude(longitude))) {
            is ZoneResolution.Land -> PointZone.Land(snapshotOrThrow(resolved.zone, now))
            is ZoneResolution.Overlapping -> PointZone.Overlapping(resolved.zones.map { snapshotOrThrow(it, now) })
            is ZoneResolution.Nautical ->
                PointZone.Nautical(ZoneTime(resolved.zone, resolved.offsetSeconds, null, false, null))
            ZoneResolution.Unresolved -> PointZone.Unresolved
        }
    } catch (e: CoordinateException) {
        Log.w(TAG, "zone lookup rejected the coordinate: ${e.javaClass.simpleName}")
        PointZone.Unresolved
    } catch (e: ZoneException) {
        Log.w(TAG, "zone rules lookup failed: ${e.javaClass.simpleName}")
        PointZone.Unresolved
    }

    override fun snapshot(zone: String, now: Instant): ZoneTime? = try {
        snapshotOrThrow(zone, now)
    } catch (e: ZoneException) {
        Log.w(TAG, "zone rules lookup failed: ${e.javaClass.simpleName}")
        null
    }

    private fun snapshotOrThrow(zone: String, now: Instant): ZoneTime {
        val s = zoneSnapshot(zone, now.epochSecond)
        return ZoneTime(
            zone = zone,
            offsetSeconds = s.offsetSeconds,
            abbreviation = s.abbreviation,
            isDst = s.isDst,
            validUntil = s.validUntilUnixSeconds?.let(Instant::ofEpochSecond),
        )
    }

    private const val TAG = "MariTime"
}
