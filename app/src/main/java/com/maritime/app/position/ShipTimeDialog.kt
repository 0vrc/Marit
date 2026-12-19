package com.maritime.app.position

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.formatOffset
import java.time.ZoneId
import kotlinx.coroutines.launch

private val selectableZones: List<String> by lazy {
    ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }.sorted()
}

/** Picks a fixed offset or a zone for the ship's time. [startOffset] is where the stepper begins when nothing is set. */
@Composable
fun ShipTimeDialog(
    current: OperationalTime,
    startOffset: Int,
    onSet: suspend (OperationalTime) -> Boolean,
    onDismiss: () -> Unit,
) {
    var zoneMode by rememberSaveable { mutableStateOf(current is OperationalTime.Zone) }
    var offset by rememberSaveable {
        mutableIntStateOf(
            ((current as? OperationalTime.FixedOffset)?.seconds ?: startOffset)
                .coerceIn(MIN_FIXED_OFFSET_SECONDS, MAX_FIXED_OFFSET_SECONDS) / OFFSET_STEP_SECONDS * OFFSET_STEP_SECONDS,
        )
    }
    var query by rememberSaveable { mutableStateOf("") }
    var zone by rememberSaveable { mutableStateOf((current as? OperationalTime.Zone)?.id) }
    var rejected by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    fun submit(value: OperationalTime) {
        scope.launch {
            if (onSet(value)) onDismiss() else rejected = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.ship_dialog_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip(R.string.ship_mode_fixed, selected = !zoneMode) { zoneMode = false }
                    ModeChip(R.string.ship_mode_zone, selected = zoneMode) { zoneMode = true }
                }
                if (zoneMode) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.ship_zone_search)) },
                        singleLine = true,
                    )
                    val matches = remember(query) { selectableZones.filter { it.contains(query.trim(), ignoreCase = true) } }
                    if (matches.isEmpty()) {
                        Text(stringResource(R.string.ship_zone_none), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().height(ZONE_LIST_HEIGHT)) {
                            items(matches, key = { it }) { id ->
                                val selected = id == zone
                                Row(
                                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                        .clickable { zone = id; rejected = false }
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        id,
                                        Modifier.weight(1f),
                                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurface)
                                }
                            }
                        }
                    }
                    if (rejected) Text(stringResource(R.string.ship_zone_rejected), color = colors.error, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton({ offset = (offset - OFFSET_STEP_SECONDS).coerceAtLeast(MIN_FIXED_OFFSET_SECONDS) }, Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.ship_offset_earlier))
                        }
                        Text(formatOffset(offset), color = colors.onSurface, style = MaterialTheme.typography.headlineMedium)
                        IconButton({ offset = (offset + OFFSET_STEP_SECONDS).coerceAtMost(MAX_FIXED_OFFSET_SECONDS) }, Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.ship_offset_later))
                        }
                    }
                }
                if (current != OperationalTime.NotSet) {
                    TextButton({ submit(OperationalTime.NotSet) }, Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Text(stringResource(R.string.ship_clear))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submit(if (zoneMode) OperationalTime.Zone(zone.orEmpty()) else OperationalTime.FixedOffset(offset)) },
                enabled = !zoneMode || zone != null,
            ) { Text(stringResource(R.string.place_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.place_cancel)) } },
    )
}

@Composable
private fun ModeChip(label: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.surfaceVariant,
            selectedLabelColor = colors.onSurface,
            selectedLeadingIconColor = colors.onSurface,
            labelColor = colors.onSurfaceVariant,
        ),
    )
}

private val ZONE_LIST_HEIGHT = 240.dp
