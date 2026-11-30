package com.briq.cinema.data.preferences

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    IMAX_190("1.90:1 IMAX"),
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val autoEnterPip: Boolean = true,
    val backgroundAudio: Boolean = true,
)
