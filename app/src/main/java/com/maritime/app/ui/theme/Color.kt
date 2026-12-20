package com.maritime.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Map and daylight colours, which Material's color scheme has no roles for. */
@Immutable
data class MapColors(
    val sea: Color,
    val land: Color,
    val coast: Color,
    val border: Color,
    val placeLabel: Color,
    val waterLabel: Color,
    val day: Color,
    val twilight: Color,
    val night: Color,
    val nightOverlay: Color,
    val marker: Color,
    val markerStroke: Color,
    val gps: Color,
    val gpsStroke: Color,
    val warning: Color,
)

internal val DarkMapColors = MapColors(
    sea = Color(0xFF0F3A52),
    land = Color(0xFF0A141B),
    coast = Color(0xFF5F93AB),
    border = Color(0xFF54707E),
    placeLabel = Color(0xFFE6EFF2),
    waterLabel = Color(0xFF9CCADD),
    day = Color(0xFF8FD0E6),
    twilight = Color(0xFF2F6C8A),
    night = Color(0xFF2F4A59),
    nightOverlay = Color(0x59000000),
    marker = Color(0xFF7FE3C4),
    markerStroke = Color(0xFF071017),
    gps = Color(0xFF5AB0FF),
    gpsStroke = Color(0xFFF2F7F8),
    warning = Color(0xFFF2C14E),
)

internal val LightMapColors = MapColors(
    sea = Color(0xFFA5D3E2),
    land = Color(0xFFFCFBF6),
    coast = Color(0xFF3F7085),
    border = Color(0xFF6F7F86),
    placeLabel = Color(0xFF0C2230),
    waterLabel = Color(0xFF1C5068),
    day = Color(0xFFA5D3E2),
    twilight = Color(0xFF4C8BA5),
    night = Color(0xFF16384B),
    nightOverlay = Color(0x2E16384B),
    marker = Color(0xFF0E7C66),
    markerStroke = Color(0xFFFFFFFF),
    gps = Color(0xFF1A62C9),
    gpsStroke = Color(0xFFFFFFFF),
    warning = Color(0xFF785400),
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF8A5C),
    onPrimary = Color(0xFF2A0D02),
    background = Color(0xFF071017),
    onBackground = Color(0xFFF2F7F8),
    surface = Color(0xFF0D1A23),
    // Material tints raised surfaces with the primary orange unless told otherwise.
    surfaceTint = Color(0xFF5C8094),
    onSurface = Color(0xFFF2F7F8),
    surfaceVariant = Color(0xFF152733),
    onSurfaceVariant = Color(0xFF9DB3BE),
    surfaceContainerLowest = Color(0xFF071017),
    surfaceContainerLow = Color(0xFF0D1A23),
    surfaceContainer = Color(0xFF0D1A23),
    surfaceContainerHigh = Color(0xFF152733),
    surfaceContainerHighest = Color(0xFF152733),
    outline = Color(0xFF5C8094),
    outlineVariant = Color(0xFF21343F),
    error = Color(0xFFFF9DA3),
    onError = Color(0xFF071017),
)

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFFB83A10),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F7F8),
    onBackground = Color(0xFF0C2230),
    surface = Color(0xFFFFFFFF),
    surfaceTint = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0C2230),
    surfaceVariant = Color(0xFFE3ECEF),
    onSurfaceVariant = Color(0xFF4A606C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F7F8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE3ECEF),
    surfaceContainerHighest = Color(0xFFE3ECEF),
    outline = Color(0xFF5F7987),
    outlineVariant = Color(0xFFCFDCE1),
    error = Color(0xFFA3243B),
    onError = Color(0xFFFFFFFF),
)
