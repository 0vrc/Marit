package com.maritime.app.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.licences.LicencesScreen
import com.maritime.app.ui.ScreenTitle
import com.maritime.app.ui.listWidth

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onOfflineAreas: () -> Unit,
    onDeleteEverything: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showingCredits by rememberSaveable { mutableStateOf(false) }
    var showingLicences by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    // The credits and the licences cover this page, so a screen reader must not reach it.
    Page(R.string.settings_title, R.string.settings_close, onClose, if (showingCredits || showingLicences) modifier.clearAndSetSemantics {} else modifier) {
        Section(R.string.settings_display)
        ChoiceRow(R.string.setting_theme, ThemeChoice.entries, settings.theme, { it.label }) { picked -> onChange { it.copy(theme = picked) } }
        ChoiceRow(R.string.setting_time, TimeFormat.entries, settings.timeFormat, { it.label }) { picked -> onChange { it.copy(timeFormat = picked) } }
        ChoiceRow(R.string.setting_coordinates, CoordinateFormat.entries, settings.coordinates, { it.label }) { picked ->
            onChange { it.copy(coordinates = picked) }
        }
        ChoiceRow(R.string.setting_speed, SpeedUnit.entries, settings.speedUnit, { it.label }) { picked -> onChange { it.copy(speedUnit = picked) } }
        Section(R.string.settings_map)
        Row(
            Modifier.fillMaxWidth()
                .toggleable(settings.onlineMap, role = Role.Switch) { on -> onChange { it.copy(onlineMap = on) } }
                .rowSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowText(stringResource(R.string.setting_online_map), stringResource(R.string.setting_online_map_detail), Modifier.weight(1f).padding(end = 16.dp))
            Switch(settings.onlineMap, onCheckedChange = null)
        }
        LinkRow(stringResource(R.string.areas_title), stringResource(R.string.areas_detail), onOfflineAreas)
        Section(R.string.settings_about)
        LinkRow(stringResource(R.string.credits_title), stringResource(R.string.credits_detail), { showingCredits = true })
        LinkRow(stringResource(R.string.licences_title), stringResource(R.string.licences_detail), { showingLicences = true })
        LinkRow(
            stringResource(R.string.delete_all),
            stringResource(R.string.delete_all_detail),
            { deleting = true },
            titleColor = MaterialTheme.colorScheme.error,
        )
    }

    if (showingCredits) CreditsScreen(onClose = { showingCredits = false })
    if (showingLicences) LicencesScreen(onClose = { showingLicences = false })
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_all_title)) },
            text = { Text(stringResource(R.string.delete_all_body)) },
            confirmButton = {
                TextButton({
                    deleting = false
                    onDeleteEverything()
                }) { Text(stringResource(R.string.delete_all_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.place_cancel)) } },
        )
    }
}

@Composable
private fun CreditsScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Page(R.string.credits_title, R.string.credits_close, onClose) {
        Credit(R.string.credits_navigation, R.string.credits_navigation_body)
        Credit(R.string.credits_map, R.string.credits_map_body)
        Credit(R.string.credits_places, R.string.credits_places_body)
        Credit(R.string.credits_zones, R.string.credits_zones_body)
        Credit(R.string.credits_type, R.string.credits_type_body)
    }
}

@Composable
private fun Page(@StringRes title: Int, @StringRes close: Int, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().listWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose, Modifier.padding(start = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(close))
                }
                ScreenTitle(title, Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { content() }
        }
    }
}

@Composable
private fun Section(@StringRes title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 4.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun Credit(@StringRes title: Int, @StringRes body: Int) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(body), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun <T> ChoiceRow(@StringRes title: Int, options: List<T>, chosen: T, label: (T) -> Int, onPick: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    LinkRow(stringResource(title), stringResource(label(chosen)), { open = true })
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(option == chosen, role = Role.RadioButton) {
                            onPick(option)
                            open = false
                        }.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(option == chosen, onClick = null)
                        Text(stringResource(label(option)), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.place_cancel)) } },
    )
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit, titleColor: Color = MaterialTheme.colorScheme.onSurface) {
    RowText(title, detail, Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).rowSize(), titleColor)
}

@Composable
private fun RowText(title: String, detail: String, modifier: Modifier, titleColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(title, color = titleColor, style = MaterialTheme.typography.bodyLarge)
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Modifier.rowSize() = heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp)
