package com.maritime.app.places

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.map.ZoneTime
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompareScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun zone(id: String, offset: Int) = ZoneTime(id, offset, null, false, null)

    private val state = CompareUiState(
        Instant.parse("2026-12-20T10:00:00Z"),
        listOf(
            CompareRow(CompareLabel.Device, listOf(zone("Etc/UTC", 0))),
            CompareRow(CompareLabel.Place(1, "Delhi"), listOf(zone("Asia/Kolkata", 19_800))),
            CompareRow(CompareLabel.Place(2, "Kathmandu"), listOf(zone("Asia/Kathmandu", 20_700))),
        ),
    )

    private fun show(fontScale: Float = 1f) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            MariTimeTheme { CompareScreen(state, Instant.parse("2026-12-20T10:20:00Z"), onClose = {}, is24Hour = true) }
        }
    }

    @Test
    fun theSliderMovesEveryRow_andNowComesBack() {
        show()
        compose.onNodeWithText("15:50", substring = true).assertIsDisplayed()
        compose.onNodeWithText("16:05", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Back to now").assertIsNotEnabled()

        // 38 quarter hours after 10:00 is 19:30.
        compose.onNodeWithContentDescription("Time to compare").performSemanticsAction(SemanticsActions.SetProgress) { it(38f) }
        compose.onNodeWithText("01:00", substring = true).assertIsDisplayed()
        compose.onNodeWithText("01:15", substring = true).assertIsDisplayed()
        compose.onNodeWithText("In 9 h 10 min").assertIsDisplayed()
        compose.onNodeWithContentDescription("Time to compare")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "19:30"))

        compose.onNodeWithText("Back to now").performClick()
        compose.onNodeWithText("15:50", substring = true).assertIsDisplayed()
    }

    @Test
    fun timesStayReadableAtDoubleTextSize() {
        show(fontScale = 2f)
        compose.onNodeWithText("10:20", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Back to now").assertIsDisplayed()
    }

    @Test
    fun onASmallWindowAtDoubleText_nothingIsCut() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme {
                    Box(Modifier.requiredSize(320.dp, 800.dp)) {
                        CompareScreen(state, Instant.parse("2026-12-20T10:20:00Z"), onClose = {}, is24Hour = true)
                    }
                }
            }
        }
        compose.assertNoCutText(320)
    }

    @Test
    fun onAWideWindow_rowsStopAt640dp() {
        compose.setContent {
            MariTimeTheme {
                Box(Modifier.requiredSize(1280.dp, 800.dp)) {
                    CompareScreen(state, Instant.parse("2026-12-20T10:20:00Z"), onClose = {}, is24Hour = true)
                }
            }
        }
        compose.onNodeWithText("Delhi").assertWidthAtMost(640.dp)
    }

    @Test
    fun eachBar_saysDayOrNightInWords_andIsAtLeast48dpTall() {
        show()
        val day = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Day at this time")
        compose.onAllNodes(day, useUnmergedTree = true).assertCountEquals(3)[0].assertHeightIsAtLeast(48.dp)

        // 38 quarter hours after 10:00 is 19:30, after 18:00 everywhere here.
        compose.onNodeWithContentDescription("Time to compare").performSemanticsAction(SemanticsActions.SetProgress) { it(38f) }
        val night = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Night at this time")
        compose.onAllNodes(night, useUnmergedTree = true).assertCountEquals(3)
    }
}
