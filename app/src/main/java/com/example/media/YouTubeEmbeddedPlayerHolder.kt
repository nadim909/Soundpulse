package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.ByteArrayInputStream

data class YouTubeEmbedState(
    val videoId: String? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val isYouTubeSignedIn: Boolean = false
)

interface YouTubePlayerController {
    fun loadAndPlay(videoId: String, knownDurationSec: Int)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setPlaybackSpeed(speed: Float)
    fun stopAndClear()
    fun reloadCurrentVideo()
}

class YouTubeEmbeddedPlayerHolder(
    context: Context,
    private val onVideoEnded: () -> Unit,
    private val onSignInRequested: () -> Unit = {}
) : YouTubePlayerController {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val authPrefs = appContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
    private val _embedState = MutableStateFlow(
        YouTubeEmbedState(isYouTubeSignedIn = authPrefs.getBoolean(KEY_YT_SIGNED_IN, false))
    )
    val embedState: StateFlow<YouTubeEmbedState> = _embedState.asStateFlow()

    private var webView: WebView? = null
    private var attachedContainer: FrameLayout? = null
    private var isPlayerReady = false
    private var pendingVideoId: String? = null
    private var lastLoadedVideoId: String? = null
    private var backgroundPlayEnabled = true
    private var userRequestedPause = false
    private var lastHostPauseElapsedMs = 0L
    private var wasPlayingAtHostPause = false
    private var lastReparentElapsedMs = 0L
    private var wasPlayingBeforeReparent = false
    private var forceSoftwareLayer = isEmulatorHost()
    private var rendererRecoveryAttempts = 0
    private var released = false

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        backgroundPlayEnabled = enabled
    }

    private fun shouldKeepRunningInBackground(): Boolean {
        if (released || !backgroundPlayEnabled) return false
        val state = _embedState.value
        return state.playing || state.buffering || state.videoId != null || pendingVideoId != null
    }

    private class BackgroundAwareWebView(
        context: Context,
        private val keepAliveInBackground: () -> Boolean
    ) : WebView(context) {
        override fun onWindowVisibilityChanged(visibility: Int) {
            if (visibility != View.VISIBLE && keepAliveInBackground()) {
                super.onWindowVisibilityChanged(View.VISIBLE)
            } else {
                super.onWindowVisibilityChanged(visibility)
            }
        }

        override fun onVisibilityAggregated(isVisible: Boolean) {
            if (!isVisible && keepAliveInBackground()) {
                super.onVisibilityAggregated(true)
            } else {
                super.onVisibilityAggregated(isVisible)
            }
        }
    }

    fun refreshYouTubeAuthStatus(): Boolean {
        val signedIn = checkYouTubeSessionCookies()
        authPrefs.edit().putBoolean(KEY_YT_SIGNED_IN, signedIn).apply()
        _embedState.update { it.copy(isYouTubeSignedIn = signedIn) }
        return signedIn
    }

    fun clearYouTubeSession() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                cm.flush()
                mainHandler.post {
                    refreshYouTubeAuthStatus()
                    reloadCurrentVideo()
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun getOrCreateWebView(): WebView? {
        if (released) return null
        webView?.let { return it }
        return runCatching {
            BackgroundAwareWebView(appContext) {
                shouldKeepRunningInBackground()
            }.apply {
                setBackgroundColor(Color.BLACK)
                if (forceSoftwareLayer) {
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                }
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val createdWebView = this
                runCatching {
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(createdWebView, true)
                    }
                }
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = false
                    displayZoomControls = false
                    val defaultUa = userAgentString.orEmpty()
                    if (defaultUa.contains("; wv")) {
                        userAgentString = defaultUa.replace("; wv", "")
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    private val emptyPoster = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                    override fun getDefaultVideoPoster(): Bitmap = emptyPoster
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.scheme.equals("https", ignoreCase = true) &&
                            url.host.equals(PLAYER_HOST, ignoreCase = true)
                        ) {
                            if (request.isForMainFrame && url.path == PLAYER_PATH) {
                                val bytes = buildPlayerHtml().toByteArray(Charsets.UTF_8)
                                return WebResourceResponse(
                                    "text/html",
                                    "UTF-8",
                                    200,
                                    "OK",
                                    mapOf(
                                        "Referrer-Policy" to "strict-origin-when-cross-origin",
                                        "Cache-Control" to "no-store"
                                    ),
                                    ByteArrayInputStream(bytes)
                                )
                            }
                            // Prevent Chromium from resolving synthetic package-name host for /favicon.ico etc.
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                204,
                                "No Content",
                                mapOf("Cache-Control" to "no-store"),
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        if (request?.isForMainFrame == false) return false

                        val url = request?.url ?: return false
                        val host = url.host.orEmpty().lowercase()
                        val path = url.path.orEmpty()
                        val isAppHost = host == PLAYER_HOST.lowercase()
                        val isYouTubeEmbedFrame = (host == "www.youtube.com" || host == "www.youtube-nocookie.com") &&
                            (path.startsWith("/embed/") || path == "/")
                        if (isAppHost || isYouTubeEmbedFrame) return false

                        val isSignInNavigation = host == "accounts.google.com" ||
                            ((host == "www.youtube.com" || host == "m.youtube.com") &&
                                (path.startsWith("/signin") || path.startsWith("/ServiceLogin")))
                        if (isSignInNavigation) {
                            mainHandler.post { onSignInRequested() }
                            return true
                        }

                        if (request.hasGesture()) {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, url).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                appContext.startActivity(intent)
                            }
                        }
                        return true
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            detail?.didCrash()
                        } else {
                            null
                        }
                        Log.w(TAG, "WebView render process exited (didCrash=$crashed)")
                        mainHandler.post {
                            if (released) return@post
                            isPlayerReady = false
                            val containerToReattach = attachedContainer
                            val targetVideoId = lastLoadedVideoId ?: _embedState.value.videoId ?: pendingVideoId
                            val doomed = webView ?: view
                            doomed?.let { wv ->
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                runCatching { wv.destroy() }
                            }
                            webView = null
                            forceSoftwareLayer = true
                            if (rendererRecoveryAttempts < 1 && containerToReattach != null && targetVideoId != null) {
                                rendererRecoveryAttempts++
                                pendingVideoId = targetVideoId
                                attachTo(containerToReattach)
                            } else {
                                _embedState.update {
                                    it.copy(
                                        playing = false,
                                        buffering = false,
                                        errorMessage = "YouTube player renderer reset. Tap play to reload."
                                    )
                                }
                            }
                        }
                        return true
                    }
                }
                addJavascriptInterface(YouTubeJsBridge(), "AndroidYouTube")
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        v.post { flushPendingVideoIfReady() }
                    }

                    override fun onViewDetachedFromWindow(v: View) = Unit
                })
                loadUrl(PLAYER_URL)
            }.also { created ->
                webView = created
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to initialize WebView for YouTube Embedded Player", err)
            _embedState.update {
                it.copy(
                    playing = false,
                    buffering = false,
                    errorMessage = "Embedded WebView player unavailable on this device."
                )
            }
        }.getOrNull()
    }

    fun onHostResume() {
        if (released) return
        wasPlayingAtHostPause = false
        webView?.let { wv ->
            runCatching {
                wv.onResume()
                wv.resumeTimers()
            }
        }
    }

    fun onHostPause() {
        if (released) return
        if (webView != null) {
            runCatching { CookieManager.getInstance().flush() }
        }
        if (shouldKeepRunningInBackground()) {
            val wasPlaying = _embedState.value.playing || _embedState.value.buffering
            wasPlayingAtHostPause = wasPlaying && !userRequestedPause
            lastHostPauseElapsedMs = android.os.SystemClock.elapsedRealtime()
            webView?.let { wv ->
                runCatching {
                    wv.onResume()
                    wv.resumeTimers()
                }
            }
            if (wasPlayingAtHostPause) {
                mainHandler.postDelayed({
                    if (!released && backgroundPlayEnabled && !userRequestedPause && wasPlayingAtHostPause) {
                        val current = _embedState.value
                        if (!current.playing && current.videoId != null && isPlayerReady) {
                            runCatching { webView?.evaluateJavascript("window.playVideoCmd();", null) }
                        }
                    }
                }, 350L)
            }
        } else {
            wasPlayingAtHostPause = false
            runCatching { webView?.onPause() }
        }
    }

    fun attachTo(container: FrameLayout) {
        if (released) return
        attachedContainer = container
        val wv = getOrCreateWebView() ?: return
        if (wv.parent !== container) {
            val hadPreviousParent = wv.parent != null
            val wasActive = _embedState.value.playing || _embedState.value.buffering
            if (hadPreviousParent && wasActive && !userRequestedPause) {
                wasPlayingBeforeReparent = true
                lastReparentElapsedMs = android.os.SystemClock.elapsedRealtime()
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
            container.removeAllViews()
            container.addView(
                wv,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            wv.onResume()
            wv.resumeTimers()
            if (hadPreviousParent && wasActive && !userRequestedPause && isPlayerReady) {
                container.post {
                    if (!released && !userRequestedPause && _embedState.value.videoId != null && !_embedState.value.playing) {
                        wv.evaluateJavascript("window.playVideoCmd();", null)
                    }
                }
            }
            if (pendingVideoId != null) {
                container.post {
                    flushPendingVideoIfReady()
                }
            }
        } else if (pendingVideoId != null && isPlayerReady) {
            container.post {
                flushPendingVideoIfReady()
            }
        }
    }

    private fun flushPendingVideoIfReady() {
        if (released) return
        val wv = webView ?: return
        val pending = pendingVideoId ?: return
        if (isPlayerReady && wv.isAttachedToWindow) {
            pendingVideoId = null
            val quoted = JSONObject.quote(pending)
            runCatching { wv.evaluateJavascript("window.loadAndPlayVideo($quoted);", null) }
        }
    }

    override fun loadAndPlay(videoId: String, knownDurationSec: Int) {
        if (released) return
        mainHandler.post {
            userRequestedPause = false
            wasPlayingAtHostPause = false
            lastLoadedVideoId = videoId
            _embedState.value = YouTubeEmbedState(
                videoId = videoId,
                playing = false,
                buffering = true,
                positionMs = 0L,
                durationMs = knownDurationSec.toLong().coerceAtLeast(0L) * 1000L,
                errorMessage = null,
                isYouTubeSignedIn = checkYouTubeSessionCookies()
            )
            val wv = getOrCreateWebView() ?: return@post
            wv.onResume()
            wv.resumeTimers()
            if (isPlayerReady && wv.isAttachedToWindow) {
                pendingVideoId = null
                val quoted = JSONObject.quote(videoId)
                wv.evaluateJavascript("window.loadAndPlayVideo($quoted);", null)
            } else {
                pendingVideoId = videoId
            }
        }
    }

    override fun reloadCurrentVideo() {
        if (released) return
        mainHandler.post {
            userRequestedPause = false
            val targetId = lastLoadedVideoId ?: _embedState.value.videoId ?: pendingVideoId
            val signedIn = checkYouTubeSessionCookies()
            _embedState.update {
                it.copy(
                    buffering = targetId != null,
                    errorMessage = null,
                    isYouTubeSignedIn = signedIn
                )
            }
            val wv = webView ?: return@post
            isPlayerReady = false
            pendingVideoId = targetId
            wv.loadUrl(PLAYER_URL)
        }
    }

    override fun play() {
        if (released) return
        mainHandler.post {
            userRequestedPause = false
            val wv = webView ?: return@post
            wv.onResume()
            wv.resumeTimers()
            wv.evaluateJavascript("window.playVideoCmd();", null)
        }
    }

    override fun pause() {
        if (released) return
        mainHandler.post {
            userRequestedPause = true
            wasPlayingAtHostPause = false
            webView?.evaluateJavascript("window.pauseVideoCmd();", null)
        }
    }

    override fun seekTo(positionMs: Long) {
        if (released) return
        val sec = (positionMs / 1000.0).coerceAtLeast(0.0)
        mainHandler.post {
            _embedState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
            webView?.evaluateJavascript("window.seekToSec($sec);", null)
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        if (released) return
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mainHandler.post {
            webView?.evaluateJavascript("window.setPlaybackRateCmd($clamped);", null)
        }
    }

    override fun stopAndClear() {
        if (released) return
        pendingVideoId = null
        lastLoadedVideoId = null
        userRequestedPause = false
        wasPlayingAtHostPause = false
        mainHandler.post {
            val signedIn = if (webView != null) {
                checkYouTubeSessionCookies().also {
                    authPrefs.edit().putBoolean(KEY_YT_SIGNED_IN, it).apply()
                }
            } else {
                _embedState.value.isYouTubeSignedIn
            }
            _embedState.value = YouTubeEmbedState(isYouTubeSignedIn = signedIn)
            if (isPlayerReady) {
                webView?.evaluateJavascript("window.stopVideoCmd();", null)
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            webView?.let { wv ->
                runCatching { (wv.parent as? ViewGroup)?.removeView(wv) }
                runCatching { wv.removeJavascriptInterface("AndroidYouTube") }
                runCatching { wv.stopLoading() }
                runCatching { wv.destroy() }
            }
            webView = null
            attachedContainer = null
        }
    }

    private inner class YouTubeJsBridge {
        @JavascriptInterface
        fun onReady() {
            mainHandler.post {
                if (released) return@post
                isPlayerReady = true
                flushPendingVideoIfReady()
            }
        }

        @JavascriptInterface
        fun onStateChange(state: Int) {
            mainHandler.post {
                if (released) return@post
                when (state) {
                    1 -> {
                        userRequestedPause = false
                        wasPlayingBeforeReparent = false
                        rendererRecoveryAttempts = 0
                        _embedState.update { it.copy(playing = true, buffering = false, errorMessage = null) }
                    }
                    2 -> {
                        val now = android.os.SystemClock.elapsedRealtime()
                        val elapsedSinceHostPause = now - lastHostPauseElapsedMs
                        val elapsedSinceReparent = now - lastReparentElapsedMs
                        val resumeFromHostPause = backgroundPlayEnabled &&
                            !userRequestedPause &&
                            wasPlayingAtHostPause &&
                            elapsedSinceHostPause in 0..1600L
                        val resumeFromReparent = !userRequestedPause &&
                            wasPlayingBeforeReparent &&
                            elapsedSinceReparent in 0..1200L
                        if (resumeFromHostPause || resumeFromReparent) {
                            wasPlayingAtHostPause = false
                            wasPlayingBeforeReparent = false
                            webView?.evaluateJavascript("window.playVideoCmd();", null)
                        } else {
                            _embedState.update { it.copy(playing = false, buffering = false) }
                        }
                    }
                    3 -> _embedState.update { it.copy(buffering = true) }
                    0 -> {
                        wasPlayingAtHostPause = false
                        wasPlayingBeforeReparent = false
                        _embedState.update { it.copy(playing = false, buffering = false) }
                        onVideoEnded()
                    }
                    5 -> _embedState.update { it.copy(buffering = false) }
                }
            }
        }

        @JavascriptInterface
        fun onProgress(currentSec: Double, totalSec: Double) {
            mainHandler.post {
                if (released) return@post
                val posMs = if (currentSec.isFinite()) (currentSec * 1000.0).toLong().coerceAtLeast(0L) else 0L
                val durMs = if (totalSec.isFinite()) (totalSec * 1000.0).toLong().coerceAtLeast(0L) else 0L
                _embedState.update { state ->
                    state.copy(
                        positionMs = posMs,
                        durationMs = if (durMs > 0L) durMs else state.durationMs
                    )
                }
            }
        }

        @JavascriptInterface
        fun onError(code: Int) {
            mainHandler.post {
                if (released) return@post
                val msg = when (code) {
                    101, 150, 152, 153 -> "This track restricts embedded playback (code $code). Tap Next for another result."
                    100 -> "This YouTube track is unavailable or private."
                    else -> "YouTube player error (code $code)."
                }
                _embedState.update {
                    it.copy(
                        playing = false,
                        buffering = false,
                        errorMessage = msg
                    )
                }
            }
        }
    }

    private fun buildPlayerHtml(): String = """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background: #000000;
              overflow: hidden;
            }
            #player {
              width: 100%;
              height: 100%;
              border: 0;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            try {
              Object.defineProperty(document, 'hidden', { configurable: true, get: function() { return false; } });
              Object.defineProperty(document, 'visibilityState', { configurable: true, get: function() { return 'visible'; } });
              Object.defineProperty(document, 'webkitHidden', { configurable: true, get: function() { return false; } });
              Object.defineProperty(document, 'webkitVisibilityState', { configurable: true, get: function() { return 'visible'; } });
              var blockHidden = function(e) { e.stopImmediatePropagation(); };
              document.addEventListener('visibilitychange', blockHidden, true);
              document.addEventListener('webkitvisibilitychange', blockHidden, true);
              window.addEventListener('pagehide', blockHidden, true);
            } catch (e) {}
          </script>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer = null;
            var ticker = null;

            function startTicker() {
              stopTicker();
              ticker = setInterval(function() {
                if (ytPlayer && typeof ytPlayer.getCurrentTime === 'function') {
                  try {
                    var cur = ytPlayer.getCurrentTime() || 0;
                    var dur = ytPlayer.getDuration() || 0;
                    AndroidYouTube.onProgress(cur, dur);
                  } catch (e) {}
                }
              }, 250);
            }

            function stopTicker() {
              if (ticker) {
                clearInterval(ticker);
                ticker = null;
              }
            }

            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                width: '100%',
                height: '100%',
                host: 'https://www.youtube.com',
                playerVars: {
                  autoplay: 1,
                  playsinline: 1,
                  controls: 1,
                  rel: 0,
                  modestbranding: 1,
                  fs: 0,
                  iv_load_policy: 3,
                  enablejsapi: 1,
                  origin: '$PLAYER_ORIGIN',
                  widget_referrer: '$PLAYER_ORIGIN'
                },
                events: {
                  onReady: function() {
                    AndroidYouTube.onReady();
                  },
                  onStateChange: function(event) {
                    AndroidYouTube.onStateChange(event.data);
                    if (event.data === 1) {
                      startTicker();
                    } else if (event.data === 0 || event.data === 2) {
                      stopTicker();
                      try {
                        var cur = ytPlayer.getCurrentTime() || 0;
                        var dur = ytPlayer.getDuration() || 0;
                        AndroidYouTube.onProgress(cur, dur);
                      } catch (e) {}
                    }
                  },
                  onError: function(event) {
                    stopTicker();
                    AndroidYouTube.onError(event.data);
                  }
                }
              });
              try {
                var frame = document.querySelector('#player, iframe');
                if (frame && frame.tagName === 'IFRAME') {
                  frame.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                  frame.setAttribute('allow', 'autoplay; encrypted-media; picture-in-picture');
                }
              } catch (e) {}
            }

            window.loadAndPlayVideo = function(videoId) {
              if (!ytPlayer) return;
              try {
                ytPlayer.loadVideoById({ videoId: videoId, startSeconds: 0 });
              } catch (e) {}
            };

            window.playVideoCmd = function() {
              if (!ytPlayer) return;
              try { ytPlayer.playVideo(); } catch (e) {}
            };

            window.pauseVideoCmd = function() {
              if (!ytPlayer) return;
              try { ytPlayer.pauseVideo(); } catch (e) {}
            };

            window.seekToSec = function(sec) {
              if (!ytPlayer) return;
              try { ytPlayer.seekTo(sec, true); } catch (e) {}
            };

            window.setPlaybackRateCmd = function(rate) {
              if (!ytPlayer || typeof ytPlayer.setPlaybackRate !== 'function') return;
              try { ytPlayer.setPlaybackRate(rate); } catch (e) {}
            };

            window.stopVideoCmd = function() {
              stopTicker();
              if (!ytPlayer) return;
              try { ytPlayer.stopVideo(); } catch (e) {}
            };
          </script>
        </body>
        </html>
    """.trimIndent()

    private companion object {
        const val TAG = "YouTubePlayerHolder"
        const val AUTH_PREFS_NAME = "soundpulse_yt_auth"
        const val KEY_YT_SIGNED_IN = "signed_in"
        val PLAYER_HOST: String = BuildConfig.APPLICATION_ID
        val PLAYER_ORIGIN: String = "https://$PLAYER_HOST"
        const val PLAYER_PATH: String = "/player.html"
        val PLAYER_URL: String = "$PLAYER_ORIGIN$PLAYER_PATH"

        fun checkYouTubeSessionCookies(): Boolean {
            return runCatching {
                val cm = CookieManager.getInstance()
                val ytCookies = cm.getCookie("https://www.youtube.com").orEmpty()
                val googleCookies = cm.getCookie("https://accounts.google.com").orEmpty()
                val combined = "$ytCookies; $googleCookies"
                combined.contains("SID=") ||
                    combined.contains("SAPISID=") ||
                    combined.contains("__Secure-1PSID=") ||
                    combined.contains("__Secure-3PSID=") ||
                    combined.contains("LOGIN_INFO=")
            }.getOrDefault(false)
        }
    }
}

internal fun isEmulatorHost(): Boolean {
    val fingerprint = Build.FINGERPRINT.orEmpty()
    val model = Build.MODEL.orEmpty()
    val manufacturer = Build.MANUFACTURER.orEmpty()
    val brand = Build.BRAND.orEmpty()
    val device = Build.DEVICE.orEmpty()
    val hardware = Build.HARDWARE.orEmpty()
    val product = Build.PRODUCT.orEmpty()
    return fingerprint.startsWith("generic") ||
        fingerprint.startsWith("unknown") ||
        fingerprint.contains("emulator", ignoreCase = true) ||
        model.contains("google_sdk", ignoreCase = true) ||
        model.contains("Emulator", ignoreCase = true) ||
        model.contains("Android SDK built for", ignoreCase = true) ||
        manufacturer.contains("Genymotion", ignoreCase = true) ||
        (brand.startsWith("generic") && device.startsWith("generic")) ||
        hardware.contains("goldfish", ignoreCase = true) ||
        hardware.contains("ranchu", ignoreCase = true) ||
        hardware.contains("cutf_cvm", ignoreCase = true) ||
        hardware.contains("vbox86", ignoreCase = true) ||
        product.contains("sdk", ignoreCase = true) ||
        product.contains("emulator", ignoreCase = true) ||
        product.contains("simulator", ignoreCase = true)
}
