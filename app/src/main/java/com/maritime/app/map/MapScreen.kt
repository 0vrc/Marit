package com.maritime.app.map

import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import com.maritime.app.regions.AreaPanel
import com.maritime.app.regions.RegionBounds
import com.maritime.app.regions.RegionDetail
import com.maritime.app.regions.areaFrameSize
import com.maritime.app.regions.regionInFrame
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maritime.app.R
import com.maritime.app.places.SavedPlace
import com.maritime.app.settings.LocalAppSettings
import com.maritime.app.ui.theme.mapColors
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect

// Belongs to the process, not to saved state: Android can restore the screen in a new process that has not loaded it.
private var mapLibraryLoaded by mutableStateOf(false)

/** The map with the crosshair at its centre, and the panel for the point under it below. */
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    clock: Clock = Clock.systemDefaultZone(),
    viewModel: MapViewModel = viewModel(factory = MapViewModel.factory(clock)),
    savedPlaces: List<SavedPlace> = emptyList(),
    onSavePoint: ((PointState) -> Unit)? = null,
    picked: NamedPoint? = null,
    onSearch: () -> Unit = {},
    choosingArea: Boolean = false,
    onChooseArea: (() -> Unit)? = null,
    onCancelArea: () -> Unit = {},
    onDownloadArea: (RegionBounds, RegionDetail) -> Unit = { _, _ -> },
    onOfflineAreas: () -> Unit = {},
    cacheClears: Int = 0,
    onSettings: () -> Unit = {},
) {
    val point by viewModel.point.collectAsStateWithLifecycle()
    val gps by viewModel.gps.collectAsStateWithLifecycle()
    val layers by viewModel.layers.collectAsStateWithLifecycle()
    var lacksDetail by remember { mutableStateOf(false) }
    // Here and not in the panel, which is a different one after a rotation.
    var areaDetail by rememberSaveable { mutableStateOf(RegionDetail.Harbour) }
    var settled by remember { mutableStateOf(viewModel.camera) }
    var mapSize by remember { mutableStateOf(Size.Zero) }
    val density = LocalDensity.current
    var layersOpen by rememberSaveable { mutableStateOf(false) }
    val now by rememberNow(clock)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current
    val onlineMap = LocalAppSettings.current.onlineMap
    val online by remember(context) { isOnline(context) }.collectAsStateWithLifecycle(initialValue = true)

    val haptics = LocalHapticFeedback.current
    val ticker = remember { ZoneTicker() }
    LaunchedEffect(point.zone) {
        if (ticker.onZone(point.zone, SystemClock.uptimeMillis())) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    val animate by rememberAnimationsEnabled()

    // Loading MapLibre's 11 MB native library on the main thread doubled cold start, so it loads here
    // in the background and the map appears a moment after the first frame, over the sea colour.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) { System.loadLibrary("maplibre") }
        mapLibraryLoaded = true
    }

    if (layersOpen) LayersSheet(
        layers,
        viewModel::setLayers,
        onOfflineAreas = {
            layersOpen = false
            onOfflineAreas()
        },
        onSettings = {
            layersOpen = false
            onSettings()
        },
        onDismiss = { layersOpen = false },
    )

    BoxWithConstraints(modifier.fillMaxSize()) {
        val map = @Composable { mapModifier: Modifier ->
            Box(mapModifier.background(MaterialTheme.mapColors.sea).onSizeChanged { mapSize = it.toSize() }) {
                // MapLibre keeps showing tiles it has in memory, so after clearing only a new map is honest about what is saved.
                if (mapLibraryLoaded) key(cacheClears) {
                    MapHost(
                        initialCamera = viewModel.camera,
                        onCameraMove = { viewModel.crosshairMoved(it.latitude, it.longitude) },
                        onCameraIdle = {
                            viewModel.cameraSettled(it)
                            settled = it
                        },
                        choosingArea = choosingArea,
                        modifier = Modifier.fillMaxSize(),
                        dark = dark,
                        now = now,
                        commands = viewModel.cameraCommands,
                        onCommand = viewModel::send,
                        savedPlaces = savedPlaces,
                        gps = gps,
                        layers = layers,
                        onLocate = viewModel::locate,
                        onLocateError = viewModel::locationFailed,
                        onLacksDetail = { lacksDetail = it },
                        onStyleLoaded = {
                            val sinceStart = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
                            Log.i("MariTime", "map style loaded $sinceStart ms after process start")
                        },
                    )
                }
                Crosshair(Modifier.align(Alignment.Center))
                if (!choosingArea) Column(
                    Modifier.align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 12.dp, vertical = MAP_CONTROLS_TOP),
                    verticalArrangement = Arrangement.spacedBy(MAP_CONTROLS_GAP),
                ) {
                    SearchButton(onSearch)
                    Row(
                        // Keeps clear of the compass in the other corner.
                        Modifier.padding(end = 60.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                            IconButton(onClick = { layersOpen = true }, Modifier.size(48.dp)) {
                                Icon(painterResource(R.drawable.ic_layers), stringResource(R.string.map_layers))
                            }
                        }
                        AnimatedVisibility(
                            visible = !online || !onlineMap,
                            enter = fadeIn(tween(if (animate) 200 else 0)),
                            exit = fadeOut(tween(if (animate) 200 else 0)),
                        ) { OfflineChip(lacksDetail, turnedOff = !onlineMap, onOfflineAreas) }
                    }
                }
            }
        }
        val panelMax = minOf(maxHeight * 0.6f, maxOf(maxHeight - MAP_MIN_HEIGHT, PANEL_MIN_HEIGHT))
        val placeName = picked?.takeIf { it.isAt(point) }?.name
        val deviceOffsetSeconds = clock.zone.rules.getOffset(now).totalSeconds
        val panel = @Composable { panelModifier: Modifier, shape: Shape ->
            if (choosingArea) {
                val frame = with(density) { areaFrameSize(mapSize) / density.density }
                val bounds = regionInFrame(settled.latitude, settled.longitude, settled.zoom, frame.width.toDouble(), frame.height.toDouble())
                AreaPanel(
                    bounds = bounds,
                    detail = areaDetail,
                    onDetail = { areaDetail = it },
                    onCancel = onCancelArea,
                    onDownload = { onDownloadArea(bounds, areaDetail) },
                    modifier = panelModifier,
                    shape = shape,
                )
            } else {
                PointPanel(
                    point = point,
                    now = now,
                    deviceOffsetSeconds = deviceOffsetSeconds,
                    onSave = onSavePoint?.let { save -> { save(point) } },
                    onDownloadArea = onChooseArea,
                    placeName = placeName,
                    modifier = panelModifier,
                    shape = shape,
                )
            }
        }
        // A landscape phone has too little height for a panel below the map, so it moves to the side.
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize()) {
                // The panel is between the map and the end edge, so the map's buttons need no inset there.
                map(Modifier.weight(1f).fillMaxHeight().consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End)))
                panel(Modifier.width(320.dp).fillMaxHeight().statusBarsPadding(), RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                map(Modifier.weight(1f).fillMaxWidth())
                panel(Modifier.heightIn(max = panelMax), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            }
        }
    }
}

