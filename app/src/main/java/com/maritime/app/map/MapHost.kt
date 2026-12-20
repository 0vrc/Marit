package com.maritime.app.map

import android.view.Gravity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.maritime.app.R
import com.maritime.app.ui.theme.mapColors
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import org.maplibre.android.camera.CameraUpdate
import androidx.core.locationbutton.compose.LocationButton
import androidx.core.locationbutton.compose.LocationButtonTextType
import com.maritime.app.places.SavedPlace
import com.maritime.app.regions.AreaFrame
import com.maritime.app.position.Fix
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import org.maplibre.android.tile.TileOperation
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private const val STYLE_DARK = "asset://map/style-dark.json"
private const val STYLE_LIGHT = "asset://map/style-light.json"
private const val RECENTRE_MS = 400
private const val COMMAND_MS = 300
// Two steps past the last detail tiles, which still draw sharply because they hold shapes.
private const val MAX_ZOOM = 16.0
private const val NIGHT_ID = "night"
private const val PLACES_ID = "saved-places"
private const val GPS_ID = "gps"
private const val DETAIL_ID = "detail"
private const val DETAIL_COVER_ID = "detail-cover"
private const val ZOOM_EPSILON = 0.01
private val ZONE_BORDER_IDS = listOf("zone-border-coast", "zone-border-sea", "zone-border-land")

/**
 * One MapView for the lifetime of the composition. Moves are reported on every camera frame, and the settled
 * camera once it stops. A theme change swaps the style and leaves the camera where it is.
 */
