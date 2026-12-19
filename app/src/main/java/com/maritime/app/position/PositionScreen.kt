package com.maritime.app.position

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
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
import com.maritime.app.ui.theme.mapColors
import java.time.Duration
import java.time.Instant
import java.util.Locale

/** What the screen can ask for. [onSetShipTime] returns false when the zone cannot be read. */
data class PositionActions(
    val onAllowLocation: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onOpenLocationSettings: () -> Unit,
    val onPickOnMap: () -> Unit,
    val onCopy: (String) -> Unit,
    val onSetShipTime: suspend (OperationalTime) -> Boolean,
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
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    OutlinedButton(actions.onPickOnMap, Modifier.minTarget()) { Text(stringResource(R.string.position_pick_on_map)) }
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
    CoordinatesCard(fix, actions.onCopy)
    LocalTimeCard(position.zone, now, deviceOffsetSeconds, is24Hour, locale)
    TimeCard(stringResource(R.string.position_utc), formatLocalTime(now, 0, is24Hour, locale), null)
    ShipTimeCard(ship, now, is24Hour, locale, startOffset = zoneOffset(position.zone), actions.onSetShipTime)
    FixCard(fix, now)
    TimeCard(stringResource(R.string.position_device_time), formatLocalTime(now, deviceOffsetSeconds, is24Hour, locale), formatOffset(deviceOffsetSeconds))
    Text(
        stringResource(R.string.position_not_for_navigation),
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CoordinatesCard(fix: Fix, onCopy: (String) -> Unit) {
    val copyDescription = stringResource(R.string.position_copy_description)
    Panel {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.point_coordinates, formatLatitude(fix.latitude), formatLongitude(fix.longitude)),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedButton(
                onClick = { onCopy(decimalDegrees(fix.latitude, fix.longitude)) },
                modifier = Modifier.minTarget().semantics { contentDescription = copyDescription },
            ) { Text(stringResource(R.string.position_copy)) }
        }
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
private fun TimeCard(label: String, time: String, detail: String?) {
    Panel {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(withSmallDayPeriod(time), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium)
            if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ShipTimeCard(
    ship: ShipTime,
    now: Instant,
    is24Hour: Boolean,
    locale: Locale,
    startOffset: Int,
    onSet: suspend (OperationalTime) -> Boolean,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val offset = ship.offsetSeconds
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Panel {
        Text(stringResource(R.string.position_ship_title), color = muted, style = MaterialTheme.typography.labelLarge)
        when {
            ship.setting == OperationalTime.NotSet ->
                Text(stringResource(R.string.position_ship_not_set), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            offset == null -> Text(
                stringResource(R.string.position_ship_zone_unreadable, (ship.setting as OperationalTime.Zone).id),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
            else -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        withSmallDayPeriod(formatLocalTime(now, offset, is24Hour, locale)),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(formatOffset(offset), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                }
                Text(shipBasis(ship.setting), color = muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedButton(onClick = { editing = true }, Modifier.minTarget()) {
            Text(stringResource(if (ship.setting == OperationalTime.NotSet) R.string.position_ship_set else R.string.position_ship_change))
        }
    }
    if (editing) {
        ShipTimeDialog(current = ship.setting, startOffset = startOffset, onSet = onSet, onDismiss = { editing = false })
    }
}

@Composable
private fun shipBasis(setting: OperationalTime): String = when (setting) {
    is OperationalTime.FixedOffset -> stringResource(R.string.position_ship_fixed, formatOffset(setting.seconds))
    is OperationalTime.Zone -> setting.id
    OperationalTime.NotSet -> ""
}

@Composable
private fun FixCard(fix: Fix, now: Instant) {
    val stale = fix.isStale(now)
    val ageColor = if (stale) MaterialTheme.mapColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
    val seconds = elapsedSeconds(fix.time, now)
    Panel {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                fix.accuracyMeters?.let { stringResource(R.string.position_accuracy, Math.round(it)) }
                    ?: stringResource(R.string.position_accuracy_unknown),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                when {
                    seconds < 60 -> stringResource(R.string.position_age_seconds, seconds)
                    seconds < 3600 -> stringResource(R.string.position_age_minutes, seconds / 60)
                    else -> stringResource(R.string.position_age_hours, seconds / 3600)
                },
                color = ageColor,
                style = MaterialTheme.typography.titleMedium,
            )
            if (stale) Text(stringResource(R.string.position_old_fix), color = ageColor, style = MaterialTheme.typography.titleMedium)
        }
    }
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
