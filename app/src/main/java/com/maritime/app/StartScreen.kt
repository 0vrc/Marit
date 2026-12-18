package com.maritime.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.maritime.app.ui.theme.MariTimeTheme
import com.maritime.app.ui.theme.mapColors
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** The device's date, time and zone, updated each minute and when the user changes any of them. */
@Composable
fun rememberDeviceTime(now: () -> ZonedDateTime = ZonedDateTime::now): ZonedDateTime {
    val context = LocalContext.current
    var time by remember { mutableStateOf(now()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                time = now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        time = now()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return time
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartScreen(
    time: ZonedDateTime,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale, is24Hour) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hma"), locale)
    }
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    }
    val utc = time.withZoneSameInstant(ZoneOffset.UTC)

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Box(
            Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.mapColors.sea),
            contentAlignment = Alignment.Center,
        ) {
            Graticule(Modifier.fillMaxSize().clipToBounds())
            Text(
                text = stringResource(R.string.map_not_built),
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp),
                color = MaterialTheme.mapColors.placeLabel,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp)) {
            Text(
                text = stringResource(R.string.device_time),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = time.format(timeFormat),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.displayLarge,
                )
                Column {
                    Text(
                        text = time.format(dateFormat),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = time.zone.id,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(
                text = stringResource(R.string.utc_time, utc.format(timeFormat), utc.format(dateFormat)),
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun Graticule(modifier: Modifier = Modifier) {
    val line = MaterialTheme.mapColors.coast.copy(alpha = 0.35f)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val step = 72.dp.toPx()
        val columns = (size.width / step / 2).toInt() + 1
        val rows = (size.height / step / 2).toInt() + 1
        for (i in -columns..columns) {
            val x = center.x + (i + 0.5f) * step
            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        for (i in -rows..rows) {
            val y = center.y + (i + 0.5f) * step
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        val inner = 9.dp.toPx()
        val outer = 24.dp.toPx()
        for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
            drawLine(
                color = accent,
                start = center + Offset(dx * inner, dy * inner),
                end = center + Offset(dx * outer, dy * outer),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        drawCircle(accent, 2.5.dp.toPx())
    }
}

@Preview
@Composable
private fun StartScreenDarkPreview() {
    MariTimeTheme { StartScreen(ZonedDateTime.parse("2026-12-16T14:32:00+08:00[Asia/Manila]")) }
}

@Preview
@Composable
private fun StartScreenLightPreview() {
    MariTimeTheme(darkTheme = false) { StartScreen(ZonedDateTime.parse("2026-12-16T14:32:00+08:00[Asia/Manila]")) }
}
