package com.maritime.app.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.places.SavedPlace
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf<SearchUiState>(SearchUiState.Idle())
    private val queries = mutableListOf<String>()
    private val picks = mutableListOf<SearchPick>()

    private fun show() = compose.setContent { MariTimeTheme { SearchScreen(state, { queries += it }, { picks += it }, {}) } }

    @Test
    fun typingSearches_andClearStartsOver() {
        show()
        val field = compose.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performTextInput("cebu")
        compose.runOnIdle { assertEquals("cebu", queries.last()) }
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.runOnIdle { assertEquals("", queries.last()) }
    }

    @Test
    fun savedPlacesPortsAndCountriesCanBePicked() {
        val home = SavedPlace(1, "Home", 1.0, 2.0, "Etc/UTC", null, 0, Instant.EPOCH)
        state = SearchUiState.Results(
            listOf(home),
            listOf(
                IndexedPlace(PlaceKind.Port, "Batangas", "", "PH", 13.75, 121.05),
                IndexedPlace(PlaceKind.Country, "Fiji", "", "FJ", -17.8, 177.9),
            ),
        )
        show()
        compose.onNodeWithText("Saved place").assertIsDisplayed()
        compose.onNodeWithText("Port · Philippines", substring = true).performClick()
        compose.onNodeWithText("Fiji").performClick()
        assertEquals(listOf(SearchPick("Batangas", 13.75, 121.05), SearchPick("Fiji", -17.8, 177.9, isCountry = true)), picks)
    }

    @Test
    fun coordinatesOfferThePoint() {
        state = SearchUiState.Coordinates(10.315666, -123.8854)
        show()
        compose.onNodeWithText("10°18.94′ N, 123°53.12′ W").performClick()
        assertEquals(listOf(SearchPick(null, 10.315666, -123.8854)), picks)
    }

    @Test
    fun noMatchAndMissingDataSaySo() {
        state = SearchUiState.Results(emptyList(), emptyList())
        show()
        compose.onNodeWithText("No match.", substring = true).assertIsDisplayed()
        state = SearchUiState.Results(emptyList(), null)
        compose.onNodeWithText("Search data is missing. Reinstall the app.").assertIsDisplayed()
    }

    private val recent = listOf(SearchPick("Batangas", 13.75, 121.05), SearchPick(null, 10.5, -20.0))

    @Test
    fun recentPicksAreListedAboveTheHelp_pickedAndCleared() {
        var cleared = 0
        state = SearchUiState.Idle(recent)
        compose.setContent { MariTimeTheme { SearchScreen(state, {}, { picks += it }, {}, onClearRecent = { cleared++ }) } }
        compose.onNodeWithText("Recent").assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText("Batangas").performClick()
        compose.onNodeWithText("Go to this point").performClick()
        assertEquals(recent, picks)
        compose.onNodeWithText("Clear recent").performClick()
        assertEquals(1, cleared)
    }

    @Test
    fun noRecentsShowNoHeading() {
        show()
        compose.onNodeWithText("Recent").assertDoesNotExist()
    }

    @Test
    fun narrowAndLargeFontKeepsEverythingReachableAndAtLeast48dp() {
        state = SearchUiState.Idle(recent)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                MariTimeTheme { Box(Modifier.width(320.dp).height(480.dp)) { SearchScreen(state, {}, { picks += it }, {}) } }
            }
        }
        compose.onNodeWithText("Clear recent").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Batangas").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }
}
