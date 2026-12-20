package com.maritime.app.search

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.formatLatitude
import com.maritime.app.map.formatLongitude
import com.maritime.app.places.SavedPlace
import com.maritime.app.settings.CoordinateFormat
import com.maritime.app.settings.LocalAppSettings
import java.util.Locale

/** [name] is null for typed coordinates. */
data class SearchPick(val name: String?, val latitude: Double, val longitude: Double, val isCountry: Boolean = false)

private const val MAX_QUERY_LENGTH = 100

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQuery: (String) -> Unit,
    onPick: (SearchPick) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onClearRecent: () -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(text) { onQuery(text) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        // A line of results stays readable on a tablet.
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_QUERY_LENGTH) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp).focusRequester(focus),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = {
                    IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.search_close)) }
                },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton({ text = "" }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_clear)) }
                    }
                },
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            val format = LocalAppSettings.current.coordinates
            when (state) {
                is SearchUiState.Idle -> Help(stringResource(R.string.search_idle)) { Recent(state.recent, format, onPick, onClearRecent) }
                SearchUiState.UnclearCoordinates -> Help(stringResource(R.string.search_unclear_coordinates))
                is SearchUiState.Coordinates -> ResultRow(
                    icon = R.drawable.ic_tab_position,
                    title = stringResource(R.string.point_coordinates, formatLatitude(state.latitude, format), formatLongitude(state.longitude, format)),
                    detail = stringResource(R.string.search_go_to_coordinates),
                    onClick = { onPick(SearchPick(null, state.latitude, state.longitude)) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                is SearchUiState.Results -> Results(state, onPick)
            }
        }
        }
    }
}

@Composable
private fun Results(results: SearchUiState.Results, onPick: (SearchPick) -> Unit) {
    if (results.saved.isEmpty() && results.places.isNullOrEmpty()) {
        if (results.places == null) Message(stringResource(R.string.search_data_missing)) else Help(stringResource(R.string.search_no_match))
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val list = rememberLazyListState()
    // A new query starts at its best match, not at the old scroll position.
    LaunchedEffect(results) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
        items(results.saved) { place ->
            ResultRow(R.drawable.ic_tab_places, place.name, stringResource(R.string.search_saved_place), {
                onPick(SearchPick(place.name, place.latitude, place.longitude))
            })
        }
        items(results.places.orEmpty()) { place ->
            ResultRow(
                icon = when (place.kind) {
                    PlaceKind.Country -> R.drawable.ic_tab_map
                    PlaceKind.Settlement -> R.drawable.ic_place
                    PlaceKind.Port -> R.drawable.ic_anchor
                },
                title = place.name,
                detail = place.detail(stringResource(R.string.search_country), stringResource(R.string.search_port), locale),
                onClick = { onPick(SearchPick(place.name, place.latitude, place.longitude, place.kind == PlaceKind.Country)) },
            )
        }
        if (results.places == null) item { Message(stringResource(R.string.search_data_missing)) }
    }
}

/** `Port · Philippines`, or `Central Visayas, Philippines`. A region named like its place is left out. */
internal fun IndexedPlace.detail(countryLabel: String, portLabel: String, locale: Locale): String {
    if (kind == PlaceKind.Country) return countryLabel
    val countryName = Locale.Builder().setRegion(country).build().getDisplayCountry(locale)
    val where = listOf(region, countryName).filter { it.isNotEmpty() && it != name }.joinToString(", ")
    return if (kind == PlaceKind.Port) "$portLabel · $countryName" else where
}

@Composable
private fun ResultRow(@DrawableRes icon: Int, title: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotEmpty()) {
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Help(message: String, recent: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        recent()
        Message(message)
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.search_example_degrees, R.string.search_example_minutes, R.string.search_example_seconds).forEach {
                Text(stringResource(it), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Recent(recent: List<SearchPick>, format: CoordinateFormat, onPick: (SearchPick) -> Unit, onClear: () -> Unit) {
    if (recent.isEmpty()) return
    Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.search_recent),
            Modifier.weight(1f).semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClear, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.search_recent_clear)) }
    }
    Column(Modifier.padding(horizontal = 12.dp)) {
        recent.forEach { pick ->
            val point = stringResource(R.string.point_coordinates, formatLatitude(pick.latitude, format), formatLongitude(pick.longitude, format))
            ResultRow(R.drawable.ic_search, pick.name ?: point, if (pick.name == null) stringResource(R.string.search_go_to_coordinates) else point, { onPick(pick) })
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 24.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}
