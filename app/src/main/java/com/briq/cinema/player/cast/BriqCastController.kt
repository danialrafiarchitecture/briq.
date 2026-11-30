package com.briq.cinema.player.cast

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Display
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConnectedTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.app.MediaRouteButton
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.briq.cinema.player.display.ExternalDisplayState
import com.briq.cinema.player.model.PlaybackSource
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqMint
import com.briq.cinema.ui.theme.InterFontFamily
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.CastStatusCodes
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.CastState
import com.google.android.gms.cast.framework.CastStateListener
import com.google.android.gms.cast.framework.SessionManagerListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class CastDeviceItem(
    val id: String,
    val name: String,
    val description: String = "",
    val isSelected: Boolean = false,
    val isConnecting: Boolean = false,
    val isCastProtocol: Boolean = true,
)

data class CastUiState(
    val isCastAvailable: Boolean = false,
    val isCastConnected: Boolean = false,
    val deviceName: String? = null,
    val isScanning: Boolean = false,
    val connectionError: String? = null,
    val discoveredRoutes: List<CastDeviceItem> = emptyList(),
)

/**
 * Coordinates Google Cast discovery, in-app MediaRouter route selection, session availability,
 * and remote media playback using Media3 1.10.1's [RemoteCastPlayer.Builder].
 *
 * All MediaRouter / Google Play Services / CastContext calls are guarded with [runCatching] so
 * devices and emulators without Play Services never crash.
 */
@OptIn(UnstableApi::class)
class BriqCastController(context: Context) {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(CastUiState())
    val state: StateFlow<CastUiState> = _state.asStateFlow()

    private var castContext: CastContext? = null
    private var remotePlayer: RemoteCastPlayer? = null
    private var mediaRouter: MediaRouter? = null
    private var routeSelector: MediaRouteSelector? = null
    private var isDiscoveryRegistered = false
    private var isSessionStarting = false
    private var connectingRouteId: String? = null
    private var released = false

    val player: Player?
        get() = remotePlayer

    private val castControlCategory: String by lazy {
        CastMediaControlIntent.categoryForCast(
            CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID,
        )
    }

