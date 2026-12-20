package com.maritime.app.shell

import android.app.ActivityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.MapScreen
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maritime.app.map.CameraCommand
import com.maritime.app.map.MapViewModel
import com.maritime.app.map.isOnline
import com.maritime.app.map.rememberNow
import com.maritime.app.regions.AreaActions
import com.maritime.app.regions.AreaEvent
import com.maritime.app.regions.OfflineAreasScreen
import com.maritime.app.regions.OfflineAreasViewModel
import com.maritime.app.regions.megabytes
import com.maritime.app.places.CompareScreen
import com.maritime.app.places.EditPlaceDialog
import com.maritime.app.places.PlaceActions
import com.maritime.app.places.PlaceDraft
import com.maritime.app.places.PlaceGroup
import com.maritime.app.places.PlacesEvent
import com.maritime.app.places.PlacesScreen
import com.maritime.app.places.PlacesViewModel
import com.maritime.app.places.SavedPlace
import com.maritime.app.places.draftFor
import com.maritime.app.map.NamedPoint
import com.maritime.app.position.PositionTab
import com.maritime.app.position.PositionViewModel
import com.maritime.app.search.SearchScreen
import com.maritime.app.search.SearchViewModel
import com.maritime.app.settings.LocalAppSettings
import com.maritime.app.settings.SettingsScreen
import com.maritime.app.settings.SettingsViewModel
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.launch

private const val TAB_FADE_MS = 150

enum class Destination(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Map(R.string.tab_map, R.drawable.ic_tab_map),
    Places(R.string.tab_places, R.drawable.ic_tab_places),
    Position(R.string.tab_position, R.drawable.ic_tab_position),
}

