package com.briq.cinema.player.media3

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.briq.cinema.player.model.FramingMode

@OptIn(UnstableApi::class)
@Composable
fun Media3PlayerView(
    engine: Media3PlayerEngine,
    framingMode: FramingMode,
    zoomScale: Float,
    modifier: Modifier = Modifier,
) {
    val media3State by engine.state.collectAsStateWithLifecycle()
    val videoAspect = if (media3State.videoWidth > 0 && media3State.videoHeight > 0) {
        (media3State.videoWidth.toFloat() * media3State.pixelWidthHeightRatio) /
            media3State.videoHeight.toFloat()
    } else {
        0f
    }

    val contentScale = when (framingMode) {
        FramingMode.FIT,
        FramingMode.IMAX_190,
        FramingMode.ZOOM -> ContentScale.Fit
        FramingMode.FILL -> ContentScale.Crop
    }

    val effectiveScale = when (framingMode) {
        FramingMode.FIT,
        FramingMode.FILL -> 1f
        FramingMode.IMAX_190 -> if (videoAspect > 1.96f) {
            (videoAspect / 1.90f).coerceIn(1f, 1.45f)
        } else {
            1f
        }
        FramingMode.ZOOM -> zoomScale.coerceIn(1f, 2f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        ContentFrame(
            player = engine.player,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = effectiveScale
                    scaleY = effectiveScale
                },
            surfaceType = SURFACE_TYPE_SURFACE_VIEW,
            contentScale = contentScale,
            shutter = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            },
        )
    }
}
