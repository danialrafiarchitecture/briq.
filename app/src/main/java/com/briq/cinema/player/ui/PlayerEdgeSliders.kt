package com.briq.cinema.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val EdgeSliderPillSurface = Color(0xFF111111).copy(alpha = 0.84f)
private val EdgeSliderOutline = Color(0xFF282A25)
private val EdgeSliderTrackBg = Color(0xFF2F312B)
private val EdgeSliderTextPrimary = Color(0xFFF4F4EF)

private const val MIN_BRIGHTNESS = 0.05f
private const val PILL_AUTO_HIDE_DELAY_MS = 1_200L

@Composable
fun PlayerEdgeSliders(
    isInPipMode: Boolean,
    isOverlayBlocked: Boolean,
    onBrightnessChange: (Float) -> Unit,
    getCurrentBrightness: () -> Float,
    onVolumeChange: (Float) -> Unit,
    getCurrentVolume: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (isInPipMode || isOverlayBlocked) return

    val latestOnBrightnessChange by rememberUpdatedState(onBrightnessChange)
    val latestGetCurrentBrightness by rememberUpdatedState(getCurrentBrightness)
    val latestOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val latestGetCurrentVolume by rememberUpdatedState(getCurrentVolume)

    var brightnessFraction by remember { mutableFloatStateOf(0.5f) }
    var isDraggingBrightness by remember { mutableStateOf(false) }
    var showBrightnessPill by remember { mutableStateOf(false) }
    var brightnessDragNonce by remember { mutableIntStateOf(0) }

    var volumeFraction by remember { mutableFloatStateOf(0.5f) }
    var isDraggingVolume by remember { mutableStateOf(false) }
    var showVolumePill by remember { mutableStateOf(false) }
    var volumeDragNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(isDraggingBrightness, brightnessDragNonce) {
        if (!isDraggingBrightness && showBrightnessPill) {
            delay(PILL_AUTO_HIDE_DELAY_MS)
            showBrightnessPill = false
        }
    }

    LaunchedEffect(isDraggingVolume, volumeDragNonce) {
        if (!isDraggingVolume && showVolumePill) {
            delay(PILL_AUTO_HIDE_DELAY_MS)
            showVolumePill = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Left edge vertical swipe strip: Brightness (0.05f..1.0f)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(vertical = 84.dp)
                .width(52.dp)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            brightnessFraction = latestGetCurrentBrightness().coerceIn(MIN_BRIGHTNESS, 1f)
                            isDraggingBrightness = true
                            showBrightnessPill = true
                            brightnessDragNonce += 1
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val sensitivity = 1.0f / (size.height.toFloat().coerceAtLeast(1f) * 0.65f)
                            val next = (brightnessFraction - dragAmount * sensitivity)
                                .coerceIn(MIN_BRIGHTNESS, 1f)
                            brightnessFraction = next
                            brightnessDragNonce += 1
                            latestOnBrightnessChange(next)
                        },
                        onDragEnd = {
                            isDraggingBrightness = false
                        },
                        onDragCancel = {
                            isDraggingBrightness = false
                        },
                    )
                },
        )

        // Right edge vertical swipe strip: Media Volume (0f..1f)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(vertical = 84.dp)
                .width(52.dp)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            volumeFraction = latestGetCurrentVolume().coerceIn(0f, 1f)
                            isDraggingVolume = true
                            showVolumePill = true
                            volumeDragNonce += 1
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val sensitivity = 1.0f / (size.height.toFloat().coerceAtLeast(1f) * 0.65f)
                            val next = (volumeFraction - dragAmount * sensitivity).coerceIn(0f, 1f)
                            volumeFraction = next
                            volumeDragNonce += 1
                            latestOnVolumeChange(next)
                        },
                        onDragEnd = {
                            isDraggingVolume = false
                        },
                        onDragCancel = {
                            isDraggingVolume = false
                        },
                    )
                },
        )

        // Left-side Netflix-style translucent Brightness pill
        AnimatedVisibility(
            visible = showBrightnessPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp),
        ) {
            EdgeSliderPill(
                icon = when {
                    brightnessFraction < 0.34f -> Icons.Rounded.BrightnessLow
                    brightnessFraction < 0.67f -> Icons.Rounded.BrightnessMedium
                    else -> Icons.Rounded.BrightnessHigh
                },
                contentDescription = "Brightness",
                fraction = brightnessFraction,
            )
        }

        // Right-side Netflix-style translucent Volume pill
        AnimatedVisibility(
            visible = showVolumePill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp),
        ) {
            EdgeSliderPill(
                icon = when {
                    volumeFraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                    volumeFraction < 0.50f -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = "Volume",
                fraction = volumeFraction,
            )
        }
    }
}

@Composable
private fun EdgeSliderPill(
    icon: ImageVector,
    contentDescription: String,
    fraction: Float,
) {
    val clampedFraction = fraction.coerceIn(0f, 1f)
    val percent = (clampedFraction * 100f).roundToInt()

    Surface(
        shape = CircleShape,
        color = EdgeSliderPillSurface,
        border = BorderStroke(1.dp, EdgeSliderOutline),
        modifier = Modifier
            .width(52.dp)
            .height(190.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = EdgeSliderTextPrimary,
                modifier = Modifier.size(20.dp),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(6.dp)
                    .clip(CircleShape)
                    .background(EdgeSliderTrackBg),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction = clampedFraction)
                        .clip(CircleShape)
                        .background(BriqGold),
                )
            }

            Text(
                text = "$percent%",
                color = EdgeSliderTextPrimary,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }
    }
}
