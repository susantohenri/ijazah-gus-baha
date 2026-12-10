package com.henrisusanto.creativeislandhub.ui.player

import android.view.View
import android.webkit.WebChromeClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.viewmodel.PlayerError
import com.henrisusanto.creativeislandhub.viewmodel.PlayerPlaybackState
import com.henrisusanto.creativeislandhub.viewmodel.PlayerUiState
import kotlin.math.abs

/**
 * The player surface: WebView (or an injected test double) plus its overlays.
 *
 * [playerContent] replaces only the WebView so tests can exercise overlays
 * without loading YouTube.
 */
@Composable
internal fun PlayerViewport(
    uiState: PlayerUiState,
    onReady: () -> Unit,
    onStateChange: (Int) -> Unit,
    onError: (Int) -> Unit,
    onAutoplayBlocked: () -> Unit,
    onAppBackgrounded: () -> Unit,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    onPlayClick: () -> Unit,
    onRetryClick: () -> Unit,
    onWatchOnYouTube: (String) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit,
    modifier: Modifier = Modifier,
    playerContent: (@Composable (Modifier) -> Unit)? = null,
) {
    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (playerContent != null) {
            playerContent(Modifier.fillMaxSize())
            PlayerGestureSurface(
                onTap = onTap,
                onSwipeUp = onSwipeUp,
                onSwipeDown = onSwipeDown,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            YouTubePlayerWebView(
                videoId = uiState.currentVideoId,
                loadToken = uiState.loadToken,
                pageReloadToken = uiState.pageReloadToken,
                autoplayOnLoad = uiState.autoplayOnLoad,
                playerAction = uiState.playerAction,
                isPlaying = uiState.isPlaying,
                onReady = onReady,
                onStateChange = onStateChange,
                onError = onError,
                onAutoplayBlocked = onAutoplayBlocked,
                onAppBackgrounded = onAppBackgrounded,
                onTap = onTap,
                onSwipeUp = onSwipeUp,
                onSwipeDown = onSwipeDown,
                onShowCustomView = onShowCustomView,
                onHideCustomView = onHideCustomView,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (uiState.error != null) {
            PlayerErrorOverlay(
                error = uiState.error,
                canRetry = uiState.error.canRetry,
                watchOnYouTubeUrl = uiState.currentVideo?.youtubeUrl,
                onRetry = onRetryClick,
                onWatchOnYouTube = onWatchOnYouTube,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (uiState.showPlayOverlay) {
            PlayOverlay(
                autoplayBlocked = uiState.autoplayBlocked,
                onPlay = onPlayClick,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (
            uiState.playbackState == PlayerPlaybackState.LOADING &&
            !uiState.isPlayerReady
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

/**
 * Full-screen tap/drag layer above the video surface.
 *
 * Tap toggles play/pause. A vertical swipe up goes to the previous video and
 * a swipe down goes to the next one. The gesture layer also keeps the embedded
 * player from handling taps itself.
 */
@Composable
private fun PlayerGestureSurface(
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .testTag("player_gesture_surface")
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val swipeThreshold = with(density) { 120.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    var total = Offset.Zero
                    var previousPosition = down.position
                    var swipeHappened = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        total += change.position - previousPosition
                        previousPosition = change.position
                        if (!swipeHappened &&
                            abs(total.y) > swipeThreshold &&
                            abs(total.y) > abs(total.x)
                        ) {
                            swipeHappened = true
                            event.changes.forEach { it.consume() }
                        }
                    }
                    when {
                        swipeHappened -> if (total.y < 0f) onSwipeUp() else onSwipeDown()
                        total.getDistance() <= swipeThreshold -> onTap()
                    }
                }
            },
    )
}

@Composable
private fun PlayOverlay(
    autoplayBlocked: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val playLabel = stringResource(R.string.play_video)
            FilledIconButton(
                onClick = onPlay,
                modifier = Modifier
                    .size(64.dp)
                    .testTag("player_play_overlay")
                    .semantics { contentDescription = playLabel },
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
            }
            if (autoplayBlocked) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = stringResource(R.string.player_autoplay_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerErrorOverlay(
    error: PlayerError,
    canRetry: Boolean,
    watchOnYouTubeUrl: String?,
    onRetry: () -> Unit,
    onWatchOnYouTube: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(36.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(error.messageRes()),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (canRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("player_error_retry"),
                ) {
                    Text(text = stringResource(R.string.retry_playback), color = Color.White)
                }
            }
            if (!canRetry && watchOnYouTubeUrl != null) {
                OutlinedButton(
                    onClick = { onWatchOnYouTube(watchOnYouTubeUrl) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("player_error_watch_youtube"),
                ) {
                    Text(text = stringResource(R.string.watch_on_youtube), color = Color.White)
                }
            }
        }
    }
}

internal fun PlayerError.messageRes(): Int = when (this) {
    is PlayerError.ApiLoadFailed -> R.string.player_error_api_load_failed
    is PlayerError.EmbedNotAllowed -> R.string.player_error_embed_not_allowed
    is PlayerError.VideoUnavailable -> R.string.player_error_video_unavailable
    is PlayerError.PlaybackError -> R.string.player_error_playback
}