@Composable
fun MapHost(
    initialCamera: MapCamera,
    onCameraMove: (MapCamera) -> Unit,
    onCameraIdle: (MapCamera) -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = true,
    now: Instant,
    commands: Flow<CameraCommand>,
    onCommand: (CameraCommand) -> Unit,
    savedPlaces: List<SavedPlace> = emptyList(),
    gps: Fix? = null,
    layers: MapLayers = MapLayers(),
    onLocate: () -> Unit = {},
    onLocateError: () -> Unit = {},
    onStyleLoaded: () -> Unit = {},
    onLacksDetail: (Boolean) -> Unit = {},
    choosingArea: Boolean = false,
) {
    val context = LocalContext.current
    val mapView = remember {
        setUpMapLibre(context)
        MapView(context).also { it.onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val detailCover = remember { DetailCover() }
    val move by rememberUpdatedState(onCameraMove)
    val idle by rememberUpdatedState(onCameraIdle)
    val styleLoaded by rememberUpdatedState(onStyleLoaded)
    val lacksDetail by rememberUpdatedState(onLacksDetail)
    val latestNow by rememberUpdatedState(now)
    val latestPlaces by rememberUpdatedState(savedPlaces)
    val latestGps by rememberUpdatedState(gps)
    val latestLayers by rememberUpdatedState(layers)
    val animate by rememberAnimationsEnabled()
    val animating by rememberUpdatedState(animate)
    val nightColor = MaterialTheme.mapColors.nightOverlay.toArgb()
    val markerColor = MaterialTheme.mapColors.marker.toArgb()
    val markerStrokeColor = MaterialTheme.mapColors.markerStroke.toArgb()
    val gpsColor = MaterialTheme.mapColors.gps.toArgb()
    val gpsStrokeColor = MaterialTheme.mapColors.gpsStroke.toArgb()
    var zoom by remember { mutableDoubleStateOf(initialCamera.zoom) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    DisposableEffect(mapView) {
        val onTile = MapView.OnTileActionListener { operation, x, y, zoom, _, _, source ->
            if (operation == TileOperation.EndParse && source == DETAIL_ID) {
                if (detailCover.add(MapTile(zoom, x, y))) {
                    map?.style?.getSourceAs<GeoJsonSource>(DETAIL_COVER_ID)?.setGeoJson(coverFeatures(detailCover))
                }
                map?.let { lacksDetail(detailCover.lacksDetailAt(it.cameraPosition.toCamera())) }
            }
        }
        mapView.addOnTileActionListener(onTile)
        mapView.getMapAsync { ready ->
            ready.cameraPosition = initialCamera.toPosition()
            ready.uiSettings.isTiltGesturesEnabled = false
            ready.setMaxZoomPreference(MAX_ZOOM)
            ready.uiSettings.isLogoEnabled = false
            ready.addOnCameraMoveListener { move(ready.cameraPosition.toCamera()) }
            ready.addOnCameraIdleListener {
                zoom = ready.cameraPosition.zoom
                idle(ready.cameraPosition.toCamera())
                lacksDetail(detailCover.lacksDetailAt(ready.cameraPosition.toCamera()))
            }
            val recentre = { point: LatLng ->
                ready.moveOrAnimate(CameraUpdateFactory.newLatLng(point), RECENTRE_MS, animating)
                true
            }
            ready.addOnMapClickListener(recentre)
            ready.addOnMapLongClickListener(recentre)
            map = ready
        }
        onDispose {
            mapView.removeOnTileActionListener(onTile)
            map = null
        }
    }

    LaunchedEffect(map, dark) {
        map?.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { style ->
            style.addSource(GeoJsonSource(NIGHT_ID, nightFeature(latestNow)))
            val layer = FillLayer(NIGHT_ID, NIGHT_ID).withProperties(PropertyFactory.fillColor(nightColor))
            val firstSymbol = style.layers.firstOrNull { it is SymbolLayer }?.id
            style.getSourceAs<GeoJsonSource>(DETAIL_COVER_ID)?.setGeoJson(coverFeatures(detailCover))
            if (firstSymbol != null) style.addLayerBelow(layer, firstSymbol) else style.addLayer(layer)
            style.addSource(GeoJsonSource(PLACES_ID, placesFeatures(latestPlaces)))
            style.addLayer(
                CircleLayer("$PLACES_ID-dot", PLACES_ID).withProperties(
                    PropertyFactory.circleRadius(5f),
                    PropertyFactory.circleColor(markerColor),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(markerStrokeColor),
                ),
            )
            style.addLayer(
                SymbolLayer("$PLACES_ID-label", PLACES_ID).withProperties(
                    PropertyFactory.textField(Expression.get("name")),
                    PropertyFactory.textFont(arrayOf("IBM Plex Sans Regular")),
                    PropertyFactory.textSize(12f),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textOffset(arrayOf(0f, 0.8f)),
                    PropertyFactory.textColor(markerColor),
                    PropertyFactory.textHaloColor(markerStrokeColor),
                    PropertyFactory.textHaloWidth(1.5f),
                ),
            )
            style.addSource(GeoJsonSource(GPS_ID, gpsFeatures(latestGps)))
            style.addLayer(
                CircleLayer("$GPS_ID-dot", GPS_ID).withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor(gpsColor),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor(gpsStrokeColor),
                ),
            )
            style.show(latestLayers)
            styleLoaded()
        }
    }

    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    LaunchedEffect(map, minute) {
        map?.style?.getSourceAs<GeoJsonSource>(NIGHT_ID)?.setGeoJson(nightFeature(minute))
    }

    LaunchedEffect(map, savedPlaces) {
        map?.style?.getSourceAs<GeoJsonSource>(PLACES_ID)?.setGeoJson(placesFeatures(savedPlaces))
    }

    LaunchedEffect(map, layers) { map?.style?.show(layers) }

    LaunchedEffect(map, choosingArea) { map?.uiSettings?.isRotateGesturesEnabled = !choosingArea }

    LaunchedEffect(map, gps) {
        map?.style?.getSourceAs<GeoJsonSource>(GPS_ID)?.setGeoJson(gpsFeatures(gps))
    }

    LaunchedEffect(map, commands) {
        val ready = map ?: return@LaunchedEffect
        commands.collect { ready.moveOrAnimate(it.toUpdate(), it.millis(ready.cameraPosition), animating) }
    }

    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)
    val margin = with(density) { 12.dp.roundToPx() }
    val top = insets.getTop(density) + with(density) { COMPASS_TOP.roundToPx() }
    val end = insets.getRight(density, LayoutDirection.Ltr) + margin
    // The map ends above the point panel in portrait, so a bottom inset would lift the button off the edge.
    val attributionMargin = with(density) { 8.dp.roundToPx() }
    val attributionLeft = WindowInsets.safeDrawing.only(WindowInsetsSides.Start).getLeft(density, LayoutDirection.Ltr) + attributionMargin
    val attributionTint = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    LaunchedEffect(map, top, end, attributionTint, attributionLeft) {
        map?.uiSettings?.apply {
            compassGravity = Gravity.TOP or Gravity.END
            setCompassMargins(margin, top, end, margin)
            setAttributionTintColor(attributionTint)
            attributionGravity = Gravity.BOTTOM or Gravity.START
            setAttributionMargins(attributionLeft, 0, 0, attributionMargin)
        }
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        // Below the buttons, so its shading does not make them look disabled.
        if (choosingArea) AreaFrame(Modifier.fillMaxSize())
        map?.let { ready ->
            ZoomButtons(
                canZoomIn = zoom < ready.maxZoomLevel - ZOOM_EPSILON,
                canZoomOut = zoom > ready.minZoomLevel + ZOOM_EPSILON,
                onZoomIn = { onCommand(CameraCommand.ZoomIn) },
                onZoomOut = { onCommand(CameraCommand.ZoomOut) },
                modifier = Modifier.align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                    .padding(12.dp),
            )
            // A fixed size is required: on API 37 the system draws the button in a SurfaceView that fills its parent.
            LocationButton(
                modifier = Modifier.align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                    .padding(12.dp)
                    .size(56.dp),
                textType = LocationButtonTextType.None,
                onError = { onLocateError() },
                onPermissionResult = { granted -> if (granted) onLocate() },
            )
        }
    }
}

@Composable
private fun ZoomButtons(
    canZoomIn: Boolean,
    canZoomOut: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column {
            IconButton(onZoomIn, Modifier.size(48.dp), enabled = canZoomIn) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.map_zoom_in))
            }
            IconButton(onZoomOut, Modifier.size(48.dp), enabled = canZoomOut) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.map_zoom_out))
            }
        }
    }
}

