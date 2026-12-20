package com.maritime.app.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var settings by mutableStateOf(AppSettings())
    private var deletions = 0

    @Before
    fun show() = compose.setContent {
        MariTimeTheme {
            SettingsScreen(settings, { settings = it(settings) }, onOfflineAreas = {}, onDeleteEverything = { deletions++ }, onClose = {})
        }
    }

    @Test
    fun choosingATheme_changesOnlyTheTheme() {
        compose.onNodeWithText("Theme").performClick()
        compose.onNodeWithText("Light").performClick()
        assertEquals(AppSettings(theme = ThemeChoice.Light), settings)
        compose.onNodeWithText("Light").assertIsDisplayed()
    }

    @Test
    fun speedUnit_canBeChanged() {
        compose.onNodeWithText("Speed unit").performScrollTo().performClick()
        compose.onNodeWithText("Kilometres per hour").performClick()
        assertEquals(AppSettings(speedUnit = SpeedUnit.KilometresPerHour), settings)
    }

    @Test
    fun onlineMap_canBeTurnedOff() {
        compose.onNodeWithText("Online map").performScrollTo().assertIsOn().performClick()
        compose.onNodeWithText("Online map").assertIsOff()
        assertEquals(AppSettings(onlineMap = false), settings)
    }

    @Test
    fun deletingEverything_asksFirst() {
        compose.onNodeWithText("Delete all my data").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(0, deletions)

        compose.onNodeWithText("Delete all my data").performClick()
        compose.onNodeWithText("Delete everything").performClick()
        assertEquals(1, deletions)
    }

    @Test
    fun credits_nameTheirSourcesAndBackReturns() {
        compose.onNodeWithText("Data and credits").performScrollTo().performClick()
        compose.onNodeWithText("Not for navigation").assertIsDisplayed()
        compose.onNodeWithText("© OpenStreetMap contributors, under the Open Database License. Schema © OpenMapTiles", substring = true).assertExists()
        compose.onNodeWithText("GeoNames, CC BY 4.0", substring = true).assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Theme").assertExists()
    }
}
