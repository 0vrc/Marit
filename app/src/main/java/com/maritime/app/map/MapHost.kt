package com.maritime.app.map

import android.view.Gravity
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
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private const val STYLE_DARK = "asset://map/style-dark.json"
private const val STYLE_LIGHT = "asset://map/style-light.json"
private const val RECENTRE_MS = 400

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
    onStyleLoaded: () -> Unit = {},
) {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).also { it.onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val move by rememberUpdatedState(onCameraMove)
    val idle by rememberUpdatedState(onCameraIdle)
    val styleLoaded by rememberUpdatedState(onStyleLoaded)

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
        mapView.getMapAsync { ready ->
            ready.cameraPosition = initialCamera.toPosition()
            ready.uiSettings.isTiltGesturesEnabled = false
            ready.uiSettings.isLogoEnabled = false
            ready.addOnCameraMoveListener { move(ready.cameraPosition.toCamera()) }
            ready.addOnCameraIdleListener { idle(ready.cameraPosition.toCamera()) }
            val recentre = { point: LatLng ->
                ready.animateCamera(CameraUpdateFactory.newLatLng(point), RECENTRE_MS)
                true
            }
            ready.addOnMapClickListener(recentre)
            ready.addOnMapLongClickListener(recentre)
            map = ready
        }
        onDispose { map = null }
    }

    LaunchedEffect(map, dark) {
        map?.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { styleLoaded() }
    }

    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)
    val margin = with(density) { 12.dp.roundToPx() }
    val top = insets.getTop(density) + margin
    val end = insets.getRight(density, LayoutDirection.Ltr) + margin
    val attributionTint = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    LaunchedEffect(map, top, end, attributionTint) {
        map?.uiSettings?.apply {
            compassGravity = Gravity.TOP or Gravity.END
            setCompassMargins(margin, top, end, margin)
            setAttributionTintColor(attributionTint)
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun CameraPosition.toCamera() = MapCamera(target?.latitude ?: 0.0, target?.longitude ?: 0.0, zoom, bearing)

private fun MapCamera.toPosition() = CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).bearing(bearing).build()
