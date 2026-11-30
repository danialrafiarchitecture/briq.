package com.briq.cinema.player.input

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Intercepts hardware keyboard and remote control shortcuts in the player screen.
 */
fun Modifier.playerKeyboardShortcuts(
    enabled: Boolean = true,
    onTogglePlayPause: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onCycleFramingMode: () -> Unit,
    onToggleMute: () -> Unit,
    onEscape: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (!enabled || event.type != KeyEventType.KeyDown) {
        return@onPreviewKeyEvent false
    }

    when (event.key) {
        Key.Spacebar, Key.MediaPlayPause -> {
            onTogglePlayPause()
            true
        }
        Key.DirectionLeft -> {
            onSeekBackward()
            true
        }
        Key.DirectionRight -> {
            onSeekForward()
            true
        }
        Key.DirectionUp -> {
            onVolumeUp()
            true
        }
        Key.DirectionDown -> {
            onVolumeDown()
            true
        }
        Key.F -> {
            onToggleFullscreen()
            true
        }
        Key.P -> {
            onEnterPip()
            true
        }
        Key.Z -> {
            onCycleFramingMode()
            true
        }
        Key.M -> {
            onToggleMute()
            true
        }
        Key.Escape -> {
            onEscape()
            true
        }
        else -> false
    }
}
