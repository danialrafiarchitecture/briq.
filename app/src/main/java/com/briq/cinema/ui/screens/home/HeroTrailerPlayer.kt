package com.briq.cinema.ui.screens.home

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

private class TrailerWebViewHolder {
    var webView: WebView? = null
}

private class NonInteractiveTrailerWebView(context: Context) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
}

private class BriqTrailerBridge(
    private val mainHandler: Handler,
    private val onPlayingCallback: () -> Unit,
    private val onErrorCallback: (Int) -> Unit,
) {
    @Volatile
    var isDisposed: Boolean = false

    @JavascriptInterface
    fun onPlaying() {
        if (isDisposed) return
        mainHandler.post {
            if (!isDisposed) {
                onPlayingCallback()
            }
        }
    }

    @JavascriptInterface
    fun onError(code: Int) {
        if (isDisposed) return
        mainHandler.post {
            if (!isDisposed) {
                onErrorCallback(code)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HeroTrailerPlayer(
    youtubeKey: String,
    isMuted: Boolean,
    onPlaybackStarted: () -> Unit,
    onEmbedFailed: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeKey = remember(youtubeKey) {
        youtubeKey.trim().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
    if (safeKey.isEmpty()) {
        Box(modifier = modifier)
        LaunchedEffect(youtubeKey) {
            onEmbedFailed(-1)
        }
        return
    }

    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestOnPlaybackStarted by rememberUpdatedState(onPlaybackStarted)
    val latestOnEmbedFailed by rememberUpdatedState(onEmbedFailed)

    key(safeKey) {
        var hasStartedPlayback by remember { mutableStateOf(false) }
        var hasFailed by remember { mutableStateOf(false) }
        val webViewHolder = remember { TrailerWebViewHolder() }
        val mainHandler = remember { Handler(Looper.getMainLooper()) }
        val html = remember(safeKey) { buildTrailerEmbedHtml(safeKey) }

        val bridge = remember {
            BriqTrailerBridge(
                mainHandler = mainHandler,
                onPlayingCallback = {
                    if (!hasFailed) {
                        hasStartedPlayback = true
                        latestOnPlaybackStarted()
                    }
                },
                onErrorCallback = { code ->
                    if (!hasFailed) {
                        hasFailed = true
                        latestOnEmbedFailed(code)
                    }
                },
            )
        }

        LaunchedEffect(safeKey) {
            delay(STARTUP_TIMEOUT_MS)
            if (!hasStartedPlayback && !hasFailed) {
                hasFailed = true
                latestOnEmbedFailed(-1)
            }
        }

        LaunchedEffect(safeKey, isMuted) {
            val webView = webViewHolder.webView ?: return@LaunchedEffect
            webView.evaluateJavascript(
                "if (window.briqSetMuted) { window.briqSetMuted($isMuted); }",
                null,
            )
        }

        DisposableEffect(safeKey) {
            onDispose {
                bridge.isDisposed = true
                mainHandler.removeCallbacksAndMessages(null)
                val webView = webViewHolder.webView
                webViewHolder.webView = null
                if (webView != null) {
                    webView.stopLoading()
                    webView.onPause()
                    webView.removeJavascriptInterface(JS_BRIDGE_NAME)
                    webView.loadUrl("about:blank")
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView.clearHistory()
                    webView.destroy()
                }
            }
        }

        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context ->
                NonInteractiveTrailerWebView(context).apply {
                    val webView = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    isClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webView, true)
                    }

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = userAgentString
                            ?.replace("; wv", "")
                            ?.replace(";wv", "")
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }

                    addJavascriptInterface(bridge, JS_BRIDGE_NAME)

                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            if (request?.isForMainFrame == false) return false
                            val url = request?.url ?: return true
                            val scheme = url.scheme?.lowercase() ?: return true
                            if (scheme == "about") return false
                            if (scheme != "http" && scheme != "https") return true
                            val host = url.host?.lowercase() ?: return true
                            val isAllowedHost = host == APP_EMBED_HOST ||
                                host == "youtube.com" ||
                                host.endsWith(".youtube.com") ||
                                host == "youtube-nocookie.com" ||
                                host.endsWith(".youtube-nocookie.com") ||
                                host == "youtu.be" ||
                                host.endsWith(".googlevideo.com") ||
                                host.endsWith(".ytimg.com")
                            return !isAllowedHost
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(
                                "if (window.briqSetMuted) { window.briqSetMuted($latestIsMuted); }",
                                null,
                            )
                        }
                    }

                    webViewHolder.webView = webView
                    loadDataWithBaseURL(
                        APP_EMBED_ORIGIN,
                        html,
                        "text/html",
                        "UTF-8",
                        null,
                    )
                }
            },
            update = { webView ->
                webViewHolder.webView = webView
            },
        )
    }
}

