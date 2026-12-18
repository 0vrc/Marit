package com.maritime.app.shell

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.ui.theme.MariTimeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val crosshair = "Selected point, at the centre of the map"

    private fun show(engine: EngineState = EngineState.Ready) = compose.setContent { MariTimeTheme { MariTimeApp(engine) } }

    @Test
    fun opensOnTheMap() {
        show()
        compose.onNodeWithText("Map").assertIsSelected()
        compose.onNodeWithContentDescription(crosshair).assertIsDisplayed()
    }

    @Test
    fun eachTabShowsItsScreen() {
        show()
        compose.onNodeWithText("Places").performClick()
        compose.onNodeWithText("Places").assertIsSelected()
        compose.onNodeWithText("Saved places aren't built yet.").assertIsDisplayed()
        compose.onNodeWithContentDescription(crosshair).assertDoesNotExist()

        compose.onNodeWithText("Position").performClick()
        compose.onNodeWithText("Position").assertIsSelected()
        compose.onNodeWithText("The position panel isn't built yet.").assertIsDisplayed()
    }

    @Test
    fun backFromAnotherTabReturnsToTheMap() {
        show()
        compose.onNodeWithText("Position").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Map").assertIsSelected()
        compose.onNodeWithContentDescription(crosshair).assertIsDisplayed()
    }

    @Test
    fun selectedTabSurvivesRecreation() {
        val restore = StateRestorationTester(compose)
        restore.setContent { MariTimeTheme { MariTimeApp(EngineState.Ready) } }
        compose.onNodeWithText("Places").performClick()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Places").assertIsSelected()
        compose.onNodeWithText("Saved places aren't built yet.").assertIsDisplayed()
    }

    @Test
    fun tabsWorkAtDoubleTextSize() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme { MariTimeApp(EngineState.Ready) }
            }
        }
        compose.onNodeWithText("Position").performClick()
        compose.onNodeWithText("Position").assertIsSelected()
    }

    @Test
    fun engineFailureBlocksTheApp() {
        show(EngineState.Failed("java.lang.UnsatisfiedLinkError: libmaritime_ffi.so not found"))
        compose.onNodeWithText("MariTime can't start").assertIsDisplayed()
        compose.onNodeWithText("java.lang.UnsatisfiedLinkError: libmaritime_ffi.so not found").assertIsDisplayed()
        compose.onNodeWithText("Map").assertDoesNotExist()
    }
}
