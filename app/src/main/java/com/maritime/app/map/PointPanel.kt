package com.maritime.app.map

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.settings.LocalAppSettings
import com.maritime.app.settings.use24Hour
import java.time.Instant
import java.util.Locale

/** The selected point's time, zone and coordinates. [deviceOffsetSeconds] is what the differences are measured from. */
@Composable
fun PointPanel(
    point: PointState,
    now: Instant,
    deviceOffsetSeconds: Int,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    onSave: (() -> Unit)? = null,
    onDownloadArea: (() -> Unit)? = null,
    placeName: String? = null,
    is24Hour: Boolean = use24Hour(),
) {
    val animate by rememberAnimationsEnabled()
    var collapsed by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val format = LocalAppSettings.current.coordinates
    val coordinates = stringResource(R.string.point_coordinates, formatLatitude(point.latitude, format), formatLongitude(point.longitude, format))

    val scroll = rememberScrollState()
    LaunchedEffect(placeName) { if (placeName != null) scroll.scrollTo(0) }

    Surface(
        modifier = modifier.fillMaxWidth().animateContentSize(if (animate) tween(250, easing = FastOutSlowInEasing) else snap()),
        color = MaterialTheme.colorScheme.surface,
        shape = shape,
    ) {
        Row(
            Modifier.navigationBarsPadding().padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                Modifier.weight(1f).padding(top = 12.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (collapsed) {
                    CollapsedLine(point.zone, now, is24Hour, locale)
                } else {
                    if (placeName != null) {
                        Text(placeName, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                    }
                    ExpandedContent(point.zone, point.sun, coordinates, now, deviceOffsetSeconds, is24Hour, locale)
                }
            }
            // Outside the scrolling text, so saving stays in view on a short screen.
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { collapsed = !collapsed }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron),
                        contentDescription = stringResource(if (collapsed) R.string.point_panel_expand else R.string.point_panel_collapse),
                        modifier = Modifier.rotate(if (collapsed) 180f else 0f),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val canSave = point.zone is PointZone.Land || point.zone is PointZone.Nautical || point.zone is PointZone.Overlapping
                if (onSave != null && canSave && !collapsed) {
                    FilledIconButton(onClick = onSave, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_tab_places), contentDescription = stringResource(R.string.point_save))
                    }
                }
                if (onDownloadArea != null && !collapsed) {
                    IconButton(onDownloadArea) {
                        Icon(
                            painterResource(R.drawable.ic_download),
                            stringResource(R.string.area_open),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsedLine(zone: PointZone, now: Instant, is24Hour: Boolean, locale: Locale) {
    val time = zone.single
    val emphasis = MaterialTheme.colorScheme.onSurface
    val text = when {
        time != null -> buildAnnotatedString {
            withStyle(SpanStyle(color = emphasis, fontWeight = FontWeight.SemiBold)) {
                append(formatLocalTime(now, time.offsetSeconds, is24Hour, locale))
            }
            append("  ")
            append(formatOffset(time.offsetSeconds))
            append("  ")
            append(if (zone is PointZone.Nautical) stringResource(R.string.point_nautical) else time.zone)
        }
        zone is PointZone.Overlapping -> buildAnnotatedString {
            append(pluralStringResource(R.plurals.point_overlapping_count, zone.candidates.size, zone.candidates.size))
        }
        zone is PointZone.Unresolved -> buildAnnotatedString { append(stringResource(R.string.point_unresolved)) }
        else -> buildAnnotatedString { append(stringResource(R.string.point_looking)) }
    }
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, maxLines = 2)
}

@Composable
private fun ExpandedContent(
    zone: PointZone,
    sun: SunToday?,
    coordinates: String,
    now: Instant,
    deviceOffsetSeconds: Int,
    is24Hour: Boolean,
    locale: Locale,
) {
    when (zone) {
        is PointZone.Land -> ZoneBlock(zone.time, null, now, deviceOffsetSeconds, is24Hour, locale, hero = true)
        is PointZone.Nautical ->
            ZoneBlock(zone.time, stringResource(R.string.point_nautical), now, deviceOffsetSeconds, is24Hour, locale, hero = true)
        is PointZone.Overlapping -> {
            Label(stringResource(R.string.point_overlapping))
            zone.candidates.forEach { ZoneBlock(it, null, now, deviceOffsetSeconds, is24Hour, locale, hero = false) }
        }
        PointZone.Unresolved -> Text(
            stringResource(R.string.point_unresolved),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
        PointZone.Looking -> {
            val looking = stringResource(R.string.point_looking)
            Text(
                "--:--",
                modifier = Modifier.semantics { contentDescription = looking },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.displayLarge,
            )
            Label(looking)
        }
    }
    Text(coordinates, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    if (sun != null) SunSection(sun, now, is24Hour, locale, Modifier.padding(top = 8.dp))
}

/** [zoneLabel] replaces the IANA name, which for a nautical zone has its sign inverted (`Etc/GMT-8` is UTC+8). */
@Composable
internal fun ZoneBlock(
    time: ZoneTime,
    zoneLabel: String?,
    now: Instant,
    deviceOffsetSeconds: Int,
    is24Hour: Boolean,
    locale: Locale,
    hero: Boolean,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            withSmallDayPeriod(formatLocalTime(now, time.offsetSeconds, is24Hour, locale)),
            color = onSurface,
            style = if (hero) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
        )
        Column {
            val offset = listOfNotNull(formatOffset(time.offsetSeconds), time.abbreviation).joinToString(" · ")
            Text(offset, color = onSurface, style = MaterialTheme.typography.titleMedium)
            Text(zoneLabel ?: time.zone, color = muted, style = MaterialTheme.typography.bodyMedium)
            if (time.isDst) Text(stringResource(R.string.point_dst), color = muted, style = MaterialTheme.typography.labelMedium)
        }
    }
    Text(formatDate(now, time.offsetSeconds, locale), color = onSurface, style = MaterialTheme.typography.titleMedium)
    Text(
        formatDifference(
            time.offsetSeconds,
            deviceOffsetSeconds,
            same = stringResource(R.string.point_difference_same),
            ahead = stringResource(R.string.point_difference_ahead),
            behind = stringResource(R.string.point_difference_behind),
        ),
        color = muted,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Label(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
}

/** Shrinks "AM"/"PM" so a 12-hour time is about as wide as a 24-hour one and the offset fits beside it. */
@Composable
fun withSmallDayPeriod(time: String) = buildAnnotatedString {
    val end = time.indexOfLast { it.isDigit() } + 1
    append(time.substring(0, end))
    withStyle(SpanStyle(fontSize = MaterialTheme.typography.titleLarge.fontSize)) { append(time.substring(end)) }
}
