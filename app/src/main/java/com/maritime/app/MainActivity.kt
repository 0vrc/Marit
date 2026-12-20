package com.maritime.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maritime.app.onboarding.WelcomeScreen
import com.maritime.app.onboarding.WelcomeViewModel
import com.maritime.app.settings.LocalAppSettings
import com.maritime.app.settings.SettingsViewModel
import com.maritime.app.settings.isDark
import com.maritime.app.shell.AppViewModel
import com.maritime.app.shell.EngineState
import com.maritime.app.shell.MariTimeApp
import com.maritime.app.ui.theme.MariTimeTheme

class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels { SettingsViewModel.Factory }
    private val welcomeViewModel: WelcomeViewModel by viewModels { WelcomeViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useBars(dark = true)
        setContent {
            // The launch background stays until the settings are read, so the light theme does not start with a dark screen of the app.
            val settings = settingsViewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            val showWelcome = welcomeViewModel.showWelcome.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = settings.theme.isDark()
            LaunchedEffect(dark) { useBars(dark) }
            CompositionLocalProvider(LocalAppSettings provides settings) {
                MariTimeTheme(dark) {
                    val engine by appViewModel.engine.collectAsStateWithLifecycle()
                    // A phone that cannot run the engine must say so before it welcomes anyone.
                    if (showWelcome && engine !is EngineState.Failed) {
                        WelcomeScreen(welcomeViewModel::start)
                    } else {
                        MariTimeApp(engine, settings = settingsViewModel)
                    }
                }
            }
        }
    }

    private fun useBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
