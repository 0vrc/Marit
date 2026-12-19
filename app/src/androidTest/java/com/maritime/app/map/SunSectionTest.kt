package com.maritime.app.map

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The expected times are from the US Naval Observatory's tables for 2026. A time within a second or two of the half minute
 * can round the other way here, so none of these is near one.
 */
@RunWith(AndroidJUnit4::class)
class SunSectionTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(latitude: Double, longitude: Double, zone: String, at: String) {
        val now = Instant.parse(at)
        val sun = EngineSunLookup.at(latitude, longitude, zone, now)!!
        compose.setContent { MariTimeTheme { SunSection(sun, now, is24Hour = true, locale = Locale.US) } }
    }

    @Test
    fun reykjavik_showsSunriseSunsetAndEveryTwilight() {
        show(64.15, -21.94, "Atlantic/Reykjavik", "2026-12-21T12:00:00Z")
        compose.onNodeWithText("11:22").assertIsDisplayed()
        compose.onNodeWithText("15:29").assertIsDisplayed()
        compose.onNodeWithText("10:03").assertDoesNotExist()

        compose.onNodeWithText("Sun details").performClick()
        listOf("13:26", "10:03", "16:49", "08:54", "17:58", "07:54", "18:58").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun longyearbyenInJune_saysPolarDayAndListsNoTwilight() {
        show(78.22, 15.64, "Arctic/Longyearbyen", "2026-06-21T10:00:00Z")
        compose.onNodeWithText("Polar day").assertIsDisplayed()
        compose.onNodeWithText("Sun details").performClick()
        compose.onNodeWithText("Solar noon").assertIsDisplayed()
        compose.onNodeWithText("Civil twilight").assertDoesNotExist()
    }

    @Test
    fun longyearbyenInDecember_saysPolarNightAndStillListsNauticalTwilight() {
        show(78.22, 15.64, "Arctic/Longyearbyen", "2026-12-21T11:00:00Z")
        compose.onNodeWithText("Polar night").assertIsDisplayed()
        compose.onNodeWithText("Sun details").performClick()
        compose.onNodeWithText("None today").assertIsDisplayed()
        compose.onNodeWithText("10:58").assertIsDisplayed()
        compose.onNodeWithText("12:53").assertIsDisplayed()
    }

    @Test
    fun aDayWithAClockChange_showsEachTimeOnTheClockInForceThen() {
        // London springs forward at 01:00 on 29 March 2026, so midnight is UTC and sunrise is UTC+1.
        show(51.5, -0.12, "Europe/London", "2026-03-29T00:30:00Z")
        compose.onNodeWithText("06:43").assertIsDisplayed()
        compose.onNodeWithText("19:29").assertIsDisplayed()
    }
}
