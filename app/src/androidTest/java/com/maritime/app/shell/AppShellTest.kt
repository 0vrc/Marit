package com.maritime.app.shell

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.maritime.app.map.EngineZoneLookup
import com.maritime.app.places.PlaceDraft
import com.maritime.app.places.PlacesDatabase
import com.maritime.app.places.PlacesRepository
import com.maritime.app.places.PlacesViewModel
import com.maritime.app.position.FakeLocationSource
import com.maritime.app.position.FakeOperationalTimeStore
import com.maritime.app.position.PositionViewModel
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Clock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val crosshair = "Selected point, at the centre of the map"

    private val places = PlacesViewModel(
        PlacesRepository(
            Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, PlacesDatabase::class.java)
                .setDriver(AndroidSQLiteDriver())
                .build(),
        ),
        EngineZoneLookup,
        Clock.systemDefaultZone(),
    )

    private val position = PositionViewModel(
        FakeLocationSource(),
        FakeOperationalTimeStore(),
        EngineZoneLookup,
        EngineZoneLookup,
        Clock.systemDefaultZone(),
    )

    // The screen titles repeat the tab names, so a tab is the clickable one.
    private fun tab(name: String) = compose.onNode(hasText(name) and hasClickAction())

    private fun show(engine: EngineState = EngineState.Ready) = compose.setContent { MariTimeTheme { MariTimeApp(engine, places = places, position = position) } }

    @Test
    fun opensOnTheMap() {
        show()
        compose.onNodeWithText("Map").assertIsSelected()
        compose.onNodeWithContentDescription(crosshair).assertIsDisplayed()
    }

    @Test
    fun eachTabShowsItsScreen() {
        show()
        tab("Places").performClick()
        tab("Places").assertIsSelected()
        compose.onNodeWithText("Add a place to see its time here").assertIsDisplayed()
        compose.onNodeWithContentDescription(crosshair).assertDoesNotExist()

        tab("Position").performClick()
        tab("Position").assertIsSelected()
        compose.onNodeWithText("Position shows the time where you are. Your location never leaves this phone.").assertIsDisplayed()
    }

    @Test
    fun backFromAnotherTabReturnsToTheMap() {
        show()
        tab("Position").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Map").assertIsSelected()
        compose.onNodeWithContentDescription(crosshair).assertIsDisplayed()
    }

    @Test
    fun pickingASearchResultShowsItOnTheMap() {
        show()
        tab("Places").performClick()
        compose.onNodeWithText("Add place").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("reykjavik")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Capital Region, Iceland").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Capital Region, Iceland").performClick()

        tab("Map").assertIsSelected()
        // The name appears only once the map has arrived.
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Reykjavík").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Reykjavík").assertIsDisplayed()
        compose.onNodeWithText("Atlantic/Reykjavik").assertIsDisplayed()
    }

    @Test
    fun backClosesTheSearchFirst() {
        show()
        tab("Places").performClick()
        compose.onNodeWithText("Add place").performClick()
        compose.onNodeWithContentDescription("Close search").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Close search").assertDoesNotExist()
        tab("Places").assertIsSelected()
    }

    @Test
    fun compareOpensFromPlaces_andBackReturnsToTheList() {
        show()
        places.add(PlaceDraft("Cebu", 10.3, 123.9, "Asia/Manila"), "Cebu", null)
        tab("Places").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Compare times").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Compare times").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("This device", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cebu").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Compare times").assertIsDisplayed()
        tab("Places").assertIsSelected()
    }

    @Test
    fun selectedTabSurvivesRecreation() {
        val restore = StateRestorationTester(compose)
        restore.setContent { MariTimeTheme { MariTimeApp(EngineState.Ready, places = places, position = position) } }
        tab("Places").performClick()
        restore.emulateSavedInstanceStateRestore()
        tab("Places").assertIsSelected()
        compose.onNodeWithText("Add a place to see its time here").assertIsDisplayed()
    }

    @Test
    fun tabsWorkAtDoubleTextSize() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme { MariTimeApp(EngineState.Ready, places = places, position = position) }
            }
        }
        tab("Position").performClick()
        tab("Position").assertIsSelected()
    }

    @Test
    fun engineFailureBlocksTheApp() {
        show(EngineState.Failed("java.lang.UnsatisfiedLinkError: libmaritime_ffi.so not found"))
        compose.onNodeWithText("MariTime can't start").assertIsDisplayed()
        compose.onNodeWithText("java.lang.UnsatisfiedLinkError: libmaritime_ffi.so not found").assertIsDisplayed()
        compose.onNodeWithText("Map").assertDoesNotExist()
    }
}
