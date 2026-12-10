package com.henrisusanto.creativeislandhub.ui.player

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import androidx.annotation.Keep

/**
 * JavaScript-to-Kotlin bridge invoked by `assets/player.html`.
 *
 * All callbacks are non-sensitive playback state notifications marshaled onto the main thread.
 * Do not add privileged actions or data-access methods here, as `addJavascriptInterface` is
 * visible to frames hosted inside the WebView.
 */
@Keep
class YouTubePlayerBridge(
    private val onReadyCallback: () -> Unit,
    private val onStateChangeCallback: (Int) -> Unit,
    private val onErrorCallback: (Int) -> Unit,
    private val onAutoplayBlockedCallback: () -> Unit,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {

    @JavascriptInterface
    fun onReady() {
        mainHandler.post(onReadyCallback)
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        mainHandler.post { onStateChangeCallback(state) }
    }

    @JavascriptInterface
    fun onError(errorCode: Int) {
        mainHandler.post { onErrorCallback(errorCode) }
    }

    @JavascriptInterface
    fun onAutoplayBlocked() {
        mainHandler.post(onAutoplayBlockedCallback)
    }

    companion object {
        const val INTERFACE_NAME = "AndroidPlayer"
    }
}
