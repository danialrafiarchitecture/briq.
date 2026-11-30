package com.briq.cinema.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalBriqReduceMotion = staticCompositionLocalOf { false }

@Composable
fun BriqMotionPolicy(content: @Composable () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    fun isReduced(): Boolean =
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    var reduceMotion by remember { mutableStateOf(isReduced()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduceMotion = isReduced()
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalBriqReduceMotion provides reduceMotion, content = content)
}

@Composable
fun BriqTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) BriqDarkColorScheme else BriqLightColorScheme
    val cinemaColors = if (darkTheme) {
        BriqCinemaColors(
            activeDockPill = Color(0xFFF4F4EF),
            activeDockInk = Color(0xFF191A18),
        )
    } else {
        BriqCinemaColors(
            activeDockPill = Color(0xFF191A18),
            activeDockInk = Color(0xFFFAF8F4),
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BriqTypography,
    ) {
        CompositionLocalProvider(LocalBriqCinemaColors provides cinemaColors) {
            BriqMotionPolicy(content = content)
        }
    }
}
