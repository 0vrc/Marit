package com.maritime.app.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapStyleTest {
    @get:Rule
    val compose = createComposeRule()

    private fun styleLoads(dark: Boolean): Boolean {
        val loaded = AtomicBoolean(false)
        compose.setContent {
            MapHost(
                MapViewModel.INITIAL_CAMERA, {}, {}, dark = dark, now = Instant.now(), commands = emptyFlow(), onCommand = {},
                onStyleLoaded = { loaded.set(true) },
            )
        }
        return runCatching { compose.waitUntil(timeoutMillis = 30_000) { loaded.get() } }.isSuccess
    }

    @Test
    fun darkStyle_loadsFromTheBundledAssets() = assertTrue("dark style finished loading", styleLoads(dark = true))

    @Test
    fun lightStyle_loadsFromTheBundledAssets() = assertTrue("light style finished loading", styleLoads(dark = false))
}
