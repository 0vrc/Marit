package com.maritime.app.regions

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.DetailCover
import java.text.NumberFormat
import java.util.Locale

/** How far in a saved area stays sharp. Each step adds about four times as many tiles per zoom. */
enum class RegionDetail(val maxZoom: Int, @StringRes val label: Int) {
    Coast(10, R.string.area_detail_coast),
    Harbour(12, R.string.area_detail_harbour),
    Full(MapProvider.MAX_ZOOM, R.string.area_detail_full),
}

/** The frame sits around the crosshair. The side margins keep it clear of the map's buttons. */
fun Density.areaFrameSize(map: Size): Size =
    Size((map.width - 144.dp.toPx()).coerceAtLeast(96.dp.toPx()), (map.height - 112.dp.toPx()).coerceAtLeast(96.dp.toPx()))

/** Darkens the map outside the area that would be saved. */
@Composable
fun AreaFrame(modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.onSurface
    val shade = MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
    Canvas(modifier) {
        val frame = areaFrameSize(size)
        val corner = Offset((size.width - frame.width) / 2, (size.height - frame.height) / 2)
        val area = Rect(corner, frame)
        clipRect(area.left, area.top, area.right, area.bottom, ClipOp.Difference) { drawRect(shade) }
        drawRect(line, corner, frame, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun AreaPanel(
    bounds: RegionBounds,
    detail: RegionDetail,
    onDetail: (RegionDetail) -> Unit,
    onCancel: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
) {
    val estimates = RegionDetail.entries.associateWith { estimateRegion(bounds, DetailCover.DETAIL_MIN_ZOOM..it.maxZoom) }
    val locale = LocalConfiguration.current.locales[0]

    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = shape) {
        Column(Modifier.navigationBarsPadding()) {
            // Always the full height: a panel that followed its text would resize the map, and so the area and the text again.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
                Text(
                    stringResource(R.string.area_title),
                    Modifier.padding(horizontal = 16.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    stringResource(R.string.area_help, number(MapProvider.MAX_TILES, locale), megabytes(MapProvider.MAX_BYTES, locale)),
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Column(Modifier.selectableGroup()) {
                    estimates.forEach { (option, estimate) -> DetailRow(option, estimate, option == detail, locale) { onDetail(option) } }
                }
            }
            // Outside the scrolling text, so both stay in view on a short screen.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onCancel, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.place_cancel)) }
                Button(
                    onClick = onDownload,
                    modifier = Modifier.heightIn(min = 48.dp),
                    enabled = estimates.getValue(detail).withinTileLimit,
                ) { Text(stringResource(R.string.area_download)) }
            }
        }
    }
}

@Composable
private fun DetailRow(option: RegionDetail, estimate: RegionEstimate, selected: Boolean, locale: Locale, onSelect: () -> Unit) {
    val tiles = pluralStringResource(R.plurals.area_tiles, estimate.tiles, number(estimate.tiles, locale))
    val size = stringResource(R.string.area_size, megabytes(estimate.lowBytes, locale), megabytes(estimate.highBytes, locale))
    val text = when {
        !estimate.withinTileLimit -> stringResource(R.string.area_too_large, tiles)
        estimate.mayReachSizeLimit -> stringResource(R.string.area_may_stop, tiles, size, megabytes(MapProvider.MAX_BYTES, locale))
        else -> stringResource(R.string.area_tiles_and_size, tiles, size)
    }
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column {
            Text(stringResource(option.label), style = MaterialTheme.typography.bodyLarge)
            Text(
                text,
                color = if (estimate.withinTileLimit) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun number(value: Int, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(value)

/** One decimal below 10 MB, where it makes a difference. */
internal fun megabytes(bytes: Long, locale: Locale): String {
    val value = bytes / 1_000_000.0
    return NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = if (value < 9.95) 1 else 0 }.format(value)
}