@Composable
private fun SearchButton(onClick: () -> Unit) {
    Surface(onClick, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = SEARCH_HEIGHT).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.search_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

// Below this height the map's buttons cover each other or the crosshair. The panel scrolls instead.
private val MAP_MIN_HEIGHT = 330.dp
private val PANEL_MIN_HEIGHT = 160.dp
private val SEARCH_HEIGHT = 48.dp
private val MAP_CONTROLS_TOP = 12.dp
private val MAP_CONTROLS_GAP = 8.dp

/** Where the compass goes, below the search button. */
internal val COMPASS_TOP = MAP_CONTROLS_TOP + SEARCH_HEIGHT + MAP_CONTROLS_GAP

/** Thin ticks around an empty centre. A halo in the surface colour keeps them visible on both sea and land. */
@Composable
fun Crosshair(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.map_crosshair)
    val line = MaterialTheme.colorScheme.primary
    val halo = MaterialTheme.colorScheme.background
    Canvas(modifier.size(56.dp).semantics { contentDescription = description }) {
        val inner = 9.dp.toPx()
        val outer = 24.dp.toPx()
        for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
            val from = center + Offset(dx * inner, dy * inner)
            val to = center + Offset(dx * outer, dy * outer)
            drawLine(halo, from, to, 5.dp.toPx(), StrokeCap.Round)
            drawLine(line, from, to, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** The current instant, refreshed on each whole second so every clock on screen ticks together. */
@Composable
fun rememberNow(clock: Clock): State<Instant> {
    val now = remember(clock) { mutableStateOf(clock.instant()) }
    LaunchedEffect(clock) {
        while (true) {
            now.value = clock.instant()
            delay(1000 - clock.millis().mod(1000L))
        }
    }
    return now
}

@Composable
fun OfflineChip(lacksDetail: Boolean, turnedOff: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick, modifier, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Text(
            stringResource(
                when {
                    turnedOff -> if (lacksDetail) R.string.map_turned_off_no_detail else R.string.map_turned_off
                    lacksDetail -> R.string.map_offline_no_detail
                    else -> R.string.map_offline
                },
            ),
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            // At large text sizes a second line would cover the crosshair.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
