package com.maritime.app.onboarding

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WelcomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    /** Start and the notice stay in view and the rest can be reached, also on a small phone with the largest text. */
    @Test
    fun smallPhoneWithDoubleText_startsAndShowsTheNotice() {
        var starts = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme { WelcomeScreen({ starts++ }, Modifier.requiredSize(320.dp, 480.dp)) }
            }
        }
        compose.onNodeWithText("Not for navigation.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("The world map, search", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start").assertIsDisplayed().performClick()
        assertEquals(1, starts)
    }
}
