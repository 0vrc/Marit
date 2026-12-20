package com.maritime.app.regions

import android.content.res.Configuration
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AreaPanelTest {
    @get:Rule
    val compose = createComposeRule()

    private val cebu = RegionBounds(10.25, 123.85, 10.35, 123.95)
    private val visayas = RegionBounds(9.0, 122.0, 12.0, 125.0)
    private var detail by mutableStateOf(RegionDetail.Harbour)
    private val downloads = mutableListOf<RegionDetail>()

    private fun show(bounds: RegionBounds, fontScale: Float = 1f) = compose.setContent {
        val us = Configuration(LocalConfiguration.current).apply { setLocale(Locale.US) }
        CompositionLocalProvider(
            LocalConfiguration provides us,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            MariTimeTheme { AreaPanel(bounds, detail, { detail = it }, {}, { downloads += detail }, Modifier.height(320.dp)) }
        }
    }

    @Test
    fun limitsAreExplainedBeforeAnythingIsChosen() {
        show(cebu)
        compose.onNodeWithText("3,000 tiles and 50 MB", substring = true).assertIsDisplayed()
    }

    @Test
    fun chosenDetail_isWhatDownloads() {
        show(cebu)
        compose.onNodeWithText("Roads and piers").assertIsSelected()
        compose.onNodeWithText("Full detail").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Download").performClick()
        assertEquals(listOf(RegionDetail.Full), downloads)
    }

    @Test
    fun tooManyTiles_saysHowToFixItAndBlocksTheDownload() {
        show(visayas)
        compose.onNodeWithText("Full detail").performScrollTo().performClick()
        compose.onNodeWithText("is too many. Zoom in or choose less detail", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Download").assertIsNotEnabled()
        compose.onNodeWithText("Coast and towns").performScrollTo().performClick()
        compose.onNodeWithText("Download").assertIsEnabled()
    }

    @Test
    fun atDoubleTextSize_theButtonsStayInView() {
        show(cebu, fontScale = 2f)
        compose.onNodeWithText("Download").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Full detail").performScrollTo().assertIsDisplayed()
    }
}
