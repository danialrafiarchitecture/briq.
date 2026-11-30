package com.briq.cinema.player.ui

import android.view.Display
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.briq.cinema.player.cast.CastUiState
import com.briq.cinema.player.cast.InAppCastDialog
import com.briq.cinema.player.display.ExternalDisplayState
import com.briq.cinema.player.media3.Media3PlaybackState
import com.briq.cinema.player.model.FramingMode
import com.briq.cinema.player.model.MediaTrackOption
import com.briq.cinema.player.model.PlaybackSource
import com.briq.cinema.ui.components.BriqCircleIconButton
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqMint
import com.briq.cinema.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private val HudGlassSurface = Color(0xFF111111).copy(alpha = 0.82f)
private val HudOutline = Color(0xFF282A25)
private val HudTextPrimary = Color(0xFFF4F4EF)
private val HudTextMuted = Color(0xFFA2A49C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerHudOverlay(
    uiState: PlayerUiState,
    media3State: Media3PlaybackState?,
    isVisible: Boolean,
    isInPipMode: Boolean,
    isFullscreen: Boolean,
    castUiState: CastUiState,
    externalDisplayState: ExternalDisplayState,
    onShow: () -> Unit,
    onHide: () -> Unit,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleExternalDisplay: (Display?) -> Unit,
    onStartCastDiscovery: () -> Unit,
    onStopCastDiscovery: () -> Unit,
    onSelectCastRoute: (String) -> Boolean,
    onDisconnectCast: () -> Unit,
    onCycleFraming: () -> Unit,
    onSelectFraming: (FramingMode) -> Unit,
    onResetZoom: () -> Unit,
    onOpenDirectStreamDialog: () -> Unit,
    onDismissDirectStreamDialog: () -> Unit,
    onConfirmDirectStream: (url: String, title: String) -> Unit,
    onOpenTrackPicker: () -> Unit,
    onDismissTrackPicker: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRewind10s: () -> Unit,
    onForward10s: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onSelectVideoTrack: (MediaTrackOption?) -> Unit,
    onSelectAudioTrack: (MediaTrackOption) -> Unit,
    onSelectSubtitleTrack: (MediaTrackOption?) -> Unit,
    externalTouchNonce: Int = 0,
    onOverlayBlockingChanged: (Boolean) -> Unit = {},
    onHudInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (isInPipMode) return

    var interactionNonce by remember { mutableIntStateOf(0) }
    val bumpInteraction = {
        interactionNonce += 1
        onHudInteraction()
    }

    var showToolsSheet by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }

    val isMedia3 = uiState.source is PlaybackSource.DirectStream
    val isAnySheetOrDialogOpen = (showToolsSheet && !isMedia3) ||
        showCastDialog ||
        uiState.showDirectStreamDialog ||
        (uiState.showTrackPicker && isMedia3 && media3State != null)

    LaunchedEffect(isAnySheetOrDialogOpen) {
        onOverlayBlockingChanged(isAnySheetOrDialogOpen)
    }

    DisposableEffect(Unit) {
        onDispose { onOverlayBlockingChanged(false) }
    }

    // Reset tools sheet if switching to Media3 native HUD
    LaunchedEffect(isMedia3) {
        if (isMedia3) {
            showToolsSheet = false
        }
    }

    // Unconditional 5s auto-hide for Media3 native HUD (never gated on uiState.isPlaying).
    // In VidyEmbed mode, BriqVidyRuntimeJs drives both Vidy's HUD and VidyMiniCapsuleHud in lockstep.
    LaunchedEffect(
        isVisible,
        isMedia3,
        isInPipMode,
        interactionNonce,
        externalTouchNonce,
        uiState.showDirectStreamDialog,
        uiState.showTrackPicker,
        showCastDialog,
    ) {
        if (
            isMedia3 &&
            isVisible &&
            !isInPipMode &&
            !uiState.showDirectStreamDialog &&
            !uiState.showTrackPicker &&
            !showCastDialog
        ) {
            delay(5_000L)
            onHide()
        }
    }

    val episodeSubtitle = when (val src = uiState.source) {
        is PlaybackSource.VidyEmbed -> when {
            src.season != null && src.episode != null -> "S${src.season} E${src.episode}"
            src.episode != null -> "Ep ${src.episode}"
            else -> null
        }
        is PlaybackSource.DirectStream -> "Direct Stream"
    }

    val media3Subtitle = when {
        castUiState.isCastConnected -> {
            val castLabel = "Casting to ${castUiState.deviceName ?: "TV"}"
            if (episodeSubtitle != null) "$episodeSubtitle • $castLabel" else castLabel
        }
        externalDisplayState.activeDisplayId != null -> {
            val extLabel = "Projecting to ${externalDisplayState.activeDisplayName ?: "External TV"}"
            if (episodeSubtitle != null) "$episodeSubtitle • $extLabel" else extLabel
        }
        else -> episodeSubtitle
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (isMedia3) {
            // DirectStream (Media3 native): briq. HUD IS the 1 HUD
            AnimatedVisibility(
                visible = isVisible && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Media3TopBar(
                        title = uiState.source.title.ifBlank { "Now Playing" },
                        subtitle = media3Subtitle,
                        isFullscreen = isFullscreen,
                        showTrackPicker = uiState.showTrackPicker,
                        isCastOrProjectingActive = castUiState.isCastConnected ||
                            externalDisplayState.activeDisplayId != null,
                        onBack = {
                            bumpInteraction()
                            onBack()
                        },
                        onOpenTrackPicker = {
                            bumpInteraction()
                            onOpenTrackPicker()
                        },
                        onOpenCastSheet = {
                            bumpInteraction()
                            showCastDialog = true
                        },
                        onOpenDirectStreamDialog = {
                            bumpInteraction()
                            onOpenDirectStreamDialog()
                        },
                        onToggleFullscreen = {
                            bumpInteraction()
                            onToggleFullscreen()
                        },
                        onEnterPip = {
                            bumpInteraction()
                            onEnterPip()
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = HudGlassSurface,
                            border = BorderStroke(1.dp, HudOutline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(
                                    FramingMode.FIT,
                                    FramingMode.FILL,
                                    FramingMode.IMAX_190,
                                ).forEach { mode ->
                                    HudFramingChip(
                                        label = mode.label,
                                        selected = uiState.framingMode == mode,
                                        onClick = {
                                            bumpInteraction()
                                            onSelectFraming(mode)
                                        },
                                    )
                                }

                                if (uiState.zoomScale > 1.01f || uiState.framingMode == FramingMode.ZOOM) {
                                    HudFramingChip(
                                        label = String.format(Locale.US, "%.1fx", uiState.zoomScale),
                                        selected = true,
                                        onClick = {
                                            bumpInteraction()
                                            onResetZoom()
                                        },
                                    )
                                }
                            }
                        }

                        if (media3State != null) {
                            Media3TransportBar(
                                state = media3State,
                                onTogglePlayPause = {
                                    bumpInteraction()
                                    onTogglePlayPause()
                                },
                                onRewind10s = {
                                    bumpInteraction()
                                    onRewind10s()
                                },
                                onForward10s = {
                                    bumpInteraction()
                                    onForward10s()
                                },
                                onSeekToMs = { pos ->
                                    bumpInteraction()
                                    onSeekToMs(pos)
                                },
                                onToggleMute = {
                                    bumpInteraction()
                                    onToggleMute()
                                },
                            )
                        }
                    }
                }
            }
        } else {
            // VidyEmbed: Vidy's native player IS the 1 HUD.
            // Floating TopCenter mini capsule is shown on tap and completely hidden after 5s.
            AnimatedVisibility(
                visible = isVisible && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp),
            ) {
                VidyMiniCapsuleHud(
                    framingMode = uiState.framingMode,
                    zoomScale = uiState.zoomScale,
                    isCastConnected = castUiState.isCastConnected,
                    isExternalDisplayActive = externalDisplayState.activeDisplayId != null,
                    onBack = {
                        bumpInteraction()
                        onBack()
                    },
                    onCycleFraming = {
                        bumpInteraction()
                        onCycleFraming()
                    },
                    onOpenCastDialog = {
                        bumpInteraction()
                        showCastDialog = true
                    },
                    onEnterPip = {
                        bumpInteraction()
                        onEnterPip()
                    },
                    onOpenMoreSheet = {
                        bumpInteraction()
                        showToolsSheet = true
                    },
                )
            }
        }

        if (showToolsSheet && !isMedia3) {
            val toolsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    bumpInteraction()
                    showToolsSheet = false
                },
                sheetState = toolsSheetState,
                containerColor = Color(0xFF111111),
                contentColor = HudTextPrimary,
            ) {
                VidyPlayerControlsSheetContent(
                    title = uiState.source.title.ifBlank { "Now Playing" },
                    subtitle = episodeSubtitle,
                    currentTimeSec = uiState.currentTimeSec,
                    framingMode = uiState.framingMode,
                    zoomScale = uiState.zoomScale,
                    onSelectFraming = { mode ->
                        bumpInteraction()
                        onSelectFraming(mode)
                    },
                    onResetZoom = {
                        bumpInteraction()
                        onResetZoom()
                    },
                    onSwitchToDirectStream = {
                        showToolsSheet = false
                        onOpenDirectStreamDialog()
                    },
                )
            }
        }

        if (showCastDialog) {
            InAppCastDialog(
                isMedia3 = isMedia3,
                castUiState = castUiState,
                externalDisplayState = externalDisplayState,
                onStartDiscovery = onStartCastDiscovery,
                onStopDiscovery = onStopCastDiscovery,
                onSelectRoute = { routeId ->
                    bumpInteraction()
                    onSelectCastRoute(routeId)
                },
                onDisconnectCast = {
                    bumpInteraction()
                    onDisconnectCast()
                },
                onToggleExternalDisplay = { display ->
                    bumpInteraction()
                    onToggleExternalDisplay(display)
                },
                onDismiss = {
                    bumpInteraction()
                    showCastDialog = false
                },
            )
        }

        if (uiState.showDirectStreamDialog) {
            DirectStreamUrlDialog(
                initialTitle = uiState.source.title,
                onDismiss = {
                    bumpInteraction()
                    onDismissDirectStreamDialog()
                },
                onConfirm = onConfirmDirectStream,
            )
        }

        if (uiState.showTrackPicker && isMedia3 && media3State != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    bumpInteraction()
                    onDismissTrackPicker()
                },
                sheetState = sheetState,
                containerColor = Color(0xFF111111),
                contentColor = HudTextPrimary,
            ) {
                TrackPickerSheetContent(
                    state = media3State,
                    onSelectVideoTrack = {
                        onSelectVideoTrack(it)
                        onDismissTrackPicker()
                    },
                    onSelectAudioTrack = {
                        onSelectAudioTrack(it)
                        onDismissTrackPicker()
                    },
                    onSelectSubtitleTrack = {
                        onSelectSubtitleTrack(it)
                        onDismissTrackPicker()
                    },
                )
            }
        }
    }
}

