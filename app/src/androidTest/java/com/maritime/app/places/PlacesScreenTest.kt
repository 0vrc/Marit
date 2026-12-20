package com.maritime.app.places

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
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
        compose.onNodeWithText("UTC+8 · PST · Asia/Manila").assertIsDisplayed()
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

    private fun inWindow(width: Int, fontScale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            MariTimeTheme { Box(Modifier.requiredSize(width.dp, 800.dp)) { content() } }
        }
    }

    private val noon = Instant.parse("2026-12-19T12:00:00Z")

    @Test
    fun onAWideWindow_cardsStopAt640dp() {
        inWindow(1280) {
            PlacesScreen(content(row(1, "Manila", manila)), noon, 0, noActions, onAddPlace = {}, is24Hour = true)
        }
        compose.onNodeWithText("Manila").assertWidthAtMost(640.dp)
    }

    @Test
    fun onASmallWindowAtDoubleText_nothingIsCut() {
        inWindow(320, fontScale = 2f) {
            PlacesScreen(
                content(
                    row(1, "A very long harbour name that must wrap onto several lines", kiritimati),
                    row(2, "Lost", null),
                ),
                noon, 0, noActions, onAddPlace = {}, is24Hour = true,
            )
        }
        compose.assertNoCutText(320)
        compose.onNodeWithText("Tomorrow").assertIsDisplayed()
    }

    @Test
    fun every_actionTargetIsAtLeast48dp() {
        inWindow(320) { PlacesScreen(content(row(1, "Manila", manila)), noon, 0, noActions, onAddPlace = {}, is24Hour = true) }
        listOf("Actions for Manila", "Compare times", "Add place", "Settings").forEach {
            compose.onNodeWithContentDescription(it).assertTouchTargetAtLeast(48)
        }
    }

    @Test
    fun with200Places_theLastOneScrollsIntoViewAndTalkBackCanMoveIt() {
        var moved: Pair<Long, Boolean>? = null
        inWindow(411) {
            PlacesScreen(
                content(*Array(200) { row(it + 1L, "Place ${it + 1}", manila, up = true, down = it < 199) }),
                noon, 0, PlaceActions({}, {}, { id, up -> moved = id to up }, {}), onAddPlace = {}, is24Hour = true,
            )
        }
        compose.onNode(hasScrollAction()).performScrollToIndex(199)
        val last = compose.onNodeWithText("Place 200").assertIsDisplayed().fetchSemanticsNode()
        val labels = last.config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(listOf("Move up"), labels)
        compose.runOnUiThread { last.config[SemanticsActions.CustomActions].first().action() }

        assertEquals(200L to true, moved)
    }
}
