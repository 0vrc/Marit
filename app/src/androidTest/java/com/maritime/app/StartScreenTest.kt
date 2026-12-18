package com.maritime.app

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.maritime.app.ui.theme.MariTimeTheme
import java.io.File
import java.time.ZonedDateTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val nepal = ZonedDateTime.parse("2026-12-17T02:15:00+05:45[Asia/Kathmandu]")

    @Test
    fun dark_showsDeviceZoneAndUtcOnThePreviousDay() = check("dark", darkTheme = true, fontScale = 1f)

    @Test
    fun light_showsDeviceZoneAndUtcOnThePreviousDay() = check("light", darkTheme = false, fontScale = 1f)

    @Test
    fun largeText_keepsEveryValueVisible() = check("large_text", darkTheme = true, fontScale = 2f)

    private fun check(name: String, darkTheme: Boolean, fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                MariTimeTheme(darkTheme) { StartScreen(nepal) }
            }
        }
        compose.onNodeWithText("2:15", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Asia/Kathmandu").assertIsDisplayed()
        compose.onNodeWithText("8:30", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Dec 16", substring = true).assertIsDisplayed()

        val folder = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
        File(folder, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