@Composable
private fun VidyMiniCapsuleHud(
    framingMode: FramingMode,
    zoomScale: Float,
    isCastConnected: Boolean,
    isExternalDisplayActive: Boolean,
    onBack: () -> Unit,
    onCycleFraming: () -> Unit,
    onOpenCastDialog: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val framingShortLabel = when (framingMode) {
        FramingMode.FIT -> "FIT"
        FramingMode.FILL -> "FILL"
        FramingMode.IMAX_190 -> "IMAX"
        FramingMode.ZOOM -> String.format(Locale.US, "%.1fX", zoomScale)
    }
    val isFramingHighlighted = framingMode != FramingMode.FIT
    val isCastHighlighted = isCastConnected || isExternalDisplayActive

    Surface(
        shape = CircleShape,
        color = Color(0xFF0D0D0D).copy(alpha = 0.74f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = modifier.height(38.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MiniCapsuleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = HudTextPrimary,
                onClick = onBack,
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(Color.White.copy(alpha = 0.10f)),
            )

            Surface(
                onClick = onCycleFraming,
                shape = CircleShape,
                color = if (isFramingHighlighted) BriqGold.copy(alpha = 0.16f) else Color.Transparent,
                contentColor = if (isFramingHighlighted) BriqGold else HudTextPrimary,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = "Cycle Framing",
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = framingShortLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }

            MiniCapsuleIconButton(
                icon = if (isCastHighlighted) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = "Cast to Device",
                tint = if (isCastHighlighted) BriqGold else HudTextPrimary,
                onClick = onOpenCastDialog,
            )

            MiniCapsuleIconButton(
                icon = Icons.Rounded.PictureInPictureAlt,
                contentDescription = "Picture in Picture",
                tint = HudTextPrimary,
                onClick = onEnterPip,
            )

            MiniCapsuleIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "Player Controls",
                tint = HudTextPrimary,
                onClick = onOpenMoreSheet,
            )
        }
    }
}

