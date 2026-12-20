package com.maritime.app.places

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.ZoneTime
import com.maritime.app.map.formatDifference
import com.maritime.app.map.formatLocalTime
import com.maritime.app.map.formatOffset
import com.maritime.app.map.withSmallDayPeriod
import com.maritime.app.settings.use24Hour
import com.maritime.app.ui.ScreenTitle
import com.maritime.app.ui.listWidth
import com.maritime.app.ui.theme.mapColors
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Every zone on the same 24 real hours. One slider moves the time of all rows. */
@Composable
fun CompareScreen(
    state: CompareUiState?,
    now: Instant,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = use24Hour(),
) {
    BackHandler(onBack = onClose)
    // Null follows the clock.
    var pickedSeconds by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(modifier.listWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose, Modifier.padding(start = 8.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.compare_close))
            }
            ScreenTitle(R.string.compare_title, Modifier.weight(1f))
        }
        if (state == null) return@Column
        val locale = LocalConfiguration.current.locales[0]
        val picked = pickedSeconds?.let(Instant::ofEpochSecond)?.takeIf { it >= state.start }
        val selected = picked ?: now
        val pick = { quarter: Int -> pickedSeconds = state.quarter(quarter.coerceIn(0, COMPARE_QUARTERS)).epochSecond }
        val deviceOffset = state.rows.first().at(selected).offsetSeconds

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = SIDE, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(state.rows) { row -> ZoneRow(state, row, selected, deviceOffset, is24Hour, locale, pick) }
            item {
                Text(
                    stringResource(R.string.compare_legend, hourLabel(6, is24Hour, locale), hourLabel(18, is24Hour, locale)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        TimePicker(
            state, selected, now, deviceOffset, isNow = picked == null, is24Hour, locale, onPick = pick, onNow = { pickedSeconds = null },
        )
    }
}

@Composable
private fun TimePicker(
    state: CompareUiState,
    selected: Instant,
    now: Instant,
    deviceOffset: Int,
    isNow: Boolean,
    is24Hour: Boolean,
    locale: Locale,
    onPick: (Int) -> Unit,
    onNow: () -> Unit,
) {
    val label = stringResource(R.string.compare_slider)
    val time = formatLocalTime(selected, deviceOffset, is24Hour, locale)
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = SIDE, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isNow) stringResource(R.string.compare_now) else formatDifference(
                        Duration.between(now, selected).seconds.toInt(),
                        0,
                        same = stringResource(R.string.compare_now),
                        ahead = stringResource(R.string.compare_later),
                        behind = stringResource(R.string.compare_earlier),
                    ),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onNow, enabled = !isNow) { Text(stringResource(R.string.compare_back_to_now)) }
            }
            Slider(
                value = state.fraction(selected) * COMPARE_QUARTERS,
                onValueChange = { onPick(it.roundToInt()) },
                modifier = Modifier.semantics {
                    contentDescription = label
                    stateDescription = time
                },
                valueRange = 0f..COMPARE_QUARTERS.toFloat(),
                steps = COMPARE_QUARTERS - 1,
                colors = SliderDefaults.colors(
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            )
        }
    }
}

