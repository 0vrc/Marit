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
    fun chipReadsOfflineWorldOverviewMap() {
        compose.setContent { OfflineChip() }

        compose.onNodeWithText("Offline · world overview map").assertIsDisplayed()
    }
}