@Composable
private fun MiniCapsuleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = tint,
        modifier = Modifier.size(30.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun VidyPlayerControlsSheetContent(
    title: String,
    subtitle: String?,
    currentTimeSec: Long,
    framingMode: FramingMode,
    zoomScale: Float,
    onSelectFraming: (FramingMode) -> Unit,
    onResetZoom: () -> Unit,
    onSwitchToDirectStream: () -> Unit,
) {
    val bookmarkLabel = if (currentTimeSec > 0L) {
        "Bookmark: ${formatSeconds(currentTimeSec)}"
    } else {
        "Ready"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header: Title + episode + Bookmark badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "PLAYER CONTROLS",
                    color = BriqGold,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = title,
                    color = HudTextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = HudTextMuted,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (currentTimeSec > 0L) BriqMint.copy(alpha = 0.16f) else Color(0xFF1C1D1A),
                border = BorderStroke(
                    1.dp,
                    if (currentTimeSec > 0L) BriqMint.copy(alpha = 0.45f) else HudOutline,
                ),
            ) {
                Text(
                    text = bookmarkLabel,
                    color = if (currentTimeSec > 0L) BriqMint else HudTextMuted,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Screen Framing segmented control
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Screen Framing",
                    color = HudTextMuted,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
                if (zoomScale > 1.01f || framingMode == FramingMode.ZOOM) {
                    Text(
                        text = String.format(Locale.US, "Reset %.1fx Zoom", zoomScale),
                        color = BriqGold,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable(onClick = onResetZoom),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF191A17),
                border = BorderStroke(1.dp, HudOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        FramingMode.FIT,
                        FramingMode.FILL,
                        FramingMode.IMAX_190,
                    ).forEach { mode ->
                        val selected = framingMode == mode
                        Surface(
                            onClick = { onSelectFraming(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BriqGold else Color.Transparent,
                            contentColor = if (selected) Color.Black else HudTextPrimary,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text(
                                    text = mode.label,
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Secondary action: Direct Stream URL
        PlayerControlActionRow(
            icon = Icons.Rounded.Link,
            title = "Switch to Direct Stream (Media3 4K)",
            subtitle = "Play an .m3u8, .mpd, or .mp4 URL natively",
            onClick = onSwitchToDirectStream,
        )

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PlayerControlActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF191A17),
        border = BorderStroke(1.dp, if (accent) BriqMint.copy(alpha = 0.45f) else HudOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (accent) BriqMint.copy(alpha = 0.16f) else Color(0xFF232520),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (accent) BriqMint else HudTextPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = HudTextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (accent) BriqMint else HudTextMuted,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = HudTextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun Media3TopBar(
    title: String,
    subtitle: String?,
    isFullscreen: Boolean,
    showTrackPicker: Boolean,
    isCastOrProjectingActive: Boolean,
    onBack: () -> Unit,
    onOpenTrackPicker: () -> Unit,
    onOpenCastSheet: () -> Unit,
    onOpenDirectStreamDialog: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = HudGlassSurface,
        border = BorderStroke(1.dp, HudOutline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BriqCircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = HudTextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = HudTextMuted,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Track picker button
            HudPillButton(
                label = "Tracks",
                icon = Icons.Rounded.Tune,
                active = showTrackPicker,
                onClick = onOpenTrackPicker,
            )

            // Cast & Display button — ALWAYS visible in Media3 top HUD bar
            HudPillButton(
                label = "Cast",
                icon = if (isCastOrProjectingActive) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                active = isCastOrProjectingActive,
                onClick = onOpenCastSheet,
            )

            // Direct Stream URL switcher
            BriqCircleIconButton(
                icon = Icons.Rounded.Link,
                contentDescription = "Switch Direct Stream URL",
                onClick = onOpenDirectStreamDialog,
            )

            // Fullscreen toggle button
            BriqCircleIconButton(
                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                active = isFullscreen,
                onClick = onToggleFullscreen,
            )

            // Picture-in-Picture button
            BriqCircleIconButton(
                icon = Icons.Rounded.PictureInPictureAlt,
                contentDescription = "Picture in Picture",
                onClick = onEnterPip,
            )
        }
    }
}

@Composable
private fun HudPillButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) BriqGold else Color(0xFF1D1E1A),
        contentColor = if (active) Color.Black else HudTextPrimary,
        border = BorderStroke(1.dp, if (active) BriqGold else HudOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HudFramingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) BriqGold else Color.Transparent,
        contentColor = if (selected) Color.Black else HudTextPrimary,
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun Media3TransportBar(
    state: Media3PlaybackState,
    onTogglePlayPause: () -> Unit,
    onRewind10s: () -> Unit,
    onForward10s: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onToggleMute: () -> Unit,
) {
    val durationMs = state.durationMs.coerceAtLeast(0L)
    val positionMs = state.positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val sliderValue = if (isDragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = HudGlassSurface,
        border = BorderStroke(1.dp, HudOutline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatTimestamp(
                        if (isDragging) (dragFraction * durationMs).toLong() else positionMs,
                    ),
                    color = HudTextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )

                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        isDragging = true
                        dragFraction = fraction
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        if (durationMs > 0L) {
                            onSeekToMs((dragFraction * durationMs).toLong())
                        }
                    },
                    enabled = durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = BriqGold,
                        activeTrackColor = BriqGold,
                        inactiveTrackColor = Color(0xFF363636),
                    ),
                    modifier = Modifier.weight(1f),
                )

                Text(
                    text = formatTimestamp(durationMs),
                    color = HudTextMuted,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                BriqCircleIconButton(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Rewind 10 seconds",
                    onClick = onRewind10s,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = BriqGold,
                    contentColor = Color.Black,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                BriqCircleIconButton(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    onClick = onForward10s,
                )
                Spacer(modifier = Modifier.width(16.dp))
                BriqCircleIconButton(
                    icon = if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (state.isMuted) "Unmute" else "Mute",
                    onClick = onToggleMute,
                    active = state.isMuted,
                )
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DirectStreamUrlDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (url: String, title: String) -> Unit,
) {
    var streamUrl by remember { mutableStateOf("") }
    var streamTitle by remember(initialTitle) { mutableStateOf(initialTitle) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF111111),
            border = BorderStroke(1.dp, HudOutline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Play Direct Stream (Media3 4K)",
                    color = HudTextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                )
                Text(
                    text = "Paste an .m3u8, .mpd, or .mp4 URL to play natively with Media3 ExoPlayer.",
                    color = HudTextMuted,
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    label = { Text("Stream URL") },
                    placeholder = { Text("https://.../master.m3u8") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BriqGold,
                        unfocusedBorderColor = HudOutline,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary,
                        focusedLabelColor = BriqGold,
                        unfocusedLabelColor = HudTextMuted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = streamTitle,
                    onValueChange = { streamTitle = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BriqGold,
                        unfocusedBorderColor = HudOutline,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary,
                        focusedLabelColor = BriqGold,
                        unfocusedLabelColor = HudTextMuted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = HudTextMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(streamUrl, streamTitle) },
                        enabled = streamUrl.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BriqGold,
                            contentColor = Color.Black,
                        ),
                    ) {
                        Text(
                            text = "Play",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackPickerSheetContent(
    state: Media3PlaybackState,
    onSelectVideoTrack: (MediaTrackOption?) -> Unit,
    onSelectAudioTrack: (MediaTrackOption) -> Unit,
    onSelectSubtitleTrack: (MediaTrackOption?) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = "Video Quality",
                color = BriqGold,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
        item {
            TrackOptionRow(
                label = "Auto (Best Available)",
                selected = state.videoTracks.none { it.isSelected },
                onClick = { onSelectVideoTrack(null) },
            )
        }
        items(state.videoTracks, key = { "v_${it.id}" }) { option ->
            TrackOptionRow(
                label = option.label,
                selected = option.isSelected,
                onClick = { onSelectVideoTrack(option) },
            )
        }

        if (state.audioTracks.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Audio",
                    color = BriqGold,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
            items(state.audioTracks, key = { "a_${it.id}" }) { option ->
                TrackOptionRow(
                    label = option.label,
                    selected = option.isSelected,
                    onClick = { onSelectAudioTrack(option) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Subtitles",
                color = BriqGold,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
        item {
            TrackOptionRow(
                label = "Off",
                selected = state.subtitleTracks.none { it.isSelected },
                onClick = { onSelectSubtitleTrack(null) },
            )
        }
        items(state.subtitleTracks, key = { "s_${it.id}" }) { option ->
            TrackOptionRow(
                label = option.label,
                selected = option.isSelected,
                onClick = { onSelectSubtitleTrack(option) },
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) BriqGold.copy(alpha = 0.14f) else Color(0xFF171717))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) BriqGold else HudTextPrimary,
            fontFamily = InterFontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = BriqGold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatTimestamp(ms: Long): String = formatSeconds((ms / 1000L).coerceAtLeast(0L))

private fun formatSeconds(totalSecondsRaw: Long): String {
    val totalSeconds = totalSecondsRaw.coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
