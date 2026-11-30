package com.briq.cinema.player.vidy

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.briq.cinema.BuildConfig
import com.briq.cinema.player.model.FramingMode
import com.briq.cinema.player.model.PlaybackSource
import com.briq.cinema.player.model.VidyPlayerEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToLong

class VidyWebViewController {
    private var webViewRef: WeakReference<WebView>? = null
    private var activeBridge: BriqPlayerJsBridge? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    internal fun attach(webView: WebView, bridge: BriqPlayerJsBridge? = null) {
        webViewRef = WeakReference(webView)
        if (bridge != null) {
            activeBridge = bridge
        }
    }

    fun applyFraming(mode: FramingMode, zoomScale: Float) {
        val webView = webViewRef?.get() ?: return
        val clampedZoom = zoomScale.coerceIn(1f, 2f)
        val modeName = mode.name
        webView.post {
            webView.evaluateJavascript(
                "window.briqSetFraming && window.briqSetFraming('$modeName', $clampedZoom);",
                null,
            )
        }
    }

    fun sendBestEffortCommand(action: String, value: Long = 0L) {
        val webView = webViewRef?.get() ?: return
        val safeAction = action.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        if (safeAction.isEmpty()) return
        webView.post {
            webView.evaluateJavascript(
                "window.briqPostCommand && window.briqPostCommand('$safeAction', $value);",
                null,
            )
        }
    }

    fun notifyHudInteraction() {
        val webView = webViewRef?.get() ?: return
        webView.post {
            webView.evaluateJavascript(
                "window.briqNotifyHudInteraction && window.briqNotifyHudInteraction();",
                null,
            )
        }
    }

    fun setHudTimerPaused(paused: Boolean) {
        val webView = webViewRef?.get() ?: return
        webView.post {
            webView.evaluateJavascript(
                "window.briqSetHudTimerPaused && window.briqSetHudTimerPaused($paused);",
                null,
            )
        }
    }

    fun captureSnapshot(
        onResult: (currentTimeSec: Long, durationSec: Long, season: Int?, episode: Int?) -> Unit,
    ) {
        val webView = webViewRef?.get()
        if (webView == null) {
            onResult(0L, 0L, null, null)
            return
        }
        val evalBlock = Runnable {
            runCatching {
                webView.evaluateJavascript(
                    "window.__briqGetSnapshot ? window.__briqGetSnapshot() : '';",
                ) { raw ->
                    val parsed = parseSnapshotJson(raw)
                    if (parsed != null) {
                        onResult(parsed.currentTimeSec, parsed.durationSec, parsed.season, parsed.episode)
                    } else {
                        onResult(0L, 0L, null, null)
                    }
                }
            }.onFailure {
                onResult(0L, 0L, null, null)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            evalBlock.run()
        } else {
            mainHandler.post(evalBlock)
        }
    }

    fun reloadAtProgress(url: String) {
        val webView = webViewRef?.get() ?: return
        webView.post {
            webView.loadUrl(url)
        }
    }

    fun destroySafely() {
        val webView = webViewRef?.get() ?: run {
            activeBridge?.dispose()
            activeBridge = null
            return
        }
        webViewRef = null
        activeBridge?.dispose()
        activeBridge = null
        val destroyBlock = Runnable {
            runCatching { CookieManager.getInstance().flush() }
            runCatching {
                webView.evaluateJavascript(
                    "window.__briqCleanup && window.__briqCleanup();",
                    null,
                )
            }
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.removeJavascriptInterface(BRIDGE_NAME)
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.destroy()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyBlock.run()
        } else {
            mainHandler.post(destroyBlock)
        }
    }

    private data class SnapshotResult(
        val currentTimeSec: Long,
        val durationSec: Long,
        val season: Int?,
        val episode: Int?,
    )

    private fun parseSnapshotJson(raw: String?): SnapshotResult? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "null" || trimmed == "\"\"") return null
        val root = runCatching {
            val first = snapshotJson.parseToJsonElement(trimmed)
            when {
                first is JsonObject -> first
                first is JsonPrimitive && first.isString ->
                    snapshotJson.parseToJsonElement(first.content) as? JsonObject
                else -> null
            }
        }.getOrNull() ?: return null

