package com.maritime.app.regions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.semantics.semantics
import com.maritime.app.places.listWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.ui.ScreenTitle
import java.util.Locale

data class AreaActions(
    val onPause: (String) -> Unit,
    val onResume: (String) -> Unit,
    val onDelete: (String) -> Unit,
    val onShowOnMap: (OfflineArea) -> Unit,
    val onChooseArea: () -> Unit,
    val onClearCache: () -> Unit,
    val onTurnOnMap: () -> Unit,
)

/** [areas] is null until they have been read, and [cacheBytes] until it has been measured. */
@Composable
fun OfflineAreasScreen(
    areas: List<OfflineArea>?,
    cacheBytes: Long?,
    online: Boolean,
    onlineMap: Boolean,
    actions: AreaActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    BackHandler(onBack = onClose)

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().listWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose, Modifier.padding(start = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.areas_close))
                }
                ScreenTitle(R.string.areas_title, Modifier.weight(1f))
                if (!areas.isNullOrEmpty()) {
                    IconButton(actions.onChooseArea, Modifier.padding(end = 8.dp)) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.area_open))
                    }
                }
            }
            if (!onlineMap) {
                Row(Modifier.padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.areas_map_off), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(actions.onTurnOnMap) { Text(stringResource(R.string.areas_turn_on)) }
                }
            }
            if (areas?.isEmpty() == true) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.areas_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Button(actions.onChooseArea) { Text(stringResource(R.string.areas_choose)) }
                }
            }
            if (!areas.isNullOrEmpty()) LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(areas.orEmpty(), key = { it.id }) { area -> AreaCard(area, online || !onlineMap, locale, actions, onDelete = { deleting = area.id }) }
            }
            if (areas != null && cacheBytes != null) {
                Storage(areas.sumOf { it.bytes }, cacheBytes, locale, onClear = { clearing = true })
            }
        }
    }

    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text(stringResource(R.string.storage_clear_title)) },
            text = { Text(stringResource(R.string.storage_clear_body)) },
            confirmButton = {
                TextButton({
                    clearing = false
                    actions.onClearCache()
                }) { Text(stringResource(R.string.storage_clear)) }
            },
            dismissButton = { TextButton({ clearing = false }) { Text(stringResource(R.string.place_cancel)) } },
        )
    }

    areas?.firstOrNull { it.id == deleting }?.let { area ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.area_delete_title, area.name)) },
            text = { Text(stringResource(R.string.area_delete_body)) },
            confirmButton = {
                TextButton({
                    deleting = null
                    actions.onDelete(area.id)
                }) { Text(stringResource(R.string.place_delete)) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.place_cancel)) } },
        )
    }
}

/** The two sizes are named apart, because only the second can be cleared without losing an area. */
@Composable
private fun Storage(areaBytes: Long, cacheBytes: Long, locale: Locale, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.storage_total, megabytes(areaBytes + cacheBytes, locale)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(R.string.storage_parts, megabytes(areaBytes, locale), megabytes(cacheBytes, locale)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(onClear) { Text(stringResource(R.string.storage_clear)) }
    }
}

@Composable
private fun AreaCard(area: OfflineArea, online: Boolean, locale: Locale, actions: AreaActions, onDelete: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val size = stringResource(R.string.area_megabytes, megabytes(area.bytes, locale))
    val progress = stringResource(R.string.area_progress, area.tiles, area.totalTiles, size)
    Surface(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(area.name, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(area.detail.label), color = muted, style = MaterialTheme.typography.bodyMedium)
            if (area.status != AreaStatus.Complete) {
                LinearProgressIndicator(
                    progress = { area.tiles / area.totalTiles.toFloat() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            Text(
                when (area.status) {
                    AreaStatus.Complete -> stringResource(R.string.area_complete, size)
                    AreaStatus.Downloading -> progress
                    else -> stringResource(R.string.area_paused, progress)
                },
                color = muted,
                style = MaterialTheme.typography.bodyMedium,
            )
            val problem = when {
                area.status == AreaStatus.SizeLimit -> stringResource(R.string.area_stopped_size, megabytes(MapProvider.MAX_BYTES, locale))
                area.status == AreaStatus.StorageFull ->
                    stringResource(R.string.area_stopped_storage, megabytes(MapLibreAreas.SPARE_BYTES, locale))
                area.status == AreaStatus.ProviderError -> stringResource(R.string.area_stopped_provider)
                area.status == AreaStatus.Downloading && !online -> stringResource(R.string.area_waiting)
                else -> null
            }
            if (problem != null) {
                Text(problem, color = if (area.status == AreaStatus.Downloading) muted else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (area.status) {
                    AreaStatus.Downloading -> TextButton({ actions.onPause(area.id) }) { Text(stringResource(R.string.area_pause)) }
                    AreaStatus.Paused, AreaStatus.StorageFull, AreaStatus.ProviderError ->
                        TextButton({ actions.onResume(area.id) }) { Text(stringResource(R.string.area_resume)) }
                    AreaStatus.Complete, AreaStatus.SizeLimit -> Unit
                }
                TextButton({ actions.onShowOnMap(area) }) { Text(stringResource(R.string.place_show_on_map)) }
                TextButton(onDelete) { Text(stringResource(R.string.place_delete)) }
            }
        }
    }
}
