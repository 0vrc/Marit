package com.maritime.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.maritime.app.R

@OptIn(ExperimentalTextApi::class)
private fun plex(weight: FontWeight) = Font(
    resId = R.font.ibm_plex_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val IbmPlexSans = FontFamily(
    plex(FontWeight.Normal),
    plex(FontWeight.Medium),
    plex(FontWeight.SemiBold),
)

// Equal-width digits keep clocks and coordinates from shifting as they change.
private fun style(weight: FontWeight, size: TextUnit, lineHeight: TextUnit) = TextStyle(
    fontFamily = IbmPlexSans,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    fontFeatureSettings = "tnum",
)

val Typography = Typography(
    displayLarge = style(FontWeight.SemiBold, 52.sp, 58.sp),
    displayMedium = style(FontWeight.SemiBold, 32.sp, 38.sp),
    displaySmall = style(FontWeight.SemiBold, 26.sp, 32.sp),
    headlineLarge = style(FontWeight.SemiBold, 26.sp, 32.sp),
    headlineMedium = style(FontWeight.SemiBold, 22.sp, 28.sp),
    headlineSmall = style(FontWeight.SemiBold, 20.sp, 26.sp),
    titleLarge = style(FontWeight.SemiBold, 22.sp, 28.sp),
    titleMedium = style(FontWeight.SemiBold, 16.sp, 24.sp),
    titleSmall = style(FontWeight.SemiBold, 14.sp, 20.sp),
    bodyLarge = style(FontWeight.Normal, 16.sp, 24.sp),
    bodyMedium = style(FontWeight.Normal, 15.sp, 22.sp),
    bodySmall = style(FontWeight.Normal, 13.sp, 18.sp),
    labelLarge = style(FontWeight.Medium, 15.sp, 20.sp),
    labelMedium = style(FontWeight.Medium, 13.sp, 18.sp),
    labelSmall = style(FontWeight.Medium, 13.sp, 18.sp),
)
