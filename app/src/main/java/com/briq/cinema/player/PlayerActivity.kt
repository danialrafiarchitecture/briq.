package com.briq.cinema.player

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.briq.cinema.data.preferences.UserPreferences
import com.briq.cinema.data.preferences.UserPreferencesRepository
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.cast.BriqCastController
import com.briq.cinema.player.cast.CastUiState
import com.briq.cinema.player.display.ExternalDisplayController
import com.briq.cinema.player.display.ExternalDisplayState
import com.briq.cinema.player.input.playerKeyboardShortcuts
import com.briq.cinema.player.media3.Media3PlayerEngine
import com.briq.cinema.player.media3.Media3PlayerView
import com.briq.cinema.player.model.FramingMode
import com.briq.cinema.player.model.PlaybackSource
import com.briq.cinema.player.pip.BriqPipHelper
import com.briq.cinema.player.service.BriqPlaybackService
import com.briq.cinema.player.ui.PlayerEdgeSliders
import com.briq.cinema.player.ui.PlayerHudOverlay
import com.briq.cinema.player.ui.PlayerViewModel
import com.briq.cinema.player.vidy.VidyWebViewController
import com.briq.cinema.player.vidy.VidyWebViewPlayer
import com.briq.cinema.ui.theme.BriqTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class PlayerActivity : FragmentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    private val viewModel: PlayerViewModel by viewModels()
    private val vidyController = VidyWebViewController()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var media3Engine: Media3PlayerEngine? = null
    private var castController: BriqCastController? = null
    private var externalDisplayController: ExternalDisplayController? = null

    private var isInPipModeState by mutableStateOf(false)
    private var isFullscreenState by mutableStateOf(true)
    private var latestPrefs: UserPreferences = UserPreferences()
    private var latestSourceRect: Rect? = null
    private var hasRequestedNotificationPermission = false
    private var pipReceiverRegistered = false
    private var isFinishingPlayer = false
    private var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Permission result handled gracefully; foreground service runs regardless */ }

    private val subtitleFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val callback = pendingFileChooserCallback
        pendingFileChooserCallback = null
        callback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

    private val pipControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BriqPipHelper.ACTION_PIP_CONTROL) return
            when (intent.getStringExtra(BriqPipHelper.EXTRA_PIP_COMMAND)) {
                BriqPipHelper.COMMAND_REWIND -> handleSeekBy(-10_000L)
                BriqPipHelper.COMMAND_TOGGLE_PLAY -> handleTogglePlayPause()
                BriqPipHelper.COMMAND_FORWARD -> handleSeekBy(10_000L)
                BriqPipHelper.COMMAND_STOP -> handleStopCommand()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureImmersiveAndHdrWindow(fullscreen = isFullscreenState)

        castController = BriqCastController(applicationContext)
        externalDisplayController = ExternalDisplayController(applicationContext)
        registerPipControlReceiver()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    exitPlayerWithSnapshot()
                }
            },
        )

        lifecycleScope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                latestPrefs = prefs
                if (prefs.backgroundAudio) {
                    requestNotificationPermissionIfNeeded()
                }
            }
        }

        viewModel.initialize(parsePlaybackSource(intent))

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val prefs by userPreferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = latestPrefs,
            )
            val castUiState = castController?.state?.collectAsStateWithLifecycle()?.value ?: CastUiState()
            val externalDisplayState = externalDisplayController?.state?.collectAsStateWithLifecycle()?.value
                ?: ExternalDisplayState()

            var hudVisible by remember { mutableStateOf(true) }
            var touchNonce by remember { mutableIntStateOf(0) }
            var isHudBlockingEdges by remember { mutableStateOf(false) }
            var playerSourceRect by remember { mutableStateOf<Rect?>(null) }
            val shortcutFocusRequester = remember { FocusRequester() }

            val activeMedia3Engine = remember(uiState.source is PlaybackSource.DirectStream) {
                if (uiState.source is PlaybackSource.DirectStream) {
                    getOrCreateMedia3Engine()
                } else {
                    null
                }
            }

            val media3State = activeMedia3Engine?.state?.collectAsStateWithLifecycle()?.value

            LaunchedEffect(Unit) {
                runCatching { shortcutFocusRequester.requestFocus() }
            }

            LaunchedEffect(uiState.source) {
                val src = uiState.source
                if (src is PlaybackSource.DirectStream) {
                    hudVisible = true
                    getOrCreateMedia3Engine().load(src)
                } else {
                    hudVisible = true
                    media3Engine?.pause()
                }
            }

            LaunchedEffect(isHudBlockingEdges, uiState.source) {
                if (uiState.source is PlaybackSource.VidyEmbed) {
                    vidyController.setHudTimerPaused(isHudBlockingEdges)
                }
            }

            // Hand off DirectStream playback to CastPlayer when a Cast session connects
            LaunchedEffect(castUiState.isCastConnected, uiState.source) {
                val src = uiState.source
                if (castUiState.isCastConnected && src is PlaybackSource.DirectStream) {
                    val resumePosMs = activeMedia3Engine?.state?.value?.positionMs
                        ?.takeIf { it > 0L }
                        ?: (src.resumeSec.coerceAtLeast(0L) * 1000L)
                    activeMedia3Engine?.pause()
                    castController?.castDirectStream(src, resumePosMs)
                }
            }

            // Track local Media3 progress (or remote Cast progress) for HUD and Room persistence
            LaunchedEffect(activeMedia3Engine, media3State?.isPlaying, castUiState.isCastConnected) {
                if (castUiState.isCastConnected) {
                    while (true) {
                        val remotePlayer = castController?.player
                        if (remotePlayer != null) {
                            val pos = remotePlayer.currentPosition.coerceAtLeast(0L)
                            val dur = remotePlayer.duration.takeIf { it > 0L } ?: 0L
                            viewModel.onMedia3Progress(
                                positionMs = pos,
                                durationMs = dur,
                                isPlaying = remotePlayer.isPlaying,
                            )
                        }
                        delay(1_000L)
                    }
                } else {
                    val engine = activeMedia3Engine ?: return@LaunchedEffect
                    while (true) {
                        engine.refreshPosition()
                        val snapshot = engine.state.value
                        viewModel.onMedia3Progress(
                            positionMs = snapshot.positionMs,
                            durationMs = snapshot.durationMs,
                            isPlaying = snapshot.isPlaying,
                        )
                        if (!snapshot.isPlaying) break
                        delay(1_000L)
                    }
                }
            }

            // Update Android Picture-in-Picture params reactively
            LaunchedEffect(
                uiState.isPlaying,
                uiState.framingMode,
                prefs.autoEnterPip,
                playerSourceRect,
            ) {
                latestSourceRect = playerSourceRect
                val params = BriqPipHelper.buildPipParams(
                    context = this@PlayerActivity,
                    isPlaying = uiState.isPlaying,
                    autoEnterEnabled = prefs.autoEnterPip,
                    framingMode = uiState.framingMode,
                    sourceRect = playerSourceRect,
                )
                runCatching { setPictureInPictureParams(params) }
            }

            // Keep external display presentation synchronized when source switches
            LaunchedEffect(
                externalDisplayState.activeDisplayId,
                uiState.source,
                activeMedia3Engine,
            ) {
                val activeId = externalDisplayState.activeDisplayId ?: return@LaunchedEffect
                val display = externalDisplayState.availableDisplays.firstOrNull { it.displayId == activeId }
                    ?: return@LaunchedEffect
                val sub = formatSourceSubtitle(uiState.source)
                externalDisplayController?.startPresentation(
                    activityContext = this@PlayerActivity,
                    display = display,
                    player = activeMedia3Engine?.player,
                    title = uiState.source.title,
                    subtitle = sub,
                )
            }

            BriqTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .focusRequester(shortcutFocusRequester)
                        .focusable()
                        .playerKeyboardShortcuts(
                            enabled = !uiState.showDirectStreamDialog && !uiState.showTrackPicker,
                            onTogglePlayPause = ::handleTogglePlayPause,
                            onSeekBackward = { handleSeekBy(-10_000L) },
                            onSeekForward = { handleSeekBy(10_000L) },
                            onVolumeUp = { adjustMusicVolume(AudioManager.ADJUST_RAISE) },
                            onVolumeDown = { adjustMusicVolume(AudioManager.ADJUST_LOWER) },
                            onToggleFullscreen = ::toggleFullscreen,
                            onEnterPip = ::enterPipMode,
                            onCycleFramingMode = ::cycleFramingMode,
                            onToggleMute = ::handleToggleMute,
                            onEscape = ::handleEscapeKey,
                        )
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInWindow()
                            val rect = Rect(
                                bounds.left.toInt(),
                                bounds.top.toInt(),
                                bounds.right.toInt(),
                                bounds.bottom.toInt(),
                            )
                            if (!rect.isEmpty && rect != playerSourceRect) {
                                playerSourceRect = rect
                            }
                        },
                ) {
                    when (val source = uiState.source) {
                        is PlaybackSource.VidyEmbed -> {
                            VidyWebViewPlayer(
                                source = source,
                                sessionId = uiState.sessionId,
                                framingMode = uiState.framingMode,
                                zoomScale = uiState.zoomScale,
                                controller = vidyController,
                                onPlayerEvent = viewModel::onVidyEvent,
                                onDirectVideoState = viewModel::onDirectVideoState,
                                onHudVisibilityChanged = { visible -> hudVisible = visible },
                                onFullscreenChanged = { _ ->
                                    configureImmersiveAndHdrWindow(fullscreen = isFullscreenState)
                                },
                                onShowFileChooser = ::handleWebFileChooser,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is PlaybackSource.DirectStream -> {
                            val engine = activeMedia3Engine ?: getOrCreateMedia3Engine()
                            Media3PlayerView(
                                engine = engine,
                                framingMode = uiState.framingMode,
                                zoomScale = uiState.zoomScale,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Gesture container for pinch-to-zoom (1.0f..2.0f), double-tap reset, single-tap HUD toggle.
                    // Only active in DirectStream (Media3) mode so Vidy WebView controls remain directly clickable.
                    if (!isInPipModeState && uiState.source is PlaybackSource.DirectStream) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, _, zoom, _ ->
                                        if (zoom != 1f) {
                                            val next = (viewModel.uiState.value.zoomScale * zoom).coerceIn(1f, 2f)
                                            viewModel.setZoomScale(next)
                                        }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { hudVisible = !hudVisible },
                                        onDoubleTap = { viewModel.resetZoom() },
                                    )
                                },
                        )
                    }

                    PlayerEdgeSliders(
                        isInPipMode = isInPipModeState,
                        isOverlayBlocked = isHudBlockingEdges ||
                            uiState.showDirectStreamDialog ||
                            uiState.showTrackPicker,
                        onBrightnessChange = ::setScreenBrightness,
                        getCurrentBrightness = ::getCurrentScreenBrightness,
                        onVolumeChange = ::setMusicVolume,
                        getCurrentVolume = ::getCurrentMusicVolume,
                        modifier = Modifier.fillMaxSize(),
                    )

                    PlayerHudOverlay(
                        uiState = uiState,
                        media3State = media3State,
                        isVisible = hudVisible,
                        isInPipMode = isInPipModeState,
                        isFullscreen = isFullscreenState,
                        castUiState = castUiState,
                        externalDisplayState = externalDisplayState,
                        onShow = {
                            hudVisible = true
                            if (uiState.source is PlaybackSource.VidyEmbed) {
                                vidyController.notifyHudInteraction()
                            }
                        },
                        onHide = { hudVisible = false },
                        onBack = ::exitPlayerWithSnapshot,
                        onEnterPip = ::enterPipMode,
                        onToggleFullscreen = ::toggleFullscreen,
                        onToggleExternalDisplay = { targetDisplay ->
                            toggleExternalDisplay(
                                state = externalDisplayState,
                                engine = activeMedia3Engine,
                                source = uiState.source,
                                targetDisplay = targetDisplay,
                            )
                        },
                        onStartCastDiscovery = { castController?.startDiscovery() },
                        onStopCastDiscovery = { castController?.stopDiscovery() },
                        onSelectCastRoute = { routeId -> castController?.selectRoute(routeId) ?: false },
                        onDisconnectCast = { castController?.disconnectRoute() },
                        onCycleFraming = ::cycleFramingMode,
                        onSelectFraming = viewModel::setFramingMode,
                        onResetZoom = viewModel::resetZoom,
                        onOpenDirectStreamDialog = { viewModel.setDirectStreamDialogVisible(true) },
                        onDismissDirectStreamDialog = { viewModel.setDirectStreamDialogVisible(false) },
                        onConfirmDirectStream = viewModel::switchToDirectStream,
                        onOpenTrackPicker = { viewModel.setTrackPickerVisible(true) },
                        onDismissTrackPicker = { viewModel.setTrackPickerVisible(false) },
                        onTogglePlayPause = ::handleTogglePlayPause,
                        onRewind10s = { handleSeekBy(-10_000L) },
                        onForward10s = { handleSeekBy(10_000L) },
                        onSeekToMs = { pos ->
                            if (castUiState.isCastConnected) {
                                castController?.player?.seekTo(pos)
                            } else {
                                activeMedia3Engine?.seekTo(pos)
                            }
                        },
                        onToggleMute = ::handleToggleMute,
                        onSelectVideoTrack = { activeMedia3Engine?.selectVideoTrack(it) },
                        onSelectAudioTrack = { activeMedia3Engine?.selectAudioTrack(it) },
                        onSelectSubtitleTrack = { activeMedia3Engine?.selectSubtitleTrack(it) },
                        externalTouchNonce = touchNonce,
                        onOverlayBlockingChanged = { isHudBlockingEdges = it },
                        onHudInteraction = {
                            if (uiState.source is PlaybackSource.VidyEmbed) {
                                vidyController.notifyHudInteraction()
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.updateSource(parsePlaybackSource(intent))
    }

    override fun onResume() {
        super.onResume()
        configureImmersiveAndHdrWindow(fullscreen = isFullscreenState)
        BriqPlaybackService.stopVidyForeground(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            configureImmersiveAndHdrWindow(fullscreen = isFullscreenState)
            BriqPlaybackService.stopVidyForeground(this)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            latestPrefs.autoEnterPip &&
            viewModel.uiState.value.isPlaying &&
            !isInPictureInPictureMode
        ) {
            enterPipMode()
        }
    }

    override fun onPause() {
        // Critical lifecycle rule: do NOT call webView.onPause() or webView.pauseTimers()
        // so PiP and background audio continue uninterrupted.
        if (!isFinishingPlayer && viewModel.uiState.value.source is PlaybackSource.VidyEmbed) {
            vidyController.captureSnapshot { sec, dur, season, episode ->
                viewModel.commitFinalSnapshot(sec, dur, season, episode)
            }
        }
        viewModel.flushProgressNow()
        super.onPause()
    }

    override fun onStop() {
        castController?.stopDiscovery()
        if (!isFinishingPlayer && viewModel.uiState.value.source is PlaybackSource.VidyEmbed) {
            vidyController.captureSnapshot { sec, dur, season, episode ->
                viewModel.commitFinalSnapshot(sec, dur, season, episode)
            }
        }
        viewModel.flushProgressNow()
        val snapshot = viewModel.uiState.value
        if (!isFinishing &&
            !isChangingConfigurations &&
            !isInPictureInPictureMode &&
            latestPrefs.backgroundAudio &&
            snapshot.isPlaying
        ) {
            runCatching {
                BriqPlaybackService.startVidyForeground(
                    context = this,
                    title = snapshot.source.title,
                    subtitle = formatSourceSubtitle(snapshot.source),
                    artworkUrl = snapshot.source.posterUrl.ifBlank { snapshot.source.backdropUrl },
                    isPlaying = true,
                )
            }
        }
        super.onStop()
    }

    override fun onDestroy() {
        pendingFileChooserCallback?.onReceiveValue(null)
        pendingFileChooserCallback = null
        unregisterPipControlReceiver()
        externalDisplayController?.release()
        externalDisplayController = null
        castController?.stopDiscovery()
        castController?.release()
        castController = null

        if (isFinishing) {
            viewModel.flushProgressNow()
            BriqPlaybackService.stopVidyForeground(this)
            vidyController.destroySafely()
            media3Engine?.release()
            media3Engine = null
        }
        super.onDestroy()
    }

    private fun registerPipControlReceiver() {
        if (pipReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            pipControlReceiver,
            IntentFilter(BriqPipHelper.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        pipReceiverRegistered = true
    }

    private fun unregisterPipControlReceiver() {
        if (!pipReceiverRegistered) return
        pipReceiverRegistered = false
        runCatching { unregisterReceiver(pipControlReceiver) }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (hasRequestedNotificationPermission) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            hasRequestedNotificationPermission = true
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun enterPipMode() {
        val snapshot = viewModel.uiState.value
        val params = BriqPipHelper.buildPipParams(
            context = this,
            isPlaying = snapshot.isPlaying,
            autoEnterEnabled = latestPrefs.autoEnterPip,
            framingMode = snapshot.framingMode,
            sourceRect = latestSourceRect,
        )
        runCatching { enterPictureInPictureMode(params) }
    }

    private fun handleTogglePlayPause() {
        val snapshot = viewModel.uiState.value
        when (snapshot.source) {
            is PlaybackSource.DirectStream -> {
                if (castController?.state?.value?.isCastConnected == true) {
                    castController?.togglePlayPause()
                } else {
                    media3Engine?.togglePlayPause()
                }
            }
            is PlaybackSource.VidyEmbed -> {
                val nextPlaying = !snapshot.isPlaying
                vidyController.sendBestEffortCommand(if (nextPlaying) "play" else "pause")
                if (!isInPictureInPictureMode && latestPrefs.backgroundAudio) {
                    runCatching {
                        BriqPlaybackService.updateVidyForeground(
                            context = this,
                            title = snapshot.source.title,
                            subtitle = formatSourceSubtitle(snapshot.source),
                            artworkUrl = snapshot.source.posterUrl.ifBlank { snapshot.source.backdropUrl },
                            isPlaying = nextPlaying,
                        )
                    }
                }
            }
        }
    }

    private fun handleSeekBy(deltaMs: Long) {
        val snapshot = viewModel.uiState.value
        when (snapshot.source) {
            is PlaybackSource.DirectStream -> {
                if (castController?.state?.value?.isCastConnected == true) {
                    castController?.seekBy(deltaMs)
                } else {
                    media3Engine?.seekBy(deltaMs)
                }
            }
            is PlaybackSource.VidyEmbed -> {
                val targetSec = (snapshot.currentTimeSec + (deltaMs / 1000L)).coerceAtLeast(0L)
                vidyController.sendBestEffortCommand("seek", targetSec)
            }
        }
    }

    private fun handleToggleMute() {
        when (viewModel.uiState.value.source) {
            is PlaybackSource.DirectStream -> media3Engine?.toggleMute()
            is PlaybackSource.VidyEmbed -> vidyController.sendBestEffortCommand("toggle_mute")
        }
    }

    private fun handleStopCommand() {
        when (viewModel.uiState.value.source) {
            is PlaybackSource.DirectStream -> media3Engine?.pause()
            is PlaybackSource.VidyEmbed -> vidyController.sendBestEffortCommand("pause")
        }
        exitPlayerWithSnapshot()
    }

    private fun exitPlayerWithSnapshot() {
        if (isFinishingPlayer) return
        isFinishingPlayer = true
        val source = viewModel.uiState.value.source
        if (source is PlaybackSource.VidyEmbed) {
            var completed = false
            val finishOnce = {
                if (!completed) {
                    completed = true
                    viewModel.flushProgressNow()
                    BriqPlaybackService.stopVidyForeground(this@PlayerActivity)
                    vidyController.destroySafely()
                    finish()
                }
            }
            val timeoutRunnable = Runnable { finishOnce() }
            mainHandler.postDelayed(timeoutRunnable, 500L)
            vidyController.captureSnapshot { sec, dur, season, episode ->
                mainHandler.removeCallbacks(timeoutRunnable)
                if (!completed) {
                    viewModel.commitFinalSnapshot(sec, dur, season, episode)
                    finishOnce()
                }
            }
        } else {
            viewModel.flushProgressNow()
            BriqPlaybackService.stopVidyForeground(this)
            finish()
        }
    }

    private fun adjustMusicVolume(direction: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI,
        )
    }

    private fun handleWebFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: WebChromeClient.FileChooserParams?,
    ): Boolean {
        pendingFileChooserCallback?.onReceiveValue(null)
        pendingFileChooserCallback = filePathCallback
        val mimeType = fileChooserParams?.acceptTypes
            ?.firstOrNull { it.isNotBlank() && it.contains('/') }
            ?: "*/*"
        return runCatching {
            subtitleFilePickerLauncher.launch(mimeType)
            true
        }.getOrElse {
            pendingFileChooserCallback = null
            filePathCallback?.onReceiveValue(null)
            false
        }
    }

    private fun getCurrentScreenBrightness(): Float {
        val lpBrightness = window.attributes.screenBrightness
        if (lpBrightness >= 0f) {
            return lpBrightness.coerceIn(0.05f, 1.0f)
        }
        return runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f).coerceIn(0.05f, 1.0f)
    }

    private fun setScreenBrightness(fraction: Float) {
        val clamped = fraction.coerceIn(0.05f, 1.0f)
        val lp = window.attributes
        lp.screenBrightness = clamped
        window.attributes = lp
    }

    private fun getCurrentMusicVolume(): Float {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return current.toFloat() / max.toFloat()
    }

    private fun setMusicVolume(fraction: Float) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    private fun toggleFullscreen() {
        isFullscreenState = !isFullscreenState
        configureImmersiveAndHdrWindow(fullscreen = isFullscreenState)
    }

    private fun cycleFramingMode() {
        val next = when (viewModel.uiState.value.framingMode) {
            FramingMode.FIT -> FramingMode.FILL
            FramingMode.FILL -> FramingMode.IMAX_190
            FramingMode.IMAX_190, FramingMode.ZOOM -> FramingMode.FIT
        }
        viewModel.setFramingMode(next)
    }

    private fun handleEscapeKey() {
        if (isFullscreenState) {
            isFullscreenState = false
            configureImmersiveAndHdrWindow(fullscreen = false)
        } else {
            exitPlayerWithSnapshot()
        }
    }

    private fun toggleExternalDisplay(
        state: ExternalDisplayState,
        engine: Media3PlayerEngine?,
        source: PlaybackSource,
        targetDisplay: Display? = null,
    ) {
        val controller = externalDisplayController ?: return
        val chosen = targetDisplay ?: state.availableDisplays.firstOrNull()
        if (targetDisplay == null && state.activeDisplayId != null) {
            controller.stopPresentation()
            return
        }
        if (targetDisplay != null && state.activeDisplayId == targetDisplay.displayId) {
            controller.stopPresentation()
            return
        }
        val displayToUse = chosen ?: return
        controller.startPresentation(
            activityContext = this,
            display = displayToUse,
            player = engine?.player,
            title = source.title,
            subtitle = formatSourceSubtitle(source),
        )
    }

    private fun formatSourceSubtitle(source: PlaybackSource): String = when (source) {
        is PlaybackSource.VidyEmbed -> when {
            source.season != null && source.episode != null -> "S${source.season} E${source.episode}"
            source.episode != null -> "Ep ${source.episode}"
            else -> ""
        }
        is PlaybackSource.DirectStream -> "Direct Stream"
    }

    private fun getOrCreateMedia3Engine(): Media3PlayerEngine {
        return media3Engine ?: Media3PlayerEngine(applicationContext).also {
            media3Engine = it
        }
    }

    private fun configureImmersiveAndHdrWindow(fullscreen: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.colorMode = ActivityInfo.COLOR_MODE_HDR
        }
    }

    private fun parsePlaybackSource(intent: Intent): PlaybackSource {
        val mode = intent.getStringExtra(EXTRA_SOURCE_MODE)
        return if (mode == MODE_DIRECT_STREAM) {
            PlaybackSource.DirectStream(
                streamUrl = intent.getStringExtra(EXTRA_STREAM_URL).orEmpty(),
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Direct Stream" },
                resumeSec = intent.getLongExtra(EXTRA_RESUME_SEC, 0L),
            )
        } else {
            val mediaTypeRaw = intent.getStringExtra(EXTRA_MEDIA_TYPE).orEmpty()
            val mediaType = MediaType.fromString(mediaTypeRaw)
            val externalId = intent.getIntExtra(EXTRA_EXTERNAL_ID, 0)
            val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            val posterUrl = intent.getStringExtra(EXTRA_POSTER_URL).orEmpty()
            val backdropUrl = intent.getStringExtra(EXTRA_BACKDROP_URL).orEmpty()
            val season = if (intent.hasExtra(EXTRA_SEASON)) intent.getIntExtra(EXTRA_SEASON, 1) else null
            val episode = if (intent.hasExtra(EXTRA_EPISODE)) intent.getIntExtra(EXTRA_EPISODE, 1) else null
            val resumeSec = intent.getLongExtra(EXTRA_RESUME_SEC, 0L)
            PlaybackSource.VidyEmbed(
                mediaType = mediaType,
                externalId = externalId,
                title = title,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                season = season,
                episode = episode,
                resumeSec = resumeSec,
            )
        }
    }

    companion object {
        private const val EXTRA_SOURCE_MODE = "extra_source_mode"
        private const val MODE_VIDY = "vidy"
        private const val MODE_DIRECT_STREAM = "direct_stream"

        private const val EXTRA_MEDIA_TYPE = "extra_media_type"
        private const val EXTRA_EXTERNAL_ID = "extra_external_id"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_POSTER_URL = "extra_poster_url"
        private const val EXTRA_BACKDROP_URL = "extra_backdrop_url"
        private const val EXTRA_SEASON = "extra_season"
        private const val EXTRA_EPISODE = "extra_episode"
        private const val EXTRA_RESUME_SEC = "extra_resume_sec"
        private const val EXTRA_STREAM_URL = "extra_stream_url"

        fun createVidyIntent(
            context: Context,
            mediaType: MediaType,
            externalId: Int,
            title: String,
            posterUrl: String = "",
            backdropUrl: String = "",
            season: Int? = null,
            episode: Int? = null,
            resumeSec: Long = 0L,
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_SOURCE_MODE, MODE_VIDY)
            putExtra(EXTRA_MEDIA_TYPE, mediaType.name)
            putExtra(EXTRA_EXTERNAL_ID, externalId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POSTER_URL, posterUrl)
            putExtra(EXTRA_BACKDROP_URL, backdropUrl)
            if (season != null) putExtra(EXTRA_SEASON, season)
            if (episode != null) putExtra(EXTRA_EPISODE, episode)
            putExtra(EXTRA_RESUME_SEC, resumeSec)
        }

        fun createDirectStreamIntent(
            context: Context,
            streamUrl: String,
            title: String,
            resumeSec: Long = 0L,
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_SOURCE_MODE, MODE_DIRECT_STREAM)
            putExtra(EXTRA_STREAM_URL, streamUrl)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_RESUME_SEC, resumeSec)
        }
    }
}
