package com.maritime.app.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.maritime.app.R

/** Shown once. It asks for no permission, because each feature explains its own when it is opened. */
@Composable
fun WelcomeScreen(onStart: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 480.dp).padding(horizontal = 24.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        stringResource(R.string.welcome_title),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Point(R.drawable.ic_tab_map, R.string.tab_map, R.string.welcome_map)
                    Point(R.drawable.ic_tab_places, R.string.tab_places, R.string.welcome_places)
                    Point(R.drawable.ic_tab_position, R.string.tab_position, R.string.welcome_position)
                    Text(
                        stringResource(R.string.welcome_offline),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                // Outside the scrolling part, so nobody can start without seeing it.
                Text(stringResource(R.string.welcome_not_for_navigation), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                Button(onStart, Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.welcome_start))
                }
            }
        }
    }
}

/** The icon and the name are those of the tab, so the user knows where to find it. */
@Composable
private fun Point(@DrawableRes icon: Int, @StringRes title: Int, @StringRes body: Int) {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).padding(12.dp).size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(body), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
