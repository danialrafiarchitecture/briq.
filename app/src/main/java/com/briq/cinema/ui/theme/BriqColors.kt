package com.briq.cinema.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val BriqGold = Color(0xFFFBD102)
val BriqGoldBright = Color(0xFFFFDA33)
val BriqMint = Color(0xFF91D6AC)
val BriqCoral = Color(0xFFF2A18E)

val BriqDarkColorScheme = darkColorScheme(
    primary = BriqGold,
    onPrimary = Color(0xFF000000),
    primaryContainer = BriqGold,
    onPrimaryContainer = Color(0xFF000000),
    secondary = BriqMint,
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF363636),
    onSecondaryContainer = Color(0xFFF4F4EF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4EF),
    surface = Color(0xFF111111),
    onSurface = Color(0xFFF4F4EF),
    surfaceVariant = Color(0xFF171717),
    onSurfaceVariant = Color(0xFFA2A49C),
    outline = Color(0xFF282A25),
    error = BriqCoral,
    onError = Color(0xFF191A18),
)

val BriqLightColorScheme = lightColorScheme(
    primary = Color(0xFF806400),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = BriqGold,
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF347454),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0DA),
    onSecondaryContainer = Color(0xFF191A18),
    background = Color(0xFFFAF8F4),
    onBackground = Color(0xFF191A18),
    surface = Color(0xFFF0EDE7),
    onSurface = Color(0xFF191A18),
    surfaceVariant = Color(0xFFF0EDE7),
    onSurfaceVariant = Color(0xFF51554B),
    outline = Color(0xFFE6E3DC),
    error = Color(0xFFB55642),
    onError = Color(0xFFFFFFFF),
)

@Immutable
data class BriqCinemaColors(
    val heroGradient: Brush = Brush.linearGradient(listOf(BriqGold, BriqGoldBright)),
    val activeDockPill: Color = Color(0xFFF4F4EF),
    val activeDockInk: Color = Color(0xFF191A18),
    val summaryCharcoalFill: Color = Color(0xFF3B3D32),
    val summaryCharcoalInk: Color = Color(0xFFEAE7D7),
    val summaryStrawFill: Color = Color.White.copy(alpha = 0.31f),
    val summaryStrawInk: Color = Color(0xFF494939),
)

val LocalBriqCinemaColors = staticCompositionLocalOf { BriqCinemaColors() }
