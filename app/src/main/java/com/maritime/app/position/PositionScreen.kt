package com.maritime.app.position

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneBlock
import com.maritime.app.map.formatLatitude
import com.maritime.app.map.formatLocalTime
import com.maritime.app.map.formatLongitude
import com.maritime.app.map.formatOffset
import com.maritime.app.map.normalizeLongitude
import com.maritime.app.map.withSmallDayPeriod
import com.maritime.app.settings.LocalAppSettings
import com.maritime.app.settings.SpeedUnit
import com.maritime.app.settings.use24Hour
import com.maritime.app.ui.ScreenTitle
import com.maritime.app.ui.listWidth
import com.maritime.app.ui.theme.mapColors
import java.time.Duration
import java.time.Instant
import java.util.Locale

/** What the screen can ask for. [onSetShipTime] returns false when the zone cannot be read. */
data class PositionActions(
    val onAllowLocation: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onOpenLocationSettings: () -> Unit,
    val onSearch: () -> Unit,
    val onCopy: (String) -> Unit,
    val onSetShipTime: suspend (OperationalTime) -> Boolean,
    val onSettings: () -> Unit,
)

/** Decimal degrees, which other apps accept when pasted. */
fun decimalDegrees(latitude: Double, longitude: Double): String =
    String.format(Locale.ROOT, "%.5f, %.5f", latitude, normalizeLongitude(longitude))

@Composable
fun PositionScreen(
    state: PositionUiState,
    now: Instant,
    deviceOffsetSeconds: Int,
    actions: PositionActions,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = use24Hour(),
) {
    Column(modifier.listWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(R.string.tab_position, Modifier.weight(1f))
            IconButton(actions.onSettings, Modifier.padding(end = 8.dp)) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        when (val position = state.position) {
            PositionState.NeedsPermission -> MessageCard(
                title = null,
                body = R.string.position_need_body,
                buttons = { Button(actions.onAllowLocation, Modifier.minTarget()) { Text(stringResource(R.string.position_allow)) } },
            )
            PositionState.Denied -> MessageCard(
                title = R.string.position_denied_title,
                body = R.string.position_denied_body,
                buttons = {
                    Button(actions.onOpenAppSettings, Modifier.minTarget()) { Text(stringResource(R.string.position_open_settings)) }
                    OutlinedButton(actions.onSearch, Modifier.minTarget()) { Text(stringResource(R.string.position_search)) }
                },
            )
            PositionState.LocationOff -> MessageCard(
                title = R.string.position_off_title,
                body = R.string.position_off_body,
                buttons = {
                    Button(actions.onOpenLocationSettings, Modifier.minTarget()) { Text(stringResource(R.string.position_open_settings)) }
                },
            )
            is PositionState.Searching -> MessageCard(
                title = R.string.position_searching,
                body = null,
                bodyText = stringResource(R.string.position_searching_elapsed, elapsedSeconds(position.since, now)),
            )
            is PositionState.Located -> LocatedContent(position, state.ship, now, deviceOffsetSeconds, actions, is24Hour)
        }
        }
    }
}