/** The three destinations, or a blocking error when the engine failed to load. */
@Composable
fun MariTimeApp(
    engine: EngineState,
    modifier: Modifier = Modifier,
    clock: Clock = Clock.systemDefaultZone(),
    map: MapViewModel = viewModel(factory = MapViewModel.factory(clock)),
    places: PlacesViewModel = viewModel(factory = PlacesViewModel.factory(clock)),
    position: PositionViewModel = viewModel(factory = PositionViewModel.factory(clock)),
    search: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
    offline: OfflineAreasViewModel = viewModel(factory = OfflineAreasViewModel.Factory),
    settings: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    if (engine is EngineState.Failed) {
        EngineErrorScreen(engine.reason, modifier)
        return
    }
    var current by rememberSaveable { mutableStateOf(Destination.Map) }
    // Back from another tab returns to the map before it leaves the app.
    BackHandler(enabled = current != Destination.Map) { current = Destination.Map }

    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(places) {
        places.events.collect { event ->
            launch {
                when (event) {
                    is PlacesEvent.Saved -> {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        snackbar.showSnackbar(resources.getString(R.string.place_saved, event.name))
                    }
                    PlacesEvent.Failed -> snackbar.showSnackbar(resources.getString(R.string.place_save_failed))
                    is PlacesEvent.Deleted -> {
                        val result = snackbar.showSnackbar(
                            resources.getString(R.string.place_deleted, event.place.name),
                            actionLabel = resources.getString(R.string.place_undo),
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) places.undoDelete(event)
                    }
                }
            }
        }
    }

    LaunchedEffect(map) {
        map.locationUnavailable.collect { launch { snackbar.showSnackbar(resources.getString(R.string.map_location_unavailable)) } }
    }

    val cacheClears by offline.cacheClears.collectAsStateWithLifecycle()
    val appSettings = LocalAppSettings.current
    var showingSettings by rememberSaveable { mutableStateOf(false) }
    var choosingArea by rememberSaveable { mutableStateOf(false) }
    var showingAreas by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable(stateSaver = NamedPointSaver) { mutableStateOf<NamedPoint?>(null) }
    var comparing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable(stateSaver = EditingSaver) { mutableStateOf<Editing?>(null) }
    val savedPlaces by places.places.collectAsStateWithLifecycle()
    val groups by places.groups.collectAsStateWithLifecycle()
    val actions = remember(places) {
        PlaceActions(
            onShowOnMap = { place ->
                current = Destination.Map
                map.send(CameraCommand.MoveTo(place.latitude, place.longitude, SHOW_ON_MAP_ZOOM))
            },
            onEdit = { place -> editing = Editing.Existing(place, groupNameOf(place, places.groups.value)) },
            onMove = places::move,
            onDelete = { place -> places.delete(place.id) },
        )
    }

    LaunchedEffect(settings) {
        settings.saveFailed.collect { launch { snackbar.showSnackbar(resources.getString(R.string.settings_failed)) } }
    }

    val chooseArea = {
        showingAreas = false
        showingSettings = false
        current = Destination.Map
        choosingArea = true
        map.frameArea()
    }
    BackHandler(enabled = choosingArea && current == Destination.Map) { choosingArea = false }
    LaunchedEffect(offline) {
        offline.events.collect { event ->
            when (event) {
                AreaEvent.Started -> {
                    choosingArea = false
                    showingAreas = true
                }
                is AreaEvent.NotEnoughSpace -> launch {
                    snackbar.showSnackbar(resources.getString(R.string.area_no_space, megabytes(event.neededBytes, resources.configuration.locales[0])))
                }
                AreaEvent.Failed -> launch { snackbar.showSnackbar(resources.getString(R.string.area_failed)) }
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val barItem = NavigationBarItemDefaults.colors(
        selectedIconColor = colors.primary,
        selectedTextColor = colors.primary,
        indicatorColor = colors.surfaceVariant,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
    val railItem = NavigationRailItemDefaults.colors(
        selectedIconColor = colors.primary,
        selectedTextColor = colors.primary,
        indicatorColor = colors.surfaceVariant,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
    val itemColors = NavigationSuiteDefaults.itemColors(navigationBarItemColors = barItem, navigationRailItemColors = railItem)
    // A rail from 600 dp wide, also on a phone in landscape, where height is scarce.
    val layout = if (with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteType.NavigationBar
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Destination.entries.forEach { destination ->
                item(
                    selected = destination == current,
                    onClick = {
                        current = destination
                        comparing = false
                    },
                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                    label = { Text(stringResource(destination.label)) },
                    colors = itemColors,
                )
            }
        },
        // The search, the offline areas and the settings cover the tabs, so a screen reader must not reach them.
        modifier = if (searching || showingAreas || showingSettings) modifier.clearAndSetSemantics {} else modifier,
        layoutType = layout,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = colors.surface,
            navigationRailContainerColor = colors.surface,
        ),
    ) {
        // The map stays composed under the other tabs so its camera and tiles survive.
        Box(Modifier.fillMaxSize()) {
            val onMap = current == Destination.Map
            MapScreen(
                if (onMap) Modifier else Modifier.clearAndSetSemantics {},
                clock = clock,
                viewModel = map,
                savedPlaces = savedPlaces,
                onSavePoint = { point -> draftFor(point, picked?.takeIf { it.isAt(point) }?.name)?.let { editing = Editing.New(it) } },
                picked = picked,
                onSearch = { searching = true },
                choosingArea = choosingArea,
                onChooseArea = chooseArea,
                onCancelArea = { choosingArea = false },
                onDownloadArea = { bounds, detail ->
                    offline.download(bounds, detail, picked?.takeIf { it.latitude in bounds.south..bounds.north && bounds.hasLongitude(it.longitude) }?.name)
                },
                onOfflineAreas = { showingAreas = true },
                cacheClears = cacheClears,
                onSettings = { showingSettings = true },
            )
            // The old tab stays underneath until the new one covers it, so the map never shows through.
            AnimatedContent(
                current,
                Modifier.fillMaxSize(),
                transitionSpec = {
                    val change = if (targetState == Destination.Map) {
                        EnterTransition.None togetherWith fadeOut(tween(TAB_FADE_MS))
                    } else {
                        fadeIn(tween(TAB_FADE_MS)) togetherWith ExitTransition.KeepUntilTransitionsFinished
                    }
                    change using null
                },
                label = "tab",
            ) { tab ->
                if (tab != Destination.Map) Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (tab) {
                        Destination.Places -> if (comparing) {
                            CompareTab(places, clock, onClose = { comparing = false })
                        } else {
                            PlacesTab(places, clock, actions, onAddPlace = { searching = true }, onCompare = { comparing = true }, onSettings = { showingSettings = true })
                        }
                        else -> PositionTab(
                            position,
                            clock,
                            onSearch = { searching = true },
                            onCopied = { scope.launch { snackbar.showSnackbar(resources.getString(R.string.position_copied)) } },
                            onSettings = { showingSettings = true },
                            modifier = Modifier.safeDrawingPadding(),
                        )
                    }
                }
            }
            Messages(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)))
        }
    }

    val context = LocalContext.current
    if (showingSettings) {
        SettingsScreen(
            settings = appSettings,
            onChange = settings::update,
            onOfflineAreas = { showingAreas = true },
            onDeleteEverything = {
                // Wipes every file, setting and permission of the app, and closes it.
                if (!context.getSystemService(ActivityManager::class.java).clearApplicationUserData()) {
                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.delete_all_failed)) }
                }
            },
            onClose = { showingSettings = false },
            modifier = if (showingAreas) Modifier.clearAndSetSemantics {} else Modifier,
        )
        Box(Modifier.fillMaxSize().safeDrawingPadding()) { Messages(snackbar, Modifier.align(Alignment.BottomCenter)) }
    }

    if (showingAreas) {
        val areas by offline.areas.collectAsStateWithLifecycle()
        val cacheBytes by offline.cacheBytes.collectAsStateWithLifecycle()
        val online by remember(context) { isOnline(context) }.collectAsStateWithLifecycle(initialValue = true)
        LaunchedEffect(Unit) { offline.load() }
        OfflineAreasScreen(
            areas = areas,
            cacheBytes = cacheBytes,
            online = online,
            onlineMap = appSettings.onlineMap,
            actions = AreaActions(
                onPause = offline::pause,
                onResume = offline::resume,
                onDelete = offline::delete,
                onShowOnMap = { area ->
                    showingAreas = false
                    showingSettings = false
                    current = Destination.Map
                    map.send(CameraCommand.MoveTo((area.bounds.south + area.bounds.north) / 2, area.bounds.centreLongitude, area.bounds.zoomToFit()))
                },
                onChooseArea = chooseArea,
                onClearCache = offline::clearCache,
                onTurnOnMap = { settings.update { it.copy(onlineMap = true) } },
            ),
            onClose = { showingAreas = false },
        )
        // This screen covers the other one.
        Box(Modifier.fillMaxSize().safeDrawingPadding()) { Messages(snackbar, Modifier.align(Alignment.BottomCenter)) }
    }

    if (searching) {
        val state by search.state.collectAsStateWithLifecycle()
        SearchScreen(
            state = state,
            onQuery = search::search,
            onPick = { pick ->
                search.remember(pick)
                picked = pick.name?.let { NamedPoint(it, pick.latitude, pick.longitude) }
                searching = false
                current = Destination.Map
                map.send(CameraCommand.MoveTo(pick.latitude, pick.longitude, if (pick.isCountry) COUNTRY_ZOOM else SHOW_ON_MAP_ZOOM))
            },
            onClose = { searching = false },
            onClearRecent = search::clearRecent,
        )
    }

    editing?.let { target ->
        EditPlaceDialog(
            isNew = target is Editing.New,
            initialName = target.name,
            initialGroup = target.groupName,
            groups = groups.map { it.name },
            onDismiss = { editing = null },
            onConfirm = { name, group ->
                when (target) {
                    is Editing.New -> places.add(target.draft, name, group)
                    is Editing.Existing -> places.update(target.place.id, name, group)
                }
                editing = null
            },
        )
    }
}

