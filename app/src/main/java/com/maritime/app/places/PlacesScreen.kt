package com.maritime.app.places

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.formatDifference
import com.maritime.app.map.formatLocalTime
import com.maritime.app.map.formatOffset
import com.maritime.app.map.withSmallDayPeriod
import com.maritime.app.settings.use24Hour
import com.maritime.app.ui.ScreenTitle
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** What a row can ask for. Kept together so the screen takes one callback object, not six lambdas. */
data class PlaceActions(
    val onShowOnMap: (SavedPlace) -> Unit,
    val onEdit: (SavedPlace) -> Unit,
    val onMove: (id: Long, up: Boolean) -> Unit,
    val onDelete: (SavedPlace) -> Unit,
)

@Composable
fun PlacesScreen(
    state: PlacesUiState,
    now: Instant,
    deviceOffsetSeconds: Int,
    actions: PlaceActions,
    onAddPlace: () -> Unit,
    modifier: Modifier = Modifier,
    onCompare: () -> Unit = {},
    onSettings: () -> Unit = {},
    is24Hour: Boolean = use24Hour(),
) {
    Column(modifier.listWidth()) {
        if (state != PlacesUiState.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle(R.string.tab_places, Modifier.weight(1f))
                if (state is PlacesUiState.Content) {
                    IconButton(onCompare) {
                        Icon(painterResource(R.drawable.ic_compare), stringResource(R.string.compare_title))
                    }
                    IconButton(onAddPlace) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.places_add))
                    }
                }
                IconButton(onSettings, Modifier.padding(end = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
                }
            }
        }
        when (state) {
            PlacesUiState.Loading -> LoadingState(Modifier.weight(1f))
            PlacesUiState.Empty -> EmptyState(onAddPlace, Modifier.weight(1f))
            is PlacesUiState.Content -> {
                val locale = LocalConfiguration.current.locales[0]
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.sections.forEach { section ->
                        if (section.name != null) {
                            item(key = "header-${section.groupId}") {
                                Text(
                                    section.name,
                                    Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                        items(section.rows, key = { it.place.id }) { row ->
                            PlaceCard(row, now, deviceOffsetSeconds, is24Hour, locale, actions)
                        }
                    }
                }
            }
        }
    }
}

/** Local data loads in milliseconds, so a spinner only appears if it takes longer than that. */
@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_DELAY_MS)
        slow = true
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (slow) CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(onAddPlace: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.places_empty),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Button(onAddPlace, Modifier.padding(top = 4.dp)) { Text(stringResource(R.string.places_add)) }
    }
}

@Composable
private fun PlaceCard(
    row: PlaceRow,
    now: Instant,
    deviceOffsetSeconds: Int,
    is24Hour: Boolean,
    locale: Locale,
    actions: PlaceActions,
    modifier: Modifier = Modifier,
) {
    val place = row.place
    val moveUp = stringResource(R.string.place_move_up)
    val moveDown = stringResource(R.string.place_move_down)
    val zone = row.zone
    val offsetSeconds = zone?.offsetSeconds ?: 0
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val nautical = isNauticalZone(place.zoneId)
    val relation = dayRelation(now, offsetSeconds, deviceOffsetSeconds)
    // Beside each other the time column would squeeze the text, so large type stacks them.
    val stacked = LocalDensity.current.fontScale > STACK_FONT_SCALE

    val name = @Composable { Text(place.name, color = onSurface, style = MaterialTheme.typography.titleMedium) }
    val time = @Composable {
        Text(
            withSmallDayPeriod(formatLocalTime(now, offsetSeconds, is24Hour, locale)),
            color = onSurface,
            style = MaterialTheme.typography.headlineMedium,
        )
    }
    val date = @Composable {
        val dateText = @Composable { Text(shortDate(now, offsetSeconds, locale), color = muted, style = MaterialTheme.typography.bodySmall) }
        val badge = @Composable { if (relation != DayRelation.Same) DayBadge(relation) }
        if (stacked) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                dateText()
                badge()
            }
        } else {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                dateText()
                badge()
            }
        }
    }
    val details = @Composable {
        val zoneLine = listOfNotNull(
            formatOffset(offsetSeconds),
            zone?.abbreviation?.takeUnless { nautical },
            if (nautical) stringResource(R.string.point_nautical) else place.zoneId,
        ).joinToString(" · ")
        Text(zoneLine, color = muted, style = MaterialTheme.typography.bodySmall)
        Text(
            formatDifference(
                offsetSeconds,
                deviceOffsetSeconds,
                same = stringResource(R.string.place_difference_same),
                ahead = stringResource(R.string.place_difference_ahead),
                behind = stringResource(R.string.place_difference_behind),
            ),
            color = muted,
            style = MaterialTheme.typography.bodySmall,
        )
        if (zone?.isDst == true) {
            Text(stringResource(R.string.point_dst), color = muted, style = MaterialTheme.typography.bodySmall)
        }
        if (zone == null) {
            Text(
                stringResource(R.string.place_no_zone_data),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }

    Surface(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            customActions = buildList {
                if (row.canMoveUp) add(CustomAccessibilityAction(moveUp) { actions.onMove(place.id, true); true })
                if (row.canMoveDown) add(CustomAccessibilityAction(moveDown) { actions.onMove(place.id, false); true })
            }
        },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 10.dp)) {
            if (stacked) {
                Column(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    name()
                    time()
                    date()
                    details()
                }
            } else {
                Column(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    name()
                    details()
                }
                Column(Modifier.padding(top = 4.dp, start = 8.dp), horizontalAlignment = Alignment.End) {
                    time()
                    date()
                }
            }
            RowMenu(row, actions)
        }
    }
}

/** A word, not only a colour, so the other day is clear to everyone. */
@Composable
internal fun DayBadge(relation: DayRelation) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(
            stringResource(if (relation == DayRelation.Tomorrow) R.string.place_tomorrow else R.string.place_yesterday),
            Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun RowMenu(row: PlaceRow, actions: PlaceActions) {
    var open by remember { mutableStateOf(false) }
    val place = row.place
    Box {
        IconButton(onClick = { open = true }, Modifier.size(48.dp)) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                stringResource(R.string.place_actions, place.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = MaterialTheme.colorScheme.surfaceVariant) {
            MenuItem(R.string.place_show_on_map) { open = false; actions.onShowOnMap(place) }
            MenuItem(R.string.place_edit) { open = false; actions.onEdit(place) }
            MenuItem(R.string.place_move_up, row.canMoveUp) { open = false; actions.onMove(place.id, true) }
            MenuItem(R.string.place_move_down, row.canMoveDown) { open = false; actions.onMove(place.id, false) }
            MenuItem(R.string.place_delete) { open = false; actions.onDelete(place) }
        }
    }
}

@Composable
private fun MenuItem(label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = onClick, enabled = enabled)
}

/** Weekday and date in the order the locale uses, such as `Thu, Dec 17`. */
private fun shortDate(instant: Instant, offsetSeconds: Int, locale: Locale): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
        .format(instant.atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds)))

/** Lines of text and cards stop growing here, so a tablet or a landscape phone does not stretch them across the window. */
internal fun Modifier.listWidth(): Modifier = fillMaxSize().wrapContentWidth().widthIn(max = 640.dp).fillMaxSize()

private const val SPINNER_DELAY_MS = 400L
private const val STACK_FONT_SCALE = 1.3f
