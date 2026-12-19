package com.maritime.app.places

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maritime.app.map.ZoneTime
import com.maritime.app.ui.theme.MariTimeTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val noActions = PlaceActions({}, {}, { _, _ -> }, {})

    @Test
    fun emptyState_offersAddPlace_andTheButtonCallsBack() {
        var added = 0
        compose.setContent {
            MariTimeTheme { PlacesScreen(PlacesUiState.Empty, Instant.EPOCH, 0, noActions, onAddPlace = { added++ }) }
        }

        compose.onNodeWithText("Add a place to see its time here").assertIsDisplayed()
        compose.onNodeWithText("Add place").performClick()

        assertEquals(1, added)
    }

    private val manila = ZoneTime("Asia/Manila", 28800, "PST", false, null)
    private val kiritimati = ZoneTime("Pacific/Kiritimati", 50400, "+14", false, null)

    private fun row(id: Long, name: String, zone: ZoneTime?, up: Boolean = false, down: Boolean = false) =
        PlaceRow(SavedPlace(id, name, 0.0, 0.0, zone?.zone ?: "X/Y", null, id.toInt(), Instant.EPOCH), zone, up, down)

    private fun content(vararg rows: PlaceRow) = PlacesUiState.Content(listOf(PlaceSection(null, null, rows.toList())))

    @Test
    fun rows_showTimeZoneAndDifference_atDoubleTextSize() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                MariTimeTheme {
                    PlacesScreen(
                        content(row(1, "Manila", manila), row(2, "Kiritimati", kiritimati)),
                        Instant.parse("2026-12-19T12:00:00Z"),
                        0,
                        noActions,
                        onAddPlace = {},
                        is24Hour = true,
                    )
                }
            }
        }

        compose.onNodeWithText("Places").assertIsDisplayed()
        compose.onNodeWithText("20:00").assertIsDisplayed()
        compose.onNodeWithText("8 h ahead of your device").assertIsDisplayed()
        compose.onNodeWithText("UTC+8 · PST").assertIsDisplayed()
        compose.onNodeWithText("Asia/Manila").assertIsDisplayed()
        compose.onAllNodesWithText("Tomorrow").assertCountEquals(1)
    }

    @Test
    fun aRowOnTheNextDay_saysTomorrow() {
        compose.setContent {
            MariTimeTheme {
                PlacesScreen(
                    content(row(2, "Kiritimati", kiritimati)),
                    Instant.parse("2026-12-19T12:00:00Z"),
                    0,
                    noActions,
                    onAddPlace = {},
                    is24Hour = true,
                )
            }
        }

        compose.onNodeWithText("02:00").assertIsDisplayed()
        compose.onNodeWithText("Tomorrow").assertIsDisplayed()
    }

    @Test
    fun aRowWithoutZoneData_showsUtcAndAWarning() {
        compose.setContent {
            MariTimeTheme {
                PlacesScreen(content(row(3, "Lost", null)), Instant.parse("2026-12-19T12:00:00Z"), 0, noActions, onAddPlace = {}, is24Hour = true)
            }
        }

        compose.onNodeWithText("12:00").assertIsDisplayed()
        compose.onNodeWithText("No time zone data for this place. Showing UTC.").assertIsDisplayed()
    }

    @Test
    fun overflowMenu_offersEveryAction_andMoveUpIsOffAtTheTop() {
        var moved: Pair<Long, Boolean>? = null
        compose.setContent {
            MariTimeTheme {
                PlacesScreen(
                    content(row(1, "Manila", manila, up = false, down = true)),
                    Instant.parse("2026-12-19T12:00:00Z"),
                    0,
                    PlaceActions({}, {}, { id, up -> moved = id to up }, {}),
                    onAddPlace = {},
                    is24Hour = true,
                )
            }
        }

        compose.onNodeWithContentDescription("Actions for Manila").performClick()
        compose.onNodeWithText("Show on map").assertIsDisplayed()
        compose.onNodeWithText("Edit").assertIsDisplayed()
        compose.onNodeWithText("Delete").assertIsDisplayed()
        compose.onNodeWithText("Move up").assertIsNotEnabled()
        compose.onNodeWithText("Move down").performClick()

        assertEquals(1L to false, moved)
    }
}
