package com.maritime.app.licences

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.maritime.app.ui.theme.MariTimeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LicencesScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var closed = 0

    @Test
    fun shippedFile_namesTheLibrariesThatShip() {
        val book = InstrumentationRegistry.getInstrumentation().targetContext.assets.open(LICENCE_ASSET)
            .bufferedReader().use(LicenceBook::parse)
        val names = book.libraries.map { it.name }
        assertTrue(names.any { it.startsWith("org.maplibre.gl:android-sdk-opengl") })
        assertTrue("jiff" in names)
        assertTrue("uniffi" in names)
        val uniffi = book.libraries.first { it.name == "uniffi" }
        assertTrue(book.textsOf(uniffi).single().body.contains("Mozilla Public License"))
        assertTrue(book.libraries.all { book.textsOf(it).size == it.textIds.size && it.textIds.isNotEmpty() })
    }

    @Test
    fun openingALibrary_showsItsText_andBackReturnsToTheList() {
        compose.setContent { MariTimeTheme { LicencesScreen(onClose = { closed++ }) } }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("jiff"))
        compose.onNodeWithText("jiff").performClick()
        compose.onNodeWithText("Licence").assertIsDisplayed()
        compose.onNodeWithText("Version 1.1.1, Unlicense OR MIT").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Permission is hereby granted", substring = true))

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Software licences").assertIsDisplayed()
        assertEquals(0, closed)
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun narrowScreenWithDoubleText_stillShowsTheTitleAndRows() {
        compose.setContent {
            MariTimeTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    LicencesScreen(onClose = {}, modifier = Modifier.width(320.dp))
                }
            }
        }
        compose.onNodeWithText("Software licences").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("jiff"))
        compose.onNodeWithText("jiff").performClick()
        compose.onNodeWithText("Version 1.1.1, Unlicense OR MIT").assertIsDisplayed()
    }
}