@Composable
private fun Messages(snackbar: SnackbarHostState, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    SnackbarHost(snackbar, modifier) { data ->
        Snackbar(data, containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurface, actionColor = colors.primary)
    }
}

private const val SHOW_ON_MAP_ZOOM = 10.0
private const val COUNTRY_ZOOM = 3.5

private val NamedPointSaver = Saver<NamedPoint?, List<Any>>(
    save = { point -> point?.let { listOf(it.name, it.latitude, it.longitude) } ?: emptyList() },
    restore = { v -> if (v.isEmpty()) null else NamedPoint(v[0] as String, v[1] as Double, v[2] as Double) },
)

private sealed interface Editing {
    val name: String
    val groupName: String?

    data class New(val draft: PlaceDraft) : Editing {
        override val name get() = draft.name
        override val groupName: String? get() = null
    }

    data class Existing(val place: SavedPlace, override val groupName: String?) : Editing {
        override val name get() = place.name
    }
}

/** The dialog is recreated with the activity, so what it edits must survive a rotation. */
private val EditingSaver = Saver<Editing?, List<Any?>>(
    save = { editing ->
        when (editing) {
            null -> emptyList()
            is Editing.New -> editing.draft.let { listOf("new", it.name, it.latitude, it.longitude, it.zoneId) }
            is Editing.Existing -> editing.place.let {
                listOf("existing", it.id, it.name, it.latitude, it.longitude, it.zoneId, it.groupId, it.sortOrder, it.createdAt.toEpochMilli(), editing.groupName)
            }
        }
    },
    restore = { v ->
        when (v.firstOrNull()) {
            "new" -> Editing.New(PlaceDraft(v[1] as String, v[2] as Double, v[3] as Double, v[4] as String))
            "existing" -> Editing.Existing(
                SavedPlace(
                    v[1] as Long, v[2] as String, v[3] as Double, v[4] as Double, v[5] as String,
                    v[6] as Long?, v[7] as Int, Instant.ofEpochMilli(v[8] as Long),
                ),
                v[9] as String?,
            )
            else -> null
        }
    },
)

private fun groupNameOf(place: SavedPlace, groups: List<PlaceGroup>): String? = groups.firstOrNull { it.id == place.groupId }?.name

@Composable
private fun PlacesTab(places: PlacesViewModel, clock: Clock, actions: PlaceActions, onAddPlace: () -> Unit, onCompare: () -> Unit, onSettings: () -> Unit) {
    val state by places.state.collectAsStateWithLifecycle()
    val now by rememberNow(clock)
    PlacesScreen(
        state = state,
        now = now,
        deviceOffsetSeconds = clock.zone.rules.getOffset(now).totalSeconds,
        actions = actions,
        onAddPlace = onAddPlace,
        onCompare = onCompare,
        onSettings = onSettings,
        modifier = Modifier.safeDrawingPadding(),
    )
}

@Composable
private fun CompareTab(places: PlacesViewModel, clock: Clock, onClose: () -> Unit) {
    val state by places.compare.collectAsStateWithLifecycle()
    val now by rememberNow(clock)
    CompareScreen(state, now, onClose, Modifier.safeDrawingPadding())
}

@Composable
private fun EngineErrorScreen(reason: String, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = stringResource(R.string.engine_failed_title),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.engine_failed_body),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = reason,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
