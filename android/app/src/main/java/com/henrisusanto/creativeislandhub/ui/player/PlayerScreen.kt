package com.henrisusanto.creativeislandhub.ui.player

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.ui.bookmark.resolveBookmarks
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.LoadingState
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.PlayerEffect
import com.henrisusanto.creativeislandhub.viewmodel.PlayerPlaybackState
import com.henrisusanto.creativeislandhub.viewmodel.PlayerQueueItem
import com.henrisusanto.creativeislandhub.viewmodel.PlayerUiState
import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import com.henrisusanto.creativeislandhub.viewmodel.PlayerViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun PlayerScreen(
    galleryId: String,
    videoIndex: Int,
    onBack: () -> Unit,
    fromBookmarks: Boolean = false,
    galleryViewModel: GalleryViewModel = rememberGalleryViewModel(),
    playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
    playerContent: (@Composable (Modifier) -> Unit)? = null,
) {
    val galleryUiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by galleryViewModel.bookmarks.collectAsStateWithLifecycle()
    val galleries = (galleryUiState as? GalleryUiState.Success)?.galleries

    if (galleries != null) {
        val gallery = galleries.firstOrNull { it.id == galleryId }
        if (gallery == null) {
            PlayerScreenBackground {
                EmptyState(
                    message = stringResource(R.string.video_not_found),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return
        }
        if (gallery.videos.isEmpty()) {
            PlayerScreenBackground {
                EmptyState(
                    message = stringResource(R.string.empty_videos),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return
        }

        val queue: List<PlayerQueueItem>
        val initialIndex: Int
        val queueKey: String
        if (fromBookmarks) {
            // Favorit queue: every playable bookmark in "newest saved first"
            // order, possibly across galleries. Playback stops at the end.
            //
            // The list is frozen when the player opens, so removing a bookmark
            // does not drop the video that is playing now from the queue.
            val initialBookmarks = remember(galleryId, videoIndex) { bookmarks }
            queue = resolveBookmarks(initialBookmarks, galleries).map { item ->
                PlayerQueueItem(
                    galleryId = item.galleryId,
                    galleryTitle = item.galleryTitle,
                    video = item.video,
                )
            }
            val startVideoId = gallery.videos.getOrNull(videoIndex)?.id
            initialIndex = queue.indexOfFirst {
                it.galleryId == galleryId && it.video.id == startVideoId
            }
            queueKey = PlayerViewModel.BOOKMARKS_QUEUE_KEY
        } else {
            queue = gallery.videos.map { video ->
                PlayerQueueItem(
                    galleryId = gallery.id,
                    galleryTitle = gallery.title,
                    video = video,
                )
            }
            initialIndex = videoIndex
            queueKey = PlayerViewModel.galleryQueueKey(gallery.id)
        }

        if (initialIndex < 0 || queue.isEmpty()) {
            PlayerScreenBackground {
                EmptyState(
                    message = stringResource(R.string.video_not_found),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return
        }

        PlayerScreenContent(
            queue = queue,
            initialIndex = initialIndex,
            queueKey = queueKey,
            onBack = onBack,
            playerViewModel = playerViewModel,
            onVideoPlaying = { playedGalleryId, video ->
                galleryViewModel.recordWatched(playedGalleryId, video.id)
            },
            onVideoCompleted = { completedGalleryId, videoId ->
                galleryViewModel.recordVideoCompleted(completedGalleryId, videoId)
            },
            bookmarks = bookmarks,
            onToggleBookmark = galleryViewModel::toggleBookmark,
            playerContent = playerContent,
        )
        return
    }

    PlayerScreenBackground {
        when (val state = galleryUiState) {
            GalleryUiState.Loading -> LoadingState(Modifier.fillMaxSize())
            is GalleryUiState.Error -> ErrorState(
                message = state.error.message(),
                onRetry = galleryViewModel::load,
                modifier = Modifier.fillMaxSize(),
            )
            GalleryUiState.Empty -> EmptyState(
                message = stringResource(R.string.empty_galleries),
                modifier = Modifier.fillMaxSize(),
            )
            is GalleryUiState.Success -> EmptyState(
                message = stringResource(R.string.video_not_found),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PlayerScreenBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Plays the videos of one gallery, starting at [initialIndex]. */
@Composable
fun PlayerScreenContent(
    gallery: Gallery,
    initialIndex: Int,
    onBack: () -> Unit,
    playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
    onVideoPlaying: (Video) -> Unit = {},
    onVideoCompleted: (galleryId: String, videoId: String) -> Unit = { _, _ -> },
    playerContent: (@Composable (Modifier) -> Unit)? = null,
) {
    PlayerScreenContent(
        queue = gallery.videos.map { video ->
            PlayerQueueItem(
                galleryId = gallery.id,
                galleryTitle = gallery.title,
                video = video,
            )
        },
        initialIndex = initialIndex,
        queueKey = PlayerViewModel.galleryQueueKey(gallery.id),
        onBack = onBack,
        playerViewModel = playerViewModel,
        onVideoPlaying = { _, video -> onVideoPlaying(video) },
        onVideoCompleted = onVideoCompleted,
        playerContent = playerContent,
    )
}

/** Plays [queue] starting at [initialIndex]. The queue may span galleries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreenContent(
    queue: List<PlayerQueueItem>,
    initialIndex: Int,
    queueKey: String,
    onBack: () -> Unit,
    playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
    onVideoPlaying: (galleryId: String, video: Video) -> Unit = { _, _ -> },
    onVideoCompleted: (galleryId: String, videoId: String) -> Unit = { _, _ -> },
    bookmarks: List<BookmarkedVideo> = emptyList(),
    onToggleBookmark: (galleryId: String, videoId: String) -> Unit = { _, _ -> },
    playerContent: (@Composable (Modifier) -> Unit)? = null,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(queueKey, initialIndex, queue) {
        playerViewModel.bindQueue(
            queue = queue,
            initialIndex = initialIndex,
            queueKey = queueKey,
        )
    }

    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()

    var recordedVideoId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.playbackState, uiState.currentVideo?.id) {
        val video = uiState.currentVideo
        if (uiState.playbackState == PlayerPlaybackState.PLAYING &&
            video != null &&
            video.id != recordedVideoId
        ) {
            recordedVideoId = video.id
            onVideoPlaying(uiState.galleryId, video)
        }
        if (video != null) {
            when (uiState.playbackState) {
                PlayerPlaybackState.PLAYING -> AnalyticsLogger.logVideoState(
                    event = "video_play",
                    galleryId = uiState.galleryId,
                    videoId = video.id,
                )

                PlayerPlaybackState.PAUSED -> AnalyticsLogger.logVideoState(
                    event = "video_pause",
                    galleryId = uiState.galleryId,
                    videoId = video.id,
                )

                else -> Unit
            }
        }
    }

    LaunchedEffect(uiState.error, uiState.currentVideo?.id) {
        val error = uiState.error ?: return@LaunchedEffect
        val videoId = uiState.currentVideo?.id ?: return@LaunchedEffect
        AnalyticsLogger.logVideoError(uiState.galleryId, videoId, error.code)
    }

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember {
        mutableStateOf<WebChromeClient.CustomViewCallback?>(null)
    }
    val isFullscreen = customView != null

    val exitFullscreen: () -> Unit = {
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        callback?.onCustomViewHidden()
    }

    BackHandler(enabled = isFullscreen) {
        exitFullscreen()
    }

    // System back follows the same rule as the top-bar arrow: out of the
    // fullscreen player there is nothing more to consume, so hand the press to
    // the caller, which returns to the screen that opened the player.
    BackHandler(enabled = !isFullscreen) {
        onBack()
    }

    LaunchedEffect(uiState.currentIndex) {
        snackbarHostState.currentSnackbarData?.dismiss()
    }

    LaunchedEffect(playerViewModel) {
        playerViewModel.effects.collectLatest { effect ->
            when (effect) {
                is PlayerEffect.ShowErrorSnackbar -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = context.getString(effect.error.messageRes()),
                        duration = SnackbarDuration.Long,
                    )
                }

                is PlayerEffect.VideoCompleted -> {
                    AnalyticsLogger.logVideoState(
                        event = "video_complete",
                        galleryId = effect.galleryId,
                        videoId = effect.videoId,
                    )
                    onVideoCompleted(effect.galleryId, effect.videoId)
                }
            }
        }
    }

    val onWatchOnYouTube: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.galleryTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color.White,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color.Black,
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(Color.Black),
        ) {
            PlayerViewport(
                uiState = uiState,
                onReady = playerViewModel::onPlayerReady,
                onStateChange = playerViewModel::onPlayerStateChange,
                onError = playerViewModel::onPlayerError,
                onAutoplayBlocked = playerViewModel::onAutoplayBlocked,
                onAppBackgrounded = playerViewModel::onAppBackgrounded,
                onPlayClick = playerViewModel::play,
                onRetryClick = playerViewModel::retry,
                onTap = {
                    if (uiState.isPlaying) playerViewModel.pause() else playerViewModel.play()
                },
                onSwipeUp = playerViewModel::next,
                onSwipeDown = playerViewModel::previous,
                onWatchOnYouTube = onWatchOnYouTube,
                onShowCustomView = { viewFromChrome, callback ->
                    customView = viewFromChrome
                    customViewCallback = callback
                },
                onHideCustomView = {
                    customView = null
                    customViewCallback = null
                },
                modifier = Modifier.fillMaxSize(),
                playerContent = playerContent,
            )

            val currentVideo = uiState.currentVideo
            PlayerTitleOverlay(
                uiState = uiState,
                isBookmarked = currentVideo != null && bookmarks.any { bookmark ->
                    bookmark.galleryId == uiState.galleryId &&
                        bookmark.videoId == currentVideo.id
                },
                onToggleBookmark = {
                    val video = uiState.currentVideo
                    if (video != null) {
                        onToggleBookmark(uiState.galleryId, video.id)
                    }
                },
            )
        }
    }

    val activeCustomView = customView
    if (activeCustomView != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            AndroidView(
                factory = {
                    (activeCustomView.parent as? ViewGroup)?.removeView(activeCustomView)
                    activeCustomView
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PlayerTitleOverlay(
    uiState: PlayerUiState,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val video = uiState.currentVideo ?: return
    // Diletakkan di area seperenam bawah layar, bukan di tepi bawah.
    val bottomGap = (LocalConfiguration.current.screenHeightDp / 10).dp
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomGap)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.8f),
                        ),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = video.title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(8.dp))
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("player_bookmark_toggle"),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) {
                            Icons.Filled.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = stringResource(
                            if (isBookmarked) {
                                R.string.remove_bookmark
                            } else {
                                R.string.add_bookmark
                            },
                        ),
                        tint = Color.White,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.player_position,
                    uiState.currentIndex + 1,
                    uiState.videos.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}
