package com.henrisusanto.creativeislandhub.ui.player

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.henrisusanto.creativeislandhub.ui.common.findActivity
import org.json.JSONObject

private const val ASSET_HOST = "appassets.androidplatform.net"
private const val PLAYER_ORIGIN = "https://$ASSET_HOST"
private const val PLAYER_URL = "$PLAYER_ORIGIN/assets/player.html"
private val EXTERNAL_SCHEMES = setOf("http", "https")

/**
 * Imperative play/pause command for an already-loaded video.
 */
sealed interface PlayerAction {
    val token: Long

    data class Play(override val token: Long) : PlayerAction
    data class Pause(override val token: Long) : PlayerAction
}

/**
 * Embeds the official YouTube IFrame Player API via `WebViewAssetLoader`.
 *
 * Avoids `file://` URLs so YouTube receives a valid HTTPS origin and `Referer` header.
 *
 * Events cross the JS boundary through `WebViewCompat.addWebMessageListener` with an origin
 * allowlist. Older WebView versions fall back to the annotated JavaScript interface.
 */
// The legacy fallback interface carries @JavascriptInterface; suppress AGP/Kotlin lint false positive.
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun YouTubePlayerWebView(
    videoId: String?,
    loadToken: Long,
    pageReloadToken: Long,
    autoplayOnLoad: Boolean,
    playerAction: PlayerAction?,
    isPlaying: Boolean,
    onReady: () -> Unit,
    onStateChange: (Int) -> Unit,
    onError: (Int) -> Unit,
    onAutoplayBlocked: () -> Unit,
    onAppBackgrounded: () -> Unit,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentAutoplayOnLoad by rememberUpdatedState(autoplayOnLoad)
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnStateChange by rememberUpdatedState(onStateChange)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnAutoplayBlocked by rememberUpdatedState(onAutoplayBlocked)
    val currentOnAppBackgrounded by rememberUpdatedState(onAppBackgrounded)
    val currentOnShowCustomView by rememberUpdatedState(onShowCustomView)
    val currentOnHideCustomView by rememberUpdatedState(onHideCustomView)

    var isPageLoaded by remember { mutableStateOf(false) }
    var lastLoadedToken by remember { mutableLongStateOf(-1L) }
    var lastPageReloadToken by remember { mutableLongStateOf(pageReloadToken) }
    var lastActionToken by remember { mutableLongStateOf(playerAction?.token ?: -1L) }

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val bridge = remember {
        YouTubePlayerBridge(
            onReadyCallback = { currentOnReady() },
            onStateChangeCallback = { currentOnStateChange(it) },
            onErrorCallback = { currentOnError(it) },
            onAutoplayBlockedCallback = { currentOnAutoplayBlocked() },
        )
    }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(Color.BLACK)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false

            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(
                    this,
                    YouTubePlayerBridge.INTERFACE_NAME,
                    setOf(PLAYER_ORIGIN),
                ) { _, message, sourceOrigin, isMainFrame, _ ->
                    val data = message.data
                    val fromPlayer = isMainFrame &&
                        sourceOrigin.toString().trimEnd('/') == PLAYER_ORIGIN
                    if (fromPlayer && data != null) {
                        dispatchBridgeMessage(
                            json = data,
                            onReady = { currentOnReady() },
                            onStateChange = { currentOnStateChange(it) },
                            onError = { currentOnError(it) },
                            onAutoplayBlocked = { currentOnAutoplayBlocked() },
                        )
                    }
                }
            } else {
                addJavascriptInterface(bridge, YouTubePlayerBridge.INTERFACE_NAME)
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    return assetLoader.shouldInterceptRequest(uri)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageLoaded = true
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    if (request.isForMainFrame && uri.host != ASSET_HOST) {
                        if (uri.scheme?.lowercase() in EXTERNAL_SCHEMES) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, uri)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                        return true
                    }
                    return false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        currentOnShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    currentOnHideCustomView()
                }
            }

            loadUrl(PLAYER_URL)
        }
    }

    val touchHandler = remember(context) {
        val configuration = ViewConfiguration.get(context)
        PlayerTouchHandler(
            onTap = {},
            onSwipeUp = {},
            onSwipeDown = {},
            touchSlop = configuration.scaledTouchSlop.toFloat(),
            swipeThreshold = 120f * context.resources.displayMetrics.density,
        )
    }
    SideEffect {
        touchHandler.updateCallbacks(onTap, onSwipeUp, onSwipeDown)
    }
    webView.setOnTouchListener { _, event -> touchHandler.onTouchEvent(event) }

    LaunchedEffect(pageReloadToken) {
        if (pageReloadToken == lastPageReloadToken) return@LaunchedEffect
        lastPageReloadToken = pageReloadToken
        isPageLoaded = false
        lastLoadedToken = -1L
        webView.loadUrl(PLAYER_URL)
    }

    LaunchedEffect(isPageLoaded, videoId, loadToken) {
        if (!isPageLoaded || videoId.isNullOrBlank()) return@LaunchedEffect
        if (lastLoadedToken == loadToken) return@LaunchedEffect
        lastLoadedToken = loadToken
        val quotedId = JSONObject.quote(videoId)
        webView.evaluateJavascript("loadVideo($quotedId, $currentAutoplayOnLoad);", null)
    }

    LaunchedEffect(isPageLoaded, playerAction) {
        if (!isPageLoaded || playerAction == null) return@LaunchedEffect
        if (playerAction.token == lastActionToken) return@LaunchedEffect
        lastActionToken = playerAction.token
        val script = when (playerAction) {
            is PlayerAction.Play -> "play();"
            is PlayerAction.Pause -> "pause();"
        }
        webView.evaluateJavascript(script, null)
    }

    LaunchedEffect(isPlaying) {
        webView.keepScreenOn = isPlaying
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val isConfigChange = context.findActivity()?.isChangingConfigurations == true
                    if (!isConfigChange) {
                        currentOnAppBackgrounded()
                    }
                    if (isPageLoaded) {
                        webView.evaluateJavascript("pause();", null)
                    }
                    webView.onPause()
                }
                Lifecycle.Event.ON_START -> {
                    webView.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            currentOnHideCustomView()
            webView.keepScreenOn = false
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                runCatching {
                    WebViewCompat.removeWebMessageListener(
                        webView,
                        YouTubePlayerBridge.INTERFACE_NAME,
                    )
                }
            }
            webView.removeJavascriptInterface(YouTubePlayerBridge.INTERFACE_NAME)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier,
    )
}

/**
 * Handles both the WebMessageListener JSON envelope and the legacy bridge method calls.
 */
private fun dispatchBridgeMessage(
    json: String,
    onReady: () -> Unit,
    onStateChange: (Int) -> Unit,
    onError: (Int) -> Unit,
    onAutoplayBlocked: () -> Unit,
) {
    val message = runCatching { JSONObject(json) }.getOrNull() ?: return
    when (message.optString("type")) {
        "ready" -> onReady()
        "state" -> onStateChange(message.optInt("state"))
        "error" -> onError(message.optInt("code", -1))
        "autoplayBlocked" -> onAutoplayBlocked()
    }
}