private fun buildTrailerEmbedHtml(youtubeKey: String): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <style>
                html, body {
                    margin: 0;
                    padding: 0;
                    width: 100%;
                    height: 100%;
                    background: #000000;
                    overflow: hidden;
                    pointer-events: none;
                }
                .frame-wrap {
                    position: relative;
                    width: 100%;
                    height: 100%;
                    overflow: hidden;
                    pointer-events: none;
                }
                #yt-player, iframe {
                    position: absolute;
                    top: 50%;
                    left: 50%;
                    width: 100vw;
                    height: 56.25vw;
                    min-height: 100vh;
                    min-width: 177.78vh;
                    transform: translate(-50%, -50%) scale(1.18);
                    border: 0;
                    pointer-events: none;
                }
            </style>
        </head>
        <body>
            <div class="frame-wrap">
                <div id="yt-player"></div>
            </div>
            <script>
                (function() {
                    var player = null;
                    var desiredMuted = true;
                    var errorReported = false;

                    function reportError(code) {
                        if (errorReported) return;
                        errorReported = true;
                        if (window.$JS_BRIDGE_NAME && typeof window.$JS_BRIDGE_NAME.onError === 'function') {
                            window.$JS_BRIDGE_NAME.onError(typeof code === 'number' ? code : -1);
                        }
                    }

                    function reportPlaying() {
                        if (errorReported) return;
                        if (window.$JS_BRIDGE_NAME && typeof window.$JS_BRIDGE_NAME.onPlaying === 'function') {
                            window.$JS_BRIDGE_NAME.onPlaying();
                        }
                    }

                    function applyMute() {
                        if (!player) return;
                        try {
                            if (desiredMuted && typeof player.mute === 'function') {
                                player.mute();
                            } else if (!desiredMuted && typeof player.unMute === 'function') {
                                player.unMute();
                            }
                        } catch (e) {}
                    }

                    window.briqSetMuted = function(muted) {
                        desiredMuted = !!muted;
                        applyMute();
                    };

                    window.briqReportError = reportError;

                    window.onYouTubeIframeAPIReady = function() {
                        try {
                            player = new YT.Player('yt-player', {
                                videoId: '$youtubeKey',
                                host: 'https://www.youtube.com',
                                playerVars: {
                                    autoplay: 1,
                                    mute: 1,
                                    controls: 0,
                                    rel: 0,
                                    playsinline: 1,
                                    modestbranding: 1,
                                    iv_load_policy: 3,
                                    fs: 0,
                                    disablekb: 1,
                                    enablejsapi: 1,
                                    origin: '$APP_EMBED_ORIGIN'
                                },
                                events: {
                                    onReady: function(event) {
                                        player = event.target;
                                        applyMute();
                                        if (typeof event.target.playVideo === 'function') {
                                            event.target.playVideo();
                                        }
                                    },
                                    onStateChange: function(event) {
                                        if (!event) return;
                                        if (event.data === 1) {
                                            applyMute();
                                            reportPlaying();
                                        } else if (typeof YT !== 'undefined' && YT.PlayerState && event.data === YT.PlayerState.ENDED) {
                                            if (event.target && typeof event.target.seekTo === 'function') {
                                                event.target.seekTo(0);
                                                event.target.playVideo();
                                            }
                                        }
                                    },
                                    onError: function(event) {
                                        var code = event && typeof event.data === 'number' ? event.data : -1;
                                        reportError(code);
                                    }
                                }
                            });
                        } catch (e) {
                            reportError(-3);
                        }
                    };
                })();
            </script>
            <script src="https://www.youtube.com/iframe_api" onerror="window.briqReportError && window.briqReportError(-2)"></script>
        </body>
        </html>
    """.trimIndent()
}

private const val APP_EMBED_HOST = "com.briq.cinema"
private const val APP_EMBED_ORIGIN = "https://$APP_EMBED_HOST"
private const val JS_BRIDGE_NAME = "BriqTrailerBridge"
private const val STARTUP_TIMEOUT_MS = 6_000L
