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
        compose.setContent { OfflineChip(onlyOverview = true, onClick = {}) }

        compose.onNodeWithText("Offline · overview only here").assertIsDisplayed()
    }

    @Test
    fun chipIsShortWhereDetailIsSaved() {
        compose.setContent { OfflineChip(onlyOverview = false, onClick = {}) }

        compose.onNodeWithText("Offline").assertIsDisplayed()
    }
}
