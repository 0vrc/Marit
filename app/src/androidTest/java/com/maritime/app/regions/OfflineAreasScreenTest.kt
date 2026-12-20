package com.maritime.app.regions

import com.maritime.app.places.assertNoCutText
import com.maritime.app.places.assertWidthAtMost
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineAreasScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private val actions = AreaActions(
        onPause = { calls += "pause $it" },
        onResume = { calls += "resume $it" },
        onDelete = { calls += "delete $it" },
        onShowOnMap = { calls += "show ${it.id}" },
        onChooseArea = { calls += "choose" },
        onClearCache = { calls += "clear" },
        onTurnOnMap = { calls += "turn on" },
    )

    private fun area(status: AreaStatus) =
        OfflineArea("a", "Cebu City", RegionDetail.Full, RegionBounds(10.25, 123.85, 10.35, 123.95), 20, 58, 1_500_000, status)

    private fun show(vararg areas: OfflineArea, online: Boolean = true, onlineMap: Boolean = true) = compose.setContent {
        val us = Configuration(LocalConfiguration.current).apply { setLocale(Locale.US) }
        CompositionLocalProvider(LocalConfiguration provides us) {
            MariTimeTheme { OfflineAreasScreen(areas.toList(), 2_000_000, online, onlineMap, actions, onClose = {}) }
        }
    }

    @Test
    fun withoutAreas_offersToChooseOne() {
        show()
        compose.onNodeWithText("Download an area before you lose signal").assertIsDisplayed()
        compose.onNodeWithText("Choose area").performClick()
        assertEquals(listOf("choose"), calls)
    }

    @Test
    fun downloading_showsProgressAndCanBePaused() {
        show(area(AreaStatus.Downloading))
        compose.onNodeWithText("20 of 58 tiles, 1.5 MB").assertIsDisplayed()
        compose.onNodeWithText("Waiting for the internet. It goes on by itself.").assertDoesNotExist()
        compose.onNodeWithText("Pause").performClick()
        assertEquals(listOf("pause a"), calls)
    }

    @Test
    fun downloadingOffline_saysItIsWaiting() {
        show(area(AreaStatus.Downloading), online = false)
        compose.onNodeWithText("Waiting for the internet. It goes on by itself.").assertIsDisplayed()
    }

    @Test
    fun withTheOnlineMapOff_saysWhyNothingDownloads() {
        show(area(AreaStatus.Downloading), onlineMap = false)
        compose.onNodeWithText("Nothing downloads while the online map is off.").assertIsDisplayed()
        compose.onNodeWithText("Turn on").performClick()
        assertEquals(listOf("turn on"), calls)
    }

    @Test
    fun paused_canBeResumed() {
        show(area(AreaStatus.Paused))
        compose.onNodeWithText("Paused at 20 of 58 tiles, 1.5 MB").assertIsDisplayed()
        compose.onNodeWithText("Resume").performClick()
        assertEquals(listOf("resume a"), calls)
    }

    @Test
    fun sizeLimit_explainsItselfAndOffersNoResume() {
        show(area(AreaStatus.SizeLimit))
        compose.onNodeWithText("One download can hold 50 MB.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Resume").assertDoesNotExist()
    }

    @Test
    fun storage_isTotalledAndClearingAsksFirst() {
        show(area(AreaStatus.Complete))
        compose.onNodeWithText("Map files take 3.5 MB").assertIsDisplayed()
        compose.onNodeWithText("Areas 1.5 MB, viewed map 2 MB").assertIsDisplayed()
        compose.onNodeWithText("Clear viewed").performClick()
        compose.onNodeWithText("Your saved areas stay.", substring = true).assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
        compose.onAllNodesWithText("Clear viewed")[1].performClick()
        assertEquals(listOf("clear"), calls)
    }

    @Test
    fun delete_asksFirst() {
        show(area(AreaStatus.Complete))
        compose.onNodeWithText("Saved, 1.5 MB").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete Cebu City?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun onAWideWindow_cardsStopAt640dp() {
        compose.setContent {
            MariTimeTheme {
                Box(Modifier.requiredSize(1280.dp, 800.dp)) { OfflineAreasScreen(listOf(area(AreaStatus.Complete)), 2_000_000, true, true, actions, onClose = {}) }
            }
        }
        compose.onNodeWithText("Cebu City").assertWidthAtMost(640.dp)
    }

    @Test
    fun aCardReadsAsOneUnit_andNothingIsCutAtDoubleTextOn320dp() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme {
                    Box(Modifier.requiredSize(320.dp, 800.dp)) {
                        OfflineAreasScreen(listOf(area(AreaStatus.SizeLimit)), 2_000_000, true, true, actions, onClose = {})
                    }
                }
            }
        }
        compose.assertNoCutText(320)
        // One node holds the name and the state, and the buttons stay apart.
        compose.onNode(hasText("Cebu City") and hasText("One download", substring = true)).assertExists()
        compose.onNodeWithText("Delete").assertHasClickAction()
    }
}
