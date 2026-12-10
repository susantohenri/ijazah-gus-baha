package com.henrisusanto.creativeislandhub.ui.player

import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.LoadingState
import com.henrisusanto.creativeislandhub.ui.common.findActivity
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.PlayerEffect
import com.henrisusanto.creativeislandhub.viewmodel.PlayerViewModel
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    galleryId: String,
    videoIndex: Int,
    onBack: () -> Unit,
    galleryViewModel: GalleryViewModel = rememberGalleryViewModel(),
    playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
) {
    val galleryUiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
    val gallery = (galleryUiState as? GalleryUiState.Success)?.galleries?.firstOrNull {
        it.id == galleryId
    }

    if (gallery != null) {
        if (gallery.videos.isEmpty()) {
            Scaffold(
                topBar = { PlayerTopBar(stringResource(R.string.player_title), onBack) },
            ) { paddingValues ->
                EmptyState(
                    message = stringResource(R.string.empty_videos),
                    modifier = Modifier.padding(paddingValues),
                )
            }
        } else {
            PlayerScreenContent(
                gallery = gallery,
                initialIndex = videoIndex,
                onBack = onBack,
                playerViewModel = playerViewModel,
            )
        }
        return
    }

    Scaffold(
        topBar = { PlayerTopBar(stringResource(R.string.player_title), onBack) },
    ) { paddingValues ->
        when (val state = galleryUiState) {
            GalleryUiState.Loading -> LoadingState(Modifier.padding(paddingValues))
            is GalleryUiState.Error -> ErrorState(
                message = state.error.message(),
                onRetry = galleryViewModel::load,
                modifier = Modifier.padding(paddingValues),
            )
            GalleryUiState.Empty -> EmptyState(
                message = stringResource(R.string.empty_galleries),
                modifier = Modifier.padding(paddingValues),
            )
            is GalleryUiState.Success -> EmptyState(
                message = stringResource(R.string.video_not_found),
                modifier = Modifier.padding(paddingValues),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreenContent(
    gallery: Gallery,
    initialIndex: Int,
    onBack: () -> Unit,
    playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
    playerContent: (@Composable (Modifier) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(gallery, initialIndex) {
        playerViewModel.bindPlaylist(gallery, initialIndex)
    }

    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()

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

    DisposableEffect(isFullscreen, view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            if (isFullscreen) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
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
            }
        }
    }

    val onWatchOnYouTube: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                if (!isFullscreen) {
                    PlayerTopBar(
                        title = uiState.galleryTitle.ifBlank {
                            stringResource(R.string.player_title)
                        },
                        onBack = onBack,
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { paddingValues ->
            val playerBox: @Composable (Modifier) -> Unit = { boxModifier ->
                PlayerViewport(
                    uiState = uiState,
                    onReady = playerViewModel::onPlayerReady,
                    onStateChange = playerViewModel::onPlayerStateChange,
                    onError = playerViewModel::onPlayerError,
                    onAutoplayBlocked = playerViewModel::onAutoplayBlocked,
                    onAppBackgrounded = playerViewModel::onAppBackgrounded,
                    onPlayClick = playerViewModel::play,
                    onRetryClick = playerViewModel::retry,
                    onNextClick = playerViewModel::next,
                    onPreviousClick = playerViewModel::previous,
                    onWatchOnYouTube = onWatchOnYouTube,
                    onShowCustomView = { viewFromChrome, callback ->
                        customView = viewFromChrome
                        customViewCallback = callback
                    },
                    onHideCustomView = {
                        customView = null
                        customViewCallback = null
                    },
                    modifier = boxModifier,
                    playerContent = playerContent,
                )
            }

            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val showSecondaryContent = uiState.error == null && !uiState.showPlayOverlay
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(if (showSecondaryContent) 1.4f else 1f)
                            .fillMaxHeight()
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        playerBox(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                    }
                    if (showSecondaryContent) {
                        VideoInfoAndControls(
                            uiState = uiState,
                            onPrevious = playerViewModel::previous,
                            onPlay = playerViewModel::play,
                            onPause = playerViewModel::pause,
                            onNext = playerViewModel::next,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    playerBox(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    if (showSecondaryContent) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            VideoInfoAndControls(
                                uiState = uiState,
                                onPrevious = playerViewModel::previous,
                                onPlay = playerViewModel::play,
                                onPause = playerViewModel::pause,
                                onNext = playerViewModel::next,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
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
}
