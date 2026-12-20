package com.maritime.app.position

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.map.PointZone
import com.maritime.app.map.ZoneTime
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PositionScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-16T20:30:00Z")
    private val manila = ZoneTime("Asia/Manila", 28800, "PST", false, null)
    private val noShip = ShipTime(OperationalTime.NotSet, null)
    private val copied = mutableListOf<String>()
    private var allowTaps = 0

    private val actions = PositionActions(
        onAllowLocation = { allowTaps++ },
        onOpenAppSettings = {},
        onOpenLocationSettings = {},
        onSearch = {},
        onCopy = { copied += it },
        onSetShipTime = { true },
        onSettings = {},
    )

    private fun located(ageSeconds: Long) =
        PositionState.Located(Fix(10.3157, 123.8854, 12f, now.minusSeconds(ageSeconds)), PointZone.Land(manila))

    private fun show(position: PositionState, ship: ShipTime = noShip, fontScale: Float = 1f) = compose.setContent {
        val us = Configuration(LocalConfiguration.current).apply { setLocale(Locale.US) }
        CompositionLocalProvider(
            LocalConfiguration provides us,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            MariTimeTheme { PositionScreen(PositionUiState(position, ship), now, 0, actions, is24Hour = true) }
        }
    }

    private fun moving(movement: Movement) =
        PositionState.Located(Fix(10.3157, 123.8854, 12f, now), PointZone.Land(manila), movement)

    @Test
    fun moving_showsSpeedInKnotsAndCourseWithThreeDigits() {
        show(moving(Movement.Moving(5f, 87)))
        compose.onNodeWithText("9.7 kn").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("087°").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Estimated from phone GPS").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun stationary_showsADashWithWordsForTalkBack() {
        show(moving(Movement.Stationary))
        compose.onNodeWithText("Stationary").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Under 1.9 kn").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Course not available while stationary").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun oldFix_showsMovementUnknown() {
        show(located(ageSeconds = 120).copy(movement = Movement.Moving(5f, 87)))
        compose.onNodeWithText("087°").assertDoesNotExist()
        compose.onNodeWithContentDescription("Course unknown").assertExists()
    }

    @Test
    fun needsPermission_explainsAndAllowButtonCallsBack() {
        show(PositionState.NeedsPermission)
        compose.onNodeWithText("Position shows the time where you are.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Allow location").performClick()
        assertEquals(1, allowTaps)
    }

    @Test
    fun located_showsCoordinatesCopyUtcAndTheDisclaimer_withMovementUnknown() {
        show(located(ageSeconds = 4))
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ E").assertIsDisplayed()
        compose.onNodeWithText("Here · Asia/Manila").assertIsDisplayed()
        compose.onNodeWithText("04:30").assertIsDisplayed()
        compose.onNodeWithText("UTC").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy coordinates").performClick()
        assertEquals(listOf("10.31570, 123.88540"), copied)
        compose.onNodeWithText("± 12 m · Updated 4 s ago").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Old fix", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Not for navigation").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Unknown")[0].performScrollTo().assertIsDisplayed()
    }

    @Test
    fun staleFix_isLabelledInWords() {
        show(located(ageSeconds = 45))
        compose.onNodeWithText("± 12 m · Updated 45 s ago · Old fix").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun shipTimeFixedOffset_showsValueAndBasis() {
        show(located(4), ShipTime(OperationalTime.FixedOffset(19800), null))
        compose.onNodeWithText("02:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("UTC+5:30, fixed").assertIsDisplayed()
        compose.onNodeWithText("Change").assertIsDisplayed()
    }

    @Test
    fun atDoubleFontScale_timeAndOffsetAreNotCutOff() {
        show(located(4), fontScale = 2f)
        compose.onNodeWithText("04:30").assertIsDisplayed()
        compose.onNodeWithText("UTC+8 · PST").assertIsDisplayed()
        compose.onNodeWithText("Here · Asia/Manila").assertIsDisplayed()
    }
}