    private val mediaRouterCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) {
            syncDiscoveredRoutes(router)
        }

        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
            if (route.id == connectingRouteId && !isSessionStarting) {
                connectingRouteId = null
            }
            syncDiscoveredRoutes(router)
        }

        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) {
            syncDiscoveredRoutes(router)
        }

        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) {
            syncDiscoveredRoutes(router)
        }

        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) {
            if (route.id == connectingRouteId && !isSessionStarting) {
                connectingRouteId = null
            }
            syncDiscoveredRoutes(router)
        }
    }

    private val castStateListener = CastStateListener { castState ->
        updateAvailabilityState(castState)
    }

    private val sessionAvailabilityListener = object : SessionAvailabilityListener {
        override fun onCastSessionAvailable() {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = true, clearError = true)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onCastSessionUnavailable() {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = false)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }
    }

    private val sessionManagerListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            isSessionStarting = true
            connectingRouteId = mediaRouter?.selectedRoute?.id ?: connectingRouteId
            _state.update { it.copy(connectionError = null) }
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = true, session = session, clearError = true)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            isSessionStarting = false
            connectingRouteId = null
            runCatching {
                mediaRouter?.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED)
            }
            syncConnectedDeviceState(
                connected = false,
                session = session,
                errorMessage = formatCastError(session, error),
            )
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = false)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            isSessionStarting = true
            connectingRouteId = mediaRouter?.selectedRoute?.id ?: connectingRouteId
            _state.update { it.copy(connectionError = null) }
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = true, session = session, clearError = true)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(
                connected = false,
                session = session,
                errorMessage = formatCastError(session, error),
            )
            mediaRouter?.let(::syncDiscoveredRoutes)
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            isSessionStarting = false
            connectingRouteId = null
            syncConnectedDeviceState(connected = false)
            mediaRouter?.let(::syncDiscoveredRoutes)
        }
    }

    init {
        initializeCastSafely()
    }

    private fun initializeCastSafely() {
        runCatching {
            val mainExecutor = ContextCompat.getMainExecutor(appContext)
            CastContext.getSharedInstance(appContext, mainExecutor)
                .addOnSuccessListener { context ->
                    if (released) return@addOnSuccessListener
                    onCastContextReady(context)
                }
                .addOnFailureListener {
                    _state.update {
                        it.copy(
                            isCastAvailable = it.discoveredRoutes.isNotEmpty(),
                            isCastConnected = false,
                            deviceName = null,
                        )
                    }
                }
        }.onFailure {
            _state.update {
                it.copy(
                    isCastAvailable = it.discoveredRoutes.isNotEmpty(),
                    isCastConnected = false,
                    deviceName = null,
                )
            }
        }
    }

    private fun onCastContextReady(context: CastContext) {
        runCatching {
            castContext = context
            context.addCastStateListener(castStateListener)
            context.sessionManager.addSessionManagerListener(
                sessionManagerListener,
                CastSession::class.java,
            )

            val castPlayer = RemoteCastPlayer.Builder(appContext)
                .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
                .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
                .build()
                .apply {
                    setSessionAvailabilityListener(sessionAvailabilityListener)
                }
            remotePlayer = castPlayer

            updateAvailabilityState(context.castState)
            syncConnectedDeviceState(
                connected = castPlayer.isCastSessionAvailable(),
                session = context.sessionManager.currentCastSession,
            )
        }.onFailure {
            _state.update {
                it.copy(
                    isCastAvailable = it.discoveredRoutes.isNotEmpty(),
                    isCastConnected = false,
                    deviceName = null,
                )
            }
        }
    }

    fun startDiscovery() {
        if (released) return
        runCatching {
            val router = getOrCreateMediaRouter() ?: return
            val selector = getOrCreateRouteSelector()
            if (isDiscoveryRegistered) {
                router.removeCallback(mediaRouterCallback)
                isDiscoveryRegistered = false
            }
            router.addCallback(
                selector,
                mediaRouterCallback,
                MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN,
            )
            isDiscoveryRegistered = true
            _state.update { it.copy(isScanning = true, connectionError = null) }
            syncDiscoveredRoutes(router)
        }.onFailure {
            _state.update { it.copy(isScanning = false) }
        }
    }

    fun stopDiscovery() {
        runCatching {
            if (isDiscoveryRegistered) {
                mediaRouter?.removeCallback(mediaRouterCallback)
                isDiscoveryRegistered = false
            }
        }
        _state.update { it.copy(isScanning = false) }
    }

    fun selectRoute(routeId: String): Boolean {
        if (released) return false
        _state.update { it.copy(connectionError = null) }
        return runCatching {
            val router = getOrCreateMediaRouter() ?: return false
            val route = router.routes.firstOrNull { it.id == routeId } ?: return false
            val castCat = runCatching { castControlCategory }.getOrNull()
            val isCastProtocol = castCat != null && route.supportsControlCategory(castCat)
            if (isCastProtocol) {
                connectingRouteId = route.id
            }
            router.selectRoute(route)
            syncDiscoveredRoutes(router)
            if (isCastProtocol) {
                true
            } else {
                route.isSelected ||
                    route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING ||
                    route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTED
            }
        }.getOrDefault(false)
    }

    fun disconnectRoute() {
        isSessionStarting = false
        connectingRouteId = null
        _state.update { it.copy(connectionError = null) }
        runCatching {
            castContext?.sessionManager?.endCurrentSession(true)
        }
        runCatching {
            val router = getOrCreateMediaRouter() ?: return@runCatching
            router.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
            syncDiscoveredRoutes(router)
        }
    }

    private fun getOrCreateMediaRouter(): MediaRouter? {
        mediaRouter?.let { return it }
        return runCatching {
            MediaRouter.getInstance(appContext).also { mediaRouter = it }
        }.getOrNull()
    }

    private fun getOrCreateRouteSelector(): MediaRouteSelector {
        routeSelector?.let { return it }
        return MediaRouteSelector.Builder()
            .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
            .addControlCategory(castControlCategory)
            .build()
            .also { routeSelector = it }
    }

    private fun syncDiscoveredRoutes(router: MediaRouter) {
        val selector = runCatching { getOrCreateRouteSelector() }.getOrNull() ?: return
        val castCat = runCatching { castControlCategory }.getOrNull()
        val isCastSessionConnected = _state.value.isCastConnected
        val hasConnectionError = _state.value.connectionError != null
        val items = runCatching {
            router.routes
                .asSequence()
                .filter { route ->
                    val isCast = castCat != null && route.supportsControlCategory(castCat)
                    !route.isDefault &&
                        isCast &&
                        (route.isSelected || (route.isEnabled && route.matchesSelector(selector)))
                }
                .map { route ->
                    val isConnecting =
                        route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING ||
                            (
                                !isCastSessionConnected &&
                                    !hasConnectionError &&
                                    (route.id == connectingRouteId || route.isSelected)
                                )
                    CastDeviceItem(
                        id = route.id,
                        name = route.name.toString().ifBlank { "Chromecast" },
                        description = route.description?.toString().orEmpty(),
                        isSelected = route.isSelected,
                        isConnecting = isConnecting,
                        isCastProtocol = true,
                    )
                }
                .distinctBy { it.id }
                .toList()
        }.getOrElse { emptyList() }

        val castFrameworkAvailable = runCatching {
            castContext?.castState?.let { it != CastState.NO_DEVICES_AVAILABLE } ?: false
        }.getOrDefault(false)

        _state.update { current ->
            current.copy(
                isCastAvailable = castFrameworkAvailable || items.isNotEmpty() || current.isCastConnected,
                discoveredRoutes = items,
            )
        }
    }

    fun castDirectStream(
        source: PlaybackSource.DirectStream,
        startPositionMs: Long,
    ) {
        val castPlayer = remotePlayer ?: return
        if (!castPlayer.isCastSessionAvailable()) return
        val streamUrl = source.streamUrl.trim()
        if (streamUrl.isEmpty()) return

        runCatching {
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(source.title.ifBlank { "briq. Stream" })

            val artworkUrl = source.posterUrl.ifBlank { source.backdropUrl }.trim()
            if (artworkUrl.isNotEmpty()) {
                metadataBuilder.setArtworkUri(Uri.parse(artworkUrl))
            }

            val subtitleConfigs = source.subtitleUrls.mapIndexedNotNull { index, rawUrl ->
                val trimmed = rawUrl.trim()
                if (trimmed.isEmpty()) return@mapIndexedNotNull null
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(trimmed))
                    .setMimeType(guessSubtitleMimeType(trimmed))
                    .setLabel("Subtitle ${index + 1}")
                    .build()
            }

            val mimeType = source.mimeType?.takeIf { it.isNotBlank() }
                ?: guessStreamMimeType(streamUrl)

            val mediaItemBuilder = MediaItem.Builder()
                .setUri(streamUrl)
                .setMimeType(mimeType)
                .setMediaMetadata(metadataBuilder.build())

            if (subtitleConfigs.isNotEmpty()) {
                mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
            }

            val safeStartMs = startPositionMs.coerceAtLeast(0L)
            castPlayer.setMediaItem(mediaItemBuilder.build(), safeStartMs)
            castPlayer.prepare()
            castPlayer.playWhenReady = true
            castPlayer.play()
        }
    }

    fun togglePlayPause() {
        val castPlayer = remotePlayer ?: return
        if (!castPlayer.isCastSessionAvailable()) return
        runCatching {
            if (castPlayer.isPlaying) {
                castPlayer.pause()
            } else {
                if (castPlayer.playbackState == Player.STATE_ENDED) {
                    castPlayer.seekTo(0L)
                }
                castPlayer.play()
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        val castPlayer = remotePlayer ?: return
        if (!castPlayer.isCastSessionAvailable()) return
        runCatching {
            val currentPos = castPlayer.currentPosition.coerceAtLeast(0L)
            val rawDuration = castPlayer.duration
            val duration = if (rawDuration == C.TIME_UNSET || rawDuration < 0L) 0L else rawDuration
            val target = if (duration > 0L) {
                (currentPos + deltaMs).coerceIn(0L, duration)
            } else {
                (currentPos + deltaMs).coerceAtLeast(0L)
            }
            castPlayer.seekTo(target)
        }
    }

    fun release() {
        if (released) return
        released = true

        stopDiscovery()
        runCatching {
            castContext?.removeCastStateListener(castStateListener)
        }
        runCatching {
            castContext?.sessionManager?.removeSessionManagerListener(
                sessionManagerListener,
                CastSession::class.java,
            )
        }
        runCatching {
            remotePlayer?.setSessionAvailabilityListener(null)
            remotePlayer?.release()
        }
        remotePlayer = null
        castContext = null
        mediaRouter = null
        routeSelector = null
        _state.value = CastUiState()
    }

    private fun updateAvailabilityState(castState: Int) {
        val available = castState != CastState.NO_DEVICES_AVAILABLE
        val currentSession = runCatching { castContext?.sessionManager?.currentCastSession }.getOrNull()
        val connected = remotePlayer?.isCastSessionAvailable() == true ||
            castState == CastState.CONNECTED
        _state.update { current ->
            current.copy(
                isCastAvailable = available,
                isCastConnected = connected,
                deviceName = if (connected) {
                    currentSession?.castDevice?.friendlyName ?: current.deviceName
                } else {
                    null
                },
            )
        }
    }

    private fun syncConnectedDeviceState(
        connected: Boolean,
        session: CastSession? = null,
        errorMessage: String? = null,
        clearError: Boolean = false,
    ) {
        val activeSession = session
            ?: runCatching { castContext?.sessionManager?.currentCastSession }.getOrNull()
        val deviceName = if (connected) {
            activeSession?.castDevice?.friendlyName?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        _state.update { current ->
            current.copy(
                isCastAvailable = current.isCastAvailable || connected,
                isCastConnected = connected,
                deviceName = deviceName,
                connectionError = when {
                    errorMessage != null -> errorMessage
                    clearError || connected -> null
                    else -> current.connectionError
                },
            )
        }
    }

    private fun formatCastError(session: CastSession?, error: Int): String {
        val target = session?.castDevice?.friendlyName?.takeIf { it.isNotBlank() } ?: "Cast device"
        val detail = runCatching { CastStatusCodes.getStatusCodeString(error) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && !it.startsWith("unknown", ignoreCase = true) }
        return if (detail != null) {
            "Couldn't connect to $target ($detail, code $error). Make sure both devices are on the same Wi-Fi."
        } else {
            "Couldn't connect to $target (error $error). Make sure both devices are on the same Wi-Fi."
        }
    }

    private fun guessStreamMimeType(url: String): String {
        val clean = url.substringBefore('?').lowercase(Locale.US)
        return when {
            clean.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            clean.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            else -> MimeTypes.VIDEO_MP4
        }
    }

    private fun guessSubtitleMimeType(url: String): String {
        val clean = url.substringBefore('?').lowercase(Locale.US)
        return when {
            clean.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            clean.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
            clean.endsWith(".ass") || clean.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            clean.endsWith(".ttml") || clean.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.TEXT_VTT
        }
    }

    private companion object {
        const val SEEK_INCREMENT_MS = 10_000L
    }
}

private val CastDialogSurface = Color(0xFF111111).copy(alpha = 0.96f)
private val CastPillBorder = Color(0xFF282A25)
private val CastCardBg = Color(0xFF191A17)
private val CastTextPrimary = Color(0xFFF4F4EF)
private val CastTextMuted = Color(0xFFA2A49C)
private val CastCoralError = Color(0xFFF2A18E)

@Composable
fun BriqCastButton(
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier.size(36.dp),
        factory = { context ->
            val appCompatThemeId = context.resources.getIdentifier(
                "Theme.AppCompat.NoActionBar",
                "style",
                context.packageName,
            )
            val themedContext = if (appCompatThemeId != 0) {
                ContextThemeWrapper(context, appCompatThemeId)
            } else {
                context
            }
            MediaRouteButton(themedContext).apply {
                runCatching {
                    CastButtonFactory.setUpMediaRouteButton(themedContext, this)
                }
                runCatching {
                    setAlwaysVisible(true)
                }
            }
        },
    )
}

@Composable
fun InAppCastDialog(
    isMedia3: Boolean,
    castUiState: CastUiState,
    externalDisplayState: ExternalDisplayState,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onSelectRoute: (String) -> Boolean,
    onDisconnectCast: () -> Unit,
    onToggleExternalDisplay: (Display?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val castRoutes = castUiState.discoveredRoutes.filter { it.isCastProtocol }

    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose {
            onStopDiscovery()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = CastDialogSurface,
            border = BorderStroke(1.dp, CastPillBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "IN-APP CAST & DISPLAY",
                            color = BriqGold,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "Cast to Device",
                            color = CastTextPrimary,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                        )
                    }

                    if (isMedia3 && castUiState.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = BriqGold,
                        )
                    }

                    if (isMedia3 && castUiState.isCastAvailable) {
                        BriqCastButton()
                    }

                    if (isMedia3) {
                        IconButton(
                            onClick = onStartDiscovery,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan",
                                tint = if (castUiState.isScanning) BriqGold else CastTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = CastTextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (!castUiState.connectionError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CastCoralError.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, CastCoralError.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = castUiState.connectionError,
                            color = CastCoralError,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Active Cast fallback card if CastSession is connected without a matching route entry
                val hasSelectedRouteInList = castRoutes.any {
                    it.isSelected || (castUiState.isCastConnected && castUiState.deviceName == it.name)
                }
                if (castUiState.isCastConnected && !hasSelectedRouteInList) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CastCardBg,
                        border = BorderStroke(1.dp, BriqGold),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = BriqGold.copy(alpha = 0.18f),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CastConnected,
                                        contentDescription = "Connected Cast Device",
                                        tint = BriqGold,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = castUiState.deviceName ?: "Chromecast Receiver",
                                    color = CastTextPrimary,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Connected",
                                    color = BriqMint,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                )
                            }
                            OutlinedButton(
                                onClick = onDisconnectCast,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, BriqGold.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Disconnect",
                                    color = BriqGold,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }

                // 1. Direct Stream: strict Chromecast-only in-app receivers (isCastProtocol == true)
                if (isMedia3) {
                    if (castRoutes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "CHROMECAST RECEIVERS",
                                color = CastTextMuted,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                            )

                            castRoutes.forEach { route ->
                                val isConnected = castUiState.isCastConnected &&
                                    (route.isSelected || castUiState.deviceName == route.name)
                                val isConnecting = !isConnected && route.isConnecting
                                val isHighlighted = isConnected || isConnecting
                                val statusText = when {
                                    isConnecting -> "Connecting..."
                                    isConnected -> "Connected"
                                    else -> "Available"
                                }
                                val statusColor = when {
                                    isConnected -> BriqMint
                                    isConnecting -> BriqGold
                                    else -> CastTextMuted
                                }

                                Surface(
                                    onClick = {
                                        if (!isConnected && !isConnecting) {
                                            onSelectRoute(route.id)
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = CastCardBg,
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isConnected -> BriqGold
                                            isConnecting -> BriqGold.copy(alpha = 0.55f)
                                            else -> CastPillBorder
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isHighlighted) {
                                                BriqGold.copy(alpha = 0.16f)
                                            } else {
                                                Color(0xFF232520)
                                            },
                                            modifier = Modifier.size(38.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isConnected) {
                                                        Icons.Rounded.CastConnected
                                                    } else {
                                                        Icons.Rounded.Cast
                                                    },
                                                    contentDescription = route.name,
                                                    tint = if (isHighlighted) BriqGold else CastTextPrimary,
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = route.name,
                                                    color = CastTextPrimary,
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = BriqGold.copy(alpha = 0.14f),
                                                    border = BorderStroke(1.dp, BriqGold.copy(alpha = 0.35f)),
                                                ) {
                                                    Text(
                                                        text = "Chromecast",
                                                        color = BriqGold,
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            val subtitleText = if (
                                                route.description.isNotBlank() &&
                                                !route.description.equals(statusText, ignoreCase = true)
                                            ) {
                                                "$statusText • ${route.description}"
                                            } else {
                                                statusText
                                            }
                                            Text(
                                                text = subtitleText,
                                                color = statusColor,
                                                fontFamily = InterFontFamily,
                                                fontWeight = if (isConnected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        when {
                                            isConnected -> {
                                                OutlinedButton(
                                                    onClick = onDisconnectCast,
                                                    shape = CircleShape,
                                                    border = BorderStroke(1.dp, BriqGold.copy(alpha = 0.7f)),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = "Disconnect",
                                                        color = BriqGold,
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                            }
                                            isConnecting -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = BriqGold,
                                                )
                                            }
                                            else -> {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = BriqGold.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, BriqGold.copy(alpha = 0.45f)),
                                                ) {
                                                    Text(
                                                        text = "Connect",
                                                        color = BriqGold,
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (!castUiState.isCastConnected) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CastCardBg,
                            border = BorderStroke(1.dp, CastPillBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cast,
                                    contentDescription = null,
                                    tint = CastTextMuted,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "No Chromecast receivers found on this Wi-Fi.",
                                    color = CastTextMuted,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = onStartDiscovery,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, CastPillBorder),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "Rescan",
                                        color = BriqGold,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Honest Wireless Screen Mirroring (System Screen Cast / Miracast / Smart View)
                Surface(
                    onClick = { openWirelessCastSettings(context) },
                    shape = RoundedCornerShape(16.dp),
                    color = CastCardBg,
                    border = BorderStroke(
                        1.dp,
                        if (!isMedia3) BriqGold.copy(alpha = 0.55f) else CastPillBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BriqGold.copy(alpha = 0.16f),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = "Cast Screen to TV",
                                    tint = BriqGold,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "Cast Screen to TV (Android Share Screen)",
                                color = CastTextPrimary,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = "Android requires System Screen Cast to mirror web streams (or swipe Quick Settings -> Cast / Smart View).",
                                color = CastTextMuted,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }

                        Button(
                            onClick = { openWirelessCastSettings(context) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BriqGold,
                                contentColor = Color.Black,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Open",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                // 3. Wired USB-C HDMI / Secondary Displays (ExternalDisplayController)
                if (externalDisplayState.availableDisplays.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "USB-C / HDMI EXTERNAL DISPLAYS",
                            color = CastTextMuted,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                        )

                        externalDisplayState.availableDisplays.forEach { display ->
                            val isActive = externalDisplayState.activeDisplayId == display.displayId
                            val displayName = display.name?.takeIf { it.isNotBlank() }
                                ?: "External Display #${display.displayId}"

                            Surface(
                                onClick = { onToggleExternalDisplay(display) },
                                shape = RoundedCornerShape(16.dp),
                                color = CastCardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) BriqGold else CastPillBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isActive) {
                                            BriqGold.copy(alpha = 0.16f)
                                        } else {
                                            Color(0xFF232520)
                                        },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ConnectedTv,
                                                contentDescription = displayName,
                                                tint = if (isActive) BriqGold else CastTextPrimary,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = displayName,
                                            color = CastTextPrimary,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (isActive) "Projecting fullscreen" else "Instant wired projection",
                                            color = if (isActive) BriqMint else CastTextMuted,
                                            fontFamily = InterFontFamily,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 12.sp,
                                        )
                                    }

                                    if (isActive) {
                                        OutlinedButton(
                                            onClick = { onToggleExternalDisplay(display) },
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, BriqGold.copy(alpha = 0.7f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = "Stop",
                                                color = BriqGold,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = { onToggleExternalDisplay(display) },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BriqGold,
                                                contentColor = Color.Black,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = "Project",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. VidyEmbed note about native Chromecast via Direct Stream
                if (!isMedia3) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF161714),
                        border = BorderStroke(1.dp, CastPillBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Tip: For native Chromecast playback (phone screen off), switch to an .m3u8, .mpd, or .mp4 stream via More -> Direct Stream URL.",
                            color = CastTextMuted,
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun openWirelessCastSettings(context: Context) {
    val pm = context.packageManager
    val castIntent = Intent(Settings.ACTION_CAST_SETTINGS)
    val displayIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS)
    val targetIntent = when {
        castIntent.resolveActivity(pm) != null -> castIntent
        displayIntent.resolveActivity(pm) != null -> displayIntent
        else -> null
    } ?: return

    runCatching {
        context.startActivity(targetIntent)
    }.onFailure {
        runCatching {
            targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(targetIntent)
        }
    }
}