@Composable
private fun LocatedContent(
    position: PositionState.Located,
    ship: ShipTime,
    now: Instant,
    deviceOffsetSeconds: Int,
    actions: PositionActions,
    is24Hour: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    val fix = position.fix
    CoordinatesCard(fix, now, actions.onCopy)
    LocalTimeCard(position.zone, now, deviceOffsetSeconds, is24Hour, locale)
    ClocksCard(ship, now, deviceOffsetSeconds, is24Hour, locale, startOffset = zoneOffset(position.zone), actions.onSetShipTime)
    MovementCard(if (fix.isStale(now)) Movement.Unknown else position.movement, LocalAppSettings.current.speedUnit)
    Text(
        stringResource(R.string.position_not_for_navigation),
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CoordinatesCard(fix: Fix, now: Instant, onCopy: (String) -> Unit) {
    val format = LocalAppSettings.current.coordinates
    val stale = fix.isStale(now)
    val seconds = elapsedSeconds(fix.time, now)
    val status = listOfNotNull(
        fix.accuracyMeters?.let { stringResource(R.string.position_accuracy, Math.round(it)) }
            ?: stringResource(R.string.position_accuracy_unknown),
        when {
            seconds < 60 -> stringResource(R.string.position_age_seconds, seconds)
            seconds < 3600 -> stringResource(R.string.position_age_minutes, seconds / 60)
            else -> stringResource(R.string.position_age_hours, seconds / 3600)
        },
        if (stale) stringResource(R.string.position_old_fix) else null,
    ).joinToString(" · ")
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.point_coordinates, formatLatitude(fix.latitude, format), formatLongitude(fix.longitude, format)),
                Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton({ onCopy(decimalDegrees(fix.latitude, fix.longitude)) }, Modifier.size(48.dp)) {
                Icon(
                    painterResource(R.drawable.ic_content_copy),
                    stringResource(R.string.position_copy_description),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            status,
            color = if (stale) MaterialTheme.mapColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun LocalTimeCard(zone: PointZone, now: Instant, deviceOffsetSeconds: Int, is24Hour: Boolean, locale: Locale) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Panel {
        when (zone) {
            is PointZone.Land -> ZoneBlock(
                zone.time, stringResource(R.string.position_here, zone.time.zone), now, deviceOffsetSeconds, is24Hour, locale, hero = true,
            )
            is PointZone.Nautical -> {
                ZoneBlock(
                    zone.time,
                    stringResource(R.string.position_estimated_zone, formatOffset(zone.time.offsetSeconds)),
                    now, deviceOffsetSeconds, is24Hour, locale, hero = true,
                )
                Text(stringResource(R.string.position_ship_may_differ), color = muted, style = MaterialTheme.typography.bodyMedium)
            }
            is PointZone.Overlapping -> {
                Text(
                    pluralStringResource(R.plurals.point_overlapping_count, zone.candidates.size, zone.candidates.size),
                    color = muted,
                    style = MaterialTheme.typography.labelLarge,
                )
                zone.candidates.forEach { ZoneBlock(it, null, now, deviceOffsetSeconds, is24Hour, locale, hero = false) }
            }
            PointZone.Unresolved, PointZone.Looking -> Text(
                stringResource(R.string.point_unresolved),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun ClocksCard(
    ship: ShipTime,
    now: Instant,
    deviceOffsetSeconds: Int,
    is24Hour: Boolean,
    locale: Locale,
    startOffset: Int,
    onSet: suspend (OperationalTime) -> Boolean,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val offset = ship.offsetSeconds
    val onSurface = MaterialTheme.colorScheme.onSurface
    Panel {
        ClockRow(stringResource(R.string.position_utc), null) { ClockTime(formatLocalTime(now, 0, is24Hour, locale)) }
        ClockRow(stringResource(R.string.position_ship_title), if (offset != null) shipBasis(ship.setting) else null) {
            when {
                ship.setting == OperationalTime.NotSet ->
                    Text(stringResource(R.string.position_ship_not_set), color = onSurface, style = MaterialTheme.typography.titleMedium)
                offset == null -> Text(
                    stringResource(R.string.position_ship_zone_unreadable, (ship.setting as OperationalTime.Zone).id),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                else -> ClockTime(formatLocalTime(now, offset, is24Hour, locale))
            }
            val set = ship.setting == OperationalTime.NotSet
            val description = stringResource(R.string.position_ship_set_description)
            TextButton(
                { editing = true },
                Modifier.minTarget().semantics { if (set) contentDescription = description },
            ) { Text(stringResource(if (set) R.string.position_ship_set else R.string.position_ship_change)) }
        }
        ClockRow(stringResource(R.string.position_device_time), formatOffset(deviceOffsetSeconds)) {
            ClockTime(formatLocalTime(now, deviceOffsetSeconds, is24Hour, locale))
        }
    }
    if (editing) {
        ShipTimeDialog(current = ship.setting, startOffset = startOffset, onSet = onSet, onDismiss = { editing = false })
    }
}

@Composable
private fun MovementCard(movement: Movement, unit: SpeedUnit) {
    val speed = when (movement) {
        is Movement.Moving -> formatSpeed(movement.speedMetersPerSecond, unit)
        // A slow drift also counts as stationary, so a plain zero would be untrue.
        Movement.Stationary -> stringResource(R.string.movement_speed_under, formatSpeed(MovementTracker.START_SPEED, unit))
        Movement.Unknown -> stringResource(R.string.movement_unknown)
    }
    val course = (movement as? Movement.Moving)?.courseDegrees
    val courseText = course?.let(::formatCourse) ?: "\u2013"
    val courseWords = when {
        course != null -> null
        movement == Movement.Stationary -> stringResource(R.string.movement_course_none)
        else -> stringResource(R.string.movement_course_unknown)
    }
    Panel {
        Text(
            stringResource(
                when (movement) {
                    is Movement.Moving -> R.string.movement_moving
                    Movement.Stationary -> R.string.movement_stationary
                    Movement.Unknown -> R.string.movement_unknown
                },
            ),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
        )
        ClockRow(stringResource(R.string.movement_speed), null) {
            Text(speed, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        }
        ClockRow(stringResource(R.string.movement_course), null) {
            Text(
                courseText,
                if (courseWords != null) Modifier.semantics { contentDescription = courseWords } else Modifier,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Text(stringResource(R.string.movement_source), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun formatSpeed(metersPerSecond: Float, unit: SpeedUnit): String =
    stringResource(
        R.string.movement_speed_value,
        String.format(LocalConfiguration.current.locales[0], "%.1f", metersPerSecond * unit.perMetrePerSecond),
        stringResource(unit.short),
    )

@Composable
private fun ClockRow(label: String, basis: String?, trailing: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (basis != null) Text(basis, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        trailing()
    }
}

@Composable
private fun ClockTime(time: String) {
    Text(withSmallDayPeriod(time), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun shipBasis(setting: OperationalTime): String = when (setting) {
    is OperationalTime.FixedOffset -> stringResource(R.string.position_ship_fixed, formatOffset(setting.seconds))
    is OperationalTime.Zone -> setting.id
    OperationalTime.NotSet -> ""
}

@Composable
private fun MessageCard(
    title: Int?,
    body: Int?,
    modifier: Modifier = Modifier,
    bodyText: String? = body?.let { stringResource(it) },
    buttons: @Composable () -> Unit = {},
) {
    Panel(modifier) {
        if (title != null) Text(stringResource(title), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        if (bodyText != null) Text(bodyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        buttons()
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

private fun Modifier.minTarget() = defaultMinSize(minHeight = 48.dp)

private fun elapsedSeconds(from: Instant, now: Instant): Int = Duration.between(from, now).seconds.coerceAtLeast(0).toInt()

private fun zoneOffset(zone: PointZone): Int = when (zone) {
    is PointZone.Land -> zone.time.offsetSeconds
    is PointZone.Nautical -> zone.time.offsetSeconds
    is PointZone.Overlapping -> zone.candidates.first().offsetSeconds
    else -> 0
}
