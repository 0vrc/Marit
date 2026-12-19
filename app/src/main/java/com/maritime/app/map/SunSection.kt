package com.maritime.app.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.ui.theme.mapColors
import com.maritime.engine.HorizonDay
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.launch

/** Today's daylight at the point: the bar, sunrise and sunset, and on request solar noon and the three twilights. */
@Composable
fun SunSection(sun: SunToday, now: Instant, is24Hour: Boolean, locale: Locale, modifier: Modifier = Modifier) {
    var details by rememberSaveable { mutableStateOf(false) }
    val intoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val spans = remember(sun) { sun.day.spans() }
    val time = { unixSeconds: Long ->
        // Almanacs round to the nearest minute, and formatLocalTime drops the seconds.
        val rounded = Instant.ofEpochSecond(unixSeconds + 30)
        formatLocalTime(rounded, sun.zones.inForceAt(Instant.ofEpochSecond(unixSeconds)).offsetSeconds, is24Hour, locale)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DaylightBar(sun, spans, now)
        when (val horizon = sun.day.sunriseSunset) {
            HorizonDay.AlwaysAbove -> PolarText(R.string.sun_polar_day, R.string.sun_polar_day_detail)
            HorizonDay.AlwaysBelow -> PolarText(R.string.sun_polar_night, R.string.sun_polar_night_detail)
            is HorizonDay.Crosses -> {
                val minutes = (spans.daylightSeconds() + 30) / 60
                FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Fact(stringResource(R.string.sun_sunrise), times(horizon.risesUnixSeconds, time))
                    Fact(stringResource(R.string.sun_sunset), times(horizon.setsUnixSeconds, time))
                    Fact(stringResource(R.string.sun_day_length), stringResource(R.string.sun_duration, minutes / 60, minutes % 60))
                }
            }
        }
        // No side padding, so the label lines up with the text above it.
        TextButton(
            onClick = {
                details = !details
                if (details) {
                    scope.launch {
                        // The list has no size until the next frame.
                        withFrameNanos {}
                        withFrameNanos {}
                        intoView.bringIntoView()
                    }
                }
            },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(stringResource(if (details) R.string.sun_details_hide else R.string.sun_details_show))
        }
        if (details) Details(sun, time, Modifier.bringIntoViewRequester(intoView))
    }
}

@Composable
private fun DaylightBar(sun: SunToday, spans: List<SunSpan>, now: Instant) {
    val colors = MaterialTheme.mapColors
    val marker = MaterialTheme.colorScheme.onSurface
    val markerEdge = MaterialTheme.colorScheme.surface
    Canvas(Modifier.fillMaxWidth().height(20.dp).clip(MaterialTheme.shapes.extraSmall)) {
        val start = sun.day.startUnixSeconds
        val length = (sun.day.endUnixSeconds - start).toFloat()
        fun x(unixSeconds: Long) = size.width * ((unixSeconds - start) / length)
        spans.forEach {
            val color = when (it.phase) {
                SunPhase.Day -> colors.day
                SunPhase.Twilight -> colors.twilight
                SunPhase.Night -> colors.night
            }
            drawRect(color, Offset(x(it.from), 0f), Size(x(it.to) - x(it.from), size.height))
        }
        val at = x(now.epochSecond).coerceIn(3.5.dp.toPx(), size.width - 3.5.dp.toPx())
        // The edge keeps the marker visible on the light part of the bar.
        drawLine(markerEdge, Offset(at, 0f), Offset(at, size.height), 7.dp.toPx())
        drawLine(marker, Offset(at, 0f), Offset(at, size.height), 3.dp.toPx())
    }
}

@Composable
private fun PolarText(title: Int, detail: Int) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(stringResource(title), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(detail), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    }
}

/** Near the polar circles a day can have two sunsets, or none. */
@Composable
private fun times(unixSeconds: List<Long>, format: (Long) -> String): String =
    if (unixSeconds.isEmpty()) stringResource(R.string.sun_none_today) else unixSeconds.joinToString { format(it) }

@Composable
private fun Details(sun: SunToday, time: (Long) -> String, modifier: Modifier = Modifier) {
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailRow(stringResource(R.string.sun_solar_noon), times(sun.day.solarNoonsUnixSeconds, time))
        // In polar day the sun never sets, so there is no twilight to list.
        if (sun.day.sunriseSunset != HorizonDay.AlwaysAbove) {
            DetailRow("", stringResource(R.string.sun_starts), stringResource(R.string.sun_ends))
            TwilightRow(R.string.sun_civil, sun.day.civil, time)
            TwilightRow(R.string.sun_nautical, sun.day.nautical, time)
            TwilightRow(R.string.sun_astronomical, sun.day.astronomical, time)
        }
    }
}

@Composable
private fun TwilightRow(name: Int, horizon: HorizonDay, time: (Long) -> String) = when (horizon) {
    HorizonDay.AlwaysAbove -> DetailRow(stringResource(name), stringResource(R.string.sun_lasts_all_day))
    HorizonDay.AlwaysBelow -> DetailRow(stringResource(name), stringResource(R.string.sun_none_today))
    is HorizonDay.Crosses ->
        DetailRow(stringResource(name), times(horizon.risesUnixSeconds, time), times(horizon.setsUnixSeconds, time))
}

@Composable
private fun DetailRow(label: String, vararg values: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1.4f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        values.forEach {
            Text(
                it,
                Modifier.weight(2f / values.size),
                color = if (label.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                style = if (label.isEmpty()) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.End,
            )
        }
    }
}
