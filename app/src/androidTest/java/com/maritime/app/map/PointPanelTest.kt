package com.maritime.app.map

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PointPanelTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-16T20:30:00Z")
    private val manila = ZoneTime("Asia/Manila", 28800, "PST", false, null)
    private fun point(zone: PointZone) = PointState(10.3157, 123.8854, zone)

    private fun show(zone: PointZone, fontScale: Float = 1f, deviceOffsetSeconds: Int = 0) = compose.setContent {
        val us = Configuration(LocalConfiguration.current).apply { setLocale(Locale.US) }
        CompositionLocalProvider(
            LocalConfiguration provides us,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            MariTimeTheme { PointPanel(point(zone), now, deviceOffsetSeconds, is24Hour = true) }
        }
    }

    @Test
    fun land_showsTimeDateOffsetZoneCoordinatesAndDifference() {
        show(PointZone.Land(manila))
        compose.onNodeWithText("04:30").assertIsDisplayed()
        compose.onNodeWithText("Thursday, December 17, 2026").assertIsDisplayed()
        compose.onNodeWithText("UTC+8 · PST").assertIsDisplayed()
        compose.onNodeWithText("Asia/Manila").assertIsDisplayed()
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ E").assertIsDisplayed()
        compose.onNodeWithText("8 h ahead of this device").assertIsDisplayed()
    }

    @Test
    fun nautical_showsTheOffsetAndNeverTheInvertedEtcName() {
        show(PointZone.Nautical(ZoneTime("Etc/GMT-8", 28800, null, false, null)))
        compose.onNodeWithText("04:30").assertIsDisplayed()
        compose.onNodeWithText("UTC+8").assertIsDisplayed()
        compose.onNodeWithText("Nautical zone (estimate)").assertIsDisplayed()
        compose.onNodeWithText("Etc/GMT-8").assertDoesNotExist()
    }

    @Test
    fun overlapping_showsEveryCandidateWithItsOwnTime() {
        show(
            PointZone.Overlapping(
                listOf(
                    ZoneTime("Asia/Kolkata", 19800, "IST", false, null),
                    ZoneTime("Asia/Kathmandu", 20700, "+0545", false, null),
                ),
            ),
        )
        compose.onNodeWithText("Several time zones apply here").assertIsDisplayed()
        compose.onNodeWithText("02:00").assertIsDisplayed()
        compose.onNodeWithText("Asia/Kolkata").assertIsDisplayed()
        compose.onNodeWithText("02:15").assertIsDisplayed()
        compose.onNodeWithText("Asia/Kathmandu").assertIsDisplayed()
    }

    @Test
    fun unresolved_saysThereIsNoZoneData() {
        show(PointZone.Unresolved)
        compose.onNodeWithText("No time zone data here").assertIsDisplayed()
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ E").assertIsDisplayed()
    }

    @Test
    fun looking_showsAQuietPlaceholder() {
        show(PointZone.Looking)
        compose.onNodeWithText("--:--").assertIsDisplayed()
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ E").assertIsDisplayed()
    }

    @Test
    fun toggle_collapsesToOneLineAndExpandsAgain() {
        show(PointZone.Land(manila))

        compose.onNodeWithContentDescription("Collapse point details").performClick()
        compose.onNodeWithText("Thursday, December 17, 2026").assertDoesNotExist()
        compose.onNodeWithText("04:30  UTC+8  Asia/Manila").assertIsDisplayed()

        compose.onNodeWithContentDescription("Expand point details").performClick()
        compose.onNodeWithText("Thursday, December 17, 2026").assertIsDisplayed()
    }

    @Test
    fun largeText_keepsEveryValueVisible() {
        show(PointZone.Land(manila), fontScale = 2f)
        compose.onNodeWithText("04:30").assertIsDisplayed()
        compose.onNodeWithText("Asia/Manila").assertIsDisplayed()
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ E").assertIsDisplayed()
        compose.onNodeWithText("8 h ahead of this device").assertIsDisplayed()
    }
}