private fun Style.show(layers: MapLayers) {
    fun set(id: String, visible: Boolean) {
        getLayer(id)?.setProperties(PropertyFactory.visibility(if (visible) Property.VISIBLE else Property.NONE))
    }
    set(NIGHT_ID, layers.night)
    ZONE_BORDER_IDS.forEach { set(it, layers.zoneBorders) }
}

private fun MapLibreMap.moveOrAnimate(update: CameraUpdate, millis: Int, animate: Boolean) =
    if (animate) animateCamera(update, millis) else moveCamera(update)

private fun CameraCommand.millis(from: CameraPosition): Int {
    val to = when (this) {
        CameraCommand.ZoomIn, CameraCommand.ZoomOut -> return COMMAND_MS
        is CameraCommand.FrameArea -> latitude to longitude
        is CameraCommand.MoveTo -> latitude to longitude
    }
    val target = from.target ?: return cameraMoveMillis(0.0)
    return cameraMoveMillis(distanceKm(target.latitude, target.longitude, to.first, to.second))
}

private fun CameraCommand.toUpdate(): CameraUpdate = when (this) {
    CameraCommand.ZoomIn -> CameraUpdateFactory.zoomIn()
    CameraCommand.ZoomOut -> CameraUpdateFactory.zoomOut()
    is CameraCommand.FrameArea -> CameraUpdateFactory.newCameraPosition(MapCamera(latitude, longitude, zoom, bearing = 0.0).toPosition())
    is CameraCommand.MoveTo ->
        if (zoom == null) CameraUpdateFactory.newLatLng(LatLng(latitude, longitude))
        else CameraUpdateFactory.newLatLngZoom(LatLng(latitude, longitude), zoom)
}

private fun nightFeature(at: Instant): Feature {
    val ring = nightPolygon(at).map { (lon, lat) -> Point.fromLngLat(lon, lat) }
    return Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))
}

private fun CameraPosition.toCamera() = MapCamera(target?.latitude ?: 0.0, target?.longitude ?: 0.0, zoom, bearing)

private fun MapCamera.toPosition() = CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).bearing(bearing).build()

private fun placesFeatures(places: List<SavedPlace>): FeatureCollection =
    FeatureCollection.fromFeatures(
        places.map { place ->
            Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).also { it.addStringProperty("name", place.name) }
        },
    )

private fun coverFeatures(cover: DetailCover): FeatureCollection =
    FeatureCollection.fromFeatures(
        cover.tiles().map { tile ->
            val (west, south, east, north) = tile.bounds()
            val ring = listOf(west to south, east to south, east to north, west to north, west to south)
            Feature.fromGeometry(Polygon.fromLngLats(listOf(ring.map { (lon, lat) -> Point.fromLngLat(lon, lat) })))
        },
    )

private fun gpsFeatures(fix: Fix?): FeatureCollection =
    FeatureCollection.fromFeatures(listOfNotNull(fix?.let { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) }))
