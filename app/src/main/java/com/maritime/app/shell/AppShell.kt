package com.maritime.app.shell

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.map.MapScreen

enum class Destination(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Map(R.string.tab_map, R.drawable.ic_tab_map),
    Places(R.string.tab_places, R.drawable.ic_tab_places),
    Position(R.string.tab_position, R.drawable.ic_tab_position),
}

/** The three destinations, or a blocking error when the engine failed to load. */
@Composable
fun MariTimeApp(engine: EngineState, modifier: Modifier = Modifier) {
    if (engine is EngineState.Failed) {
        EngineErrorScreen(engine.reason, modifier)
        return
    }
    var current by rememberSaveable { mutableStateOf(Destination.Map) }
    // Back from another tab returns to the map before it leaves the app.
    BackHandler(enabled = current != Destination.Map) { current = Destination.Map }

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
                    onClick = { current = destination },
                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                    label = { Text(stringResource(destination.label)) },
                    colors = itemColors,
                )
            }
        },
        modifier = modifier,
        layoutType = layout,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = colors.surface,
            navigationRailContainerColor = colors.surface,
        ),
    ) {
        // The map stays composed under the other tabs so its camera and tiles survive.
        Box(Modifier.fillMaxSize()) {
            val onMap = current == Destination.Map
            MapScreen(if (onMap) Modifier else Modifier.clearAndSetSemantics {})
            if (!onMap) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (current) {
                        Destination.Places -> NotBuiltScreen(R.string.places_not_built)
                        else -> NotBuiltScreen(R.string.position_not_built)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotBuiltScreen(@StringRes message: Int, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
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
