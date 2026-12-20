package com.maritime.app.map

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineChipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun chipSaysWhenThereIsNoDetail() {
        compose.setContent { OfflineChip(lacksDetail = true, turnedOff = false, onClick = {}) }

        compose.onNodeWithText("Offline · no detail here").assertIsDisplayed()
    }

    @Test
    fun chipIsShortWhereDetailIsSaved() {
        compose.setContent { OfflineChip(lacksDetail = false, turnedOff = false, onClick = {}) }

        compose.onNodeWithText("Offline").assertIsDisplayed()
    }

    @Test
    fun chipSaysWhenTheUserTurnedTheOnlineMapOff() {
        compose.setContent { OfflineChip(lacksDetail = true, turnedOff = true, onClick = {}) }

        compose.onNodeWithText("Online map off · no detail here").assertIsDisplayed()
    }
}
