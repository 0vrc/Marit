package com.maritime.app.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.maritime.app.R
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Which overlays the map draws. */
data class MapLayers(val night: Boolean = true, val zoneBorders: Boolean = false)

interface MapLayersStore {
    val value: Flow<MapLayers>
    suspend fun set(value: MapLayers)
}

class DataStoreMapLayers(private val store: DataStore<Preferences>) : MapLayersStore {
    override val value: Flow<MapLayers> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            val default = MapLayers()
            MapLayers(night = prefs[NIGHT] ?: default.night, zoneBorders = prefs[ZONE_BORDERS] ?: default.zoneBorders)
        }

    override suspend fun set(value: MapLayers) {
        store.edit {
            it[NIGHT] = value.night
            it[ZONE_BORDERS] = value.zoneBorders
        }
    }

    private companion object {
        val NIGHT = booleanPreferencesKey("layer_night")
        val ZONE_BORDERS = booleanPreferencesKey("layer_zone_borders")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(layers: MapLayers, onChange: (MapLayers) -> Unit, onOfflineAreas: () -> Unit, onSettings: () -> Unit, onDismiss: () -> Unit) {
    // Half open, its last rows would lie under the navigation buttons of a short phone.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { LayersContent(layers, onChange, onOfflineAreas, onSettings) }
}

@Composable
fun LayersContent(layers: MapLayers, onChange: (MapLayers) -> Unit, onOfflineAreas: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text(
            stringResource(R.string.map_layers),
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        LayerRow(stringResource(R.string.layer_night), stringResource(R.string.layer_night_detail), layers.night) {
            onChange(layers.copy(night = it))
        }
        LayerRow(stringResource(R.string.layer_zone_borders), stringResource(R.string.layer_zone_borders_detail), layers.zoneBorders) {
            onChange(layers.copy(zoneBorders = it))
        }
        LinkRow(stringResource(R.string.areas_title), stringResource(R.string.areas_detail), onOfflineAreas)
        LinkRow(stringResource(R.string.settings_title), stringResource(R.string.settings_detail), onSettings)
    }
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LayerRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}
