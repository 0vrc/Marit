package com.maritime.app.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayersSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun eachSwitchChangesOnlyItsOwnLayer() {
        var layers by mutableStateOf(MapLayers())
        compose.setContent { LayersContent(layers, { layers = it }, {}, {}) }

        compose.onNodeWithText("Night shading").assertIsOn()
        compose.onNodeWithText("Time zone borders").assertIsOff().performClick()
        assertEquals(MapLayers(night = true, zoneBorders = true), layers)

        compose.onNodeWithText("Night shading").performClick()
        compose.onNodeWithText("Night shading").assertIsOff()
        compose.onNodeWithText("Time zone borders").assertIsOn()
    }
}
