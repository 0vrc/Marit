package com.maritime.app

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.maritime.app.ui.theme.MariTimeTheme
import com.maritime.engine.boundaryDataVersion
import com.maritime.engine.resolveZone
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) warmUpEngine()
        val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBars, navigationBarStyle = darkBars)
        setContent {
            MariTimeTheme {
                StartScreen(rememberDeviceTime())
            }
        }
    }

    // The first zone lookup loads the boundary data, which takes about 0.1 s, so do it off the main thread.
    private fun warmUpEngine() = thread(name = "engine-warmup") {
        val start = SystemClock.elapsedRealtime()
        runCatching { resolveZone(0.0, 0.0) }
            .onSuccess { Log.i("Engine", "ready in ${SystemClock.elapsedRealtime() - start} ms, boundaries ${boundaryDataVersion()}") }
            .onFailure { Log.e("Engine", "failed to load", it) }
    }
}