@Composable
private fun ZoneRow(
    state: CompareUiState,
    row: CompareRow,
    selected: Instant,
    deviceOffset: Int,
    is24Hour: Boolean,
    locale: Locale,
    onPick: (Int) -> Unit,
) {
    val zone = row.at(selected)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
            Column(Modifier.padding(end = 12.dp)) {
                Text(
                    when (val label = row.label) {
                        CompareLabel.Device -> stringResource(R.string.compare_this_device)
                        CompareLabel.Utc -> stringResource(R.string.position_utc)
                        is CompareLabel.Place -> label.name
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (row.label != CompareLabel.Utc) Text(zoneLine(zone), color = muted, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val relation = dayRelation(selected, zone.offsetSeconds, deviceOffset)
                if (relation != DayRelation.Same) DayBadge(relation)
                Text(
                    withSmallDayPeriod(formatLocalTime(selected, zone.offsetSeconds, is24Hour, locale)),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
        }
        if (row.zones.size > 1) Text(stringResource(R.string.compare_clocks_change), color = muted, style = MaterialTheme.typography.bodySmall)
        if (!row.hasData) {
            Text(
                stringResource(R.string.place_no_zone_data),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Bar(state, row, selected, is24Hour, locale, onPick)
    }
}

@Composable
private fun zoneLine(zone: ZoneTime): String =
    "${formatOffset(zone.offsetSeconds)} · ${if (isNauticalZone(zone.zone)) stringResource(R.string.point_nautical) else zone.zone}"

@Composable
private fun Bar(state: CompareUiState, row: CompareRow, selected: Instant, is24Hour: Boolean, locale: Locale, onPick: (Int) -> Unit) {
    val marks = remember(state, row) { state.hourMarks(row) }
    val parts = remember(state, row) { state.dayParts(row) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val day = MaterialTheme.mapColors.twilight
    val night = MaterialTheme.colorScheme.surfaceVariant
    val markColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cursor = MaterialTheme.colorScheme.primary
    val quarter = (state.fraction(selected) * COMPARE_QUARTERS).toInt().coerceAtMost(COMPARE_QUARTERS - 1)
    val inDay = parts.firstOrNull { quarter in it.from until it.to }?.isDay
    val dayWord = stringResource(R.string.compare_bar_day)
    val nightWord = stringResource(R.string.compare_bar_night)
    val latestPick by rememberUpdatedState(onPick)
    val labelHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() }

    Canvas(
        Modifier.fillMaxWidth().semantics { stateDescription = if (inDay == true) dayWord else nightWord }.height((BAR + labelHeight).coerceAtLeast(48.dp)).clip(MaterialTheme.shapes.extraSmall)
            .pointerInput(Unit) { detectTapGestures { latestPick((it.x / size.width * COMPARE_QUARTERS).roundToInt()) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ -> latestPick((change.position.x / size.width * COMPARE_QUARTERS).roundToInt()) }
            },
    ) {
        val bar = BAR.toPx()
        fun x(quarter: Int) = size.width * quarter / COMPARE_QUARTERS
        parts.forEach { drawRect(if (it.isDay) day else night, Offset(x(it.from), 0f), Size(x(it.to) - x(it.from), bar)) }
        marks.forEach { mark ->
            val at = Offset(x(mark.quarter), 0f)
            drawLine(markColor, at, at.copy(y = bar + labelHeight.toPx() / 2), 1.dp.toPx())
            val text = measurer.measure(markLabel(mark.at, row.at(mark.at).offsetSeconds, is24Hour, locale), labelStyle, maxLines = 1)
            val left = at.x + 4.dp.toPx()
            if (left + text.size.width <= size.width) drawText(text, topLeft = Offset(left, bar))
        }
        val at = (size.width * state.fraction(selected)).coerceIn(1.5.dp.toPx(), size.width - 1.5.dp.toPx())
        drawLine(cursor, Offset(at, 0f), Offset(at, bar), 3.dp.toPx(), StrokeCap.Butt)
    }
}

/** The weekday at midnight, where a new day starts, and the hour elsewhere. */
private fun markLabel(at: Instant, offsetSeconds: Int, is24Hour: Boolean, locale: Locale): String {
    val local = at.atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds))
    return if (local.hour == 0) DateTimeFormatter.ofPattern("EEE", locale).format(local) else hourLabel(local.hour, is24Hour, locale)
}

private fun hourLabel(hour: Int, is24Hour: Boolean, locale: Locale): String =
    formatLocalTime(Instant.EPOCH, hour * 3_600, is24Hour, locale).let { if (is24Hour) it else it.replace(":00", "") }

private val SIDE = 16.dp
private val BAR = 28.dp