        val sec = root.readSec("currentTime") ?: 0L
        val dur = root.readSec("duration") ?: 0L
        val season = (root["season"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
        val episode = (root["episode"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
        return SnapshotResult(
            currentTimeSec = sec.coerceAtLeast(0L),
            durationSec = dur.coerceAtLeast(0L),
            season = season,
            episode = episode,
        )
    }

    private fun JsonObject.readSec(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        primitive.longOrNull?.let { return it }
        primitive.doubleOrNull?.let { if (it.isFinite()) return it.roundToLong() }
        return primitive.content.toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToLong()
    }

    companion object {
        internal const val BRIDGE_NAME = "BriqPlayerBridge"
        private const val LOG_TAG = "BriqVidy"
        private val snapshotJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}

internal class BriqPlayerJsBridge(
    private val mainHandler: Handler,
    private val expectedExternalIdProvider: () -> Int,
    private val onEventCallback: (VidyPlayerEvent) -> Unit,
    private val onDirectStateCallback: (
        eventType: String,
        currentTimeSec: Long,
        durationSec: Long,
        isPlaying: Boolean,
        season: Int?,
        episode: Int?,
    ) -> Unit,
    private val onHudVisibilityChangedCallback: (Boolean) -> Unit,
) {
    private val disposed = AtomicBoolean(false)

    fun dispose() {
        disposed.set(true)
    }

    @JavascriptInterface
    fun onMessage(rawJson: String) {
        if (disposed.get()) return
        val extId = expectedExternalIdProvider()
        val event = VidyMessageParser.parse(rawJson, expectedExternalId = extId)
        if (BuildConfig.DEBUG) {
            Log.d("BriqVidy", "onMessage(extId=$extId) parsed=$event raw=${rawJson.take(280)}")
        }
        if (event != null) {
            mainHandler.post {
                if (!disposed.get()) {
                    onEventCallback(event)
                }
            }
        }
    }

    @JavascriptInterface
    fun onVideoState(
        eventType: String,
        currentTimeSec: Long,
        durationSec: Long,
        isPlaying: Boolean,
        season: Int,
        episode: Int,
    ) {
        if (disposed.get()) return
        val normalizedSeason = season.takeIf { it > 0 }
        val normalizedEpisode = episode.takeIf { it > 0 }
        if (BuildConfig.DEBUG && eventType != "timeupdate" && eventType != "heartbeat") {
            Log.d(
                "BriqVidy",
                "onVideoState($eventType, sec=$currentTimeSec, dur=$durationSec, playing=$isPlaying, s=$normalizedSeason, e=$normalizedEpisode)",
            )
        }
        mainHandler.post {
            if (!disposed.get()) {
                onDirectStateCallback(
                    eventType,
                    currentTimeSec.coerceAtLeast(0L),
                    durationSec.coerceAtLeast(0L),
                    isPlaying,
                    normalizedSeason,
                    normalizedEpisode,
                )
            }
        }
    }

    @JavascriptInterface
    fun onHudVisibilityChanged(visible: Boolean) {
        if (disposed.get()) return
        if (BuildConfig.DEBUG) {
            Log.d("BriqVidy", "onHudVisibilityChanged(visible=$visible)")
        }
        mainHandler.post {
            if (!disposed.get()) {
                onHudVisibilityChangedCallback(visible)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VidyWebViewPlayer(
    source: PlaybackSource.VidyEmbed,
    sessionId: Long,
    framingMode: FramingMode,
    zoomScale: Float,
    controller: VidyWebViewController,
    onPlayerEvent: (VidyPlayerEvent) -> Unit,
    onDirectVideoState: (
        eventType: String,
        currentTimeSec: Long,
        durationSec: Long,
        isPlaying: Boolean,
        season: Int?,
        episode: Int?,
    ) -> Unit,
    onHudVisibilityChanged: (Boolean) -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    onShowFileChooser: ((ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean)? = null,
    modifier: Modifier = Modifier,
) {
    val latestOnPlayerEvent by rememberUpdatedState(onPlayerEvent)
    val latestOnDirectVideoState by rememberUpdatedState(onDirectVideoState)
    val latestOnHudVisibilityChanged by rememberUpdatedState(onHudVisibilityChanged)
    val latestOnFullscreenChanged by rememberUpdatedState(onFullscreenChanged)
    val latestOnShowFileChooser by rememberUpdatedState(onShowFileChooser)
    val latestExternalId by rememberUpdatedState(source.externalId)
    val latestResumeSec by rememberUpdatedState(source.resumeSec)
    val latestFramingMode by rememberUpdatedState(framingMode)
    val latestZoomScale by rememberUpdatedState(zoomScale)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val sourceKey = remember(sessionId) { "session_$sessionId" }
    val embedUrl = remember(sourceKey) {
        VidyUrlBuilder.buildEmbedUrl(source)
    }

    LaunchedEffect(framingMode, zoomScale) {
        controller.applyFraming(framingMode, zoomScale)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)

                    val webView = this
                    runCatching {
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(webView, true)
                    }

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowContentAccess = true
                        mediaPlaybackRequiresUserGesture = false
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }

                    val bridge = BriqPlayerJsBridge(
                        mainHandler = mainHandler,
                        expectedExternalIdProvider = { latestExternalId },
                        onEventCallback = { event -> latestOnPlayerEvent(event) },
                        onDirectStateCallback = { eventType, sec, dur, playing, season, episode ->
                            latestOnDirectVideoState(eventType, sec, dur, playing, season, episode)
                        },
                        onHudVisibilityChangedCallback = { visible ->
                            latestOnHudVisibilityChanged(visible)
                        },
                    )
                    addJavascriptInterface(bridge, VidyWebViewController.BRIDGE_NAME)

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (BuildConfig.DEBUG && consoleMessage != null) {
                                Log.d(
                                    "BriqVidyConsole",
                                    "[${consoleMessage.messageLevel()}] ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})",
                                )
                            }
                            return super.onConsoleMessage(consoleMessage)
                        }

                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?,
                        ): Boolean {
                            val handler = latestOnShowFileChooser
                            if (handler != null && handler(filePathCallback, fileChooserParams)) {
                                return true
                            }
                            return super.onShowFileChooser(webView, filePathCallback, fileChooserParams)
                        }

                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view == null) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            customViewCallback?.onCustomViewHidden()
                            customView = view
                            customViewCallback = callback
                            latestOnFullscreenChanged(true)
                        }

                        override fun onHideCustomView() {
                            customView = null
                            customViewCallback?.onCustomViewHidden()
                            customViewCallback = null
                            latestOnFullscreenChanged(false)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return true
                            val scheme = uri.scheme?.lowercase() ?: return true
                            if (scheme == "about") return false
                            if (scheme != "http" && scheme != "https") return true

                            if (request.isForMainFrame) {
                                val host = uri.host?.lowercase() ?: return true
                                val isAllowed = host == "vidy.st" || host.endsWith(".vidy.st")
                                return !isAllowed
                            }
                            return false
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(
                                VidyUrlBuilder.buildRuntimeBridgeScript(latestResumeSec),
                                null,
                            )
                            controller.applyFraming(latestFramingMode, latestZoomScale)
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            url: String?,
                            isReload: Boolean,
                        ) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            view?.evaluateJavascript(
                                VidyUrlBuilder.buildRuntimeBridgeScript(latestResumeSec),
                                null,
                            )
                        }
                    }

                    controller.attach(this, bridge)
                    tag = sourceKey
                    if (BuildConfig.DEBUG) {
                        Log.d("BriqVidy", "loadEmbedUrlDirect(key=$sourceKey) url=$embedUrl")
                    }
                    loadUrl(embedUrl)
                }
            },
            update = { webView ->
                controller.attach(webView)
                if (webView.tag != sourceKey) {
                    webView.tag = sourceKey
                    if (BuildConfig.DEBUG) {
                        Log.d("BriqVidy", "reloadEmbedUrlDirect(key=$sourceKey) url=$embedUrl")
                    }
                    webView.loadUrl(embedUrl)
                }
            },
        )

        val activeCustomView = customView
        if (activeCustomView != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { activeCustomView },
            )
        }
    }
}
