package com.maritime.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalMapColors = staticCompositionLocalOf { DarkMapColors }

val MaterialTheme.mapColors: MapColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMapColors.current

/** Dark is the product default, so it does not follow the system setting. */
@Composable
fun MariTimeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMapColors provides if (darkTheme) DarkMapColors else LightMapColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Typography,
            content = content,
        )
    }
}
