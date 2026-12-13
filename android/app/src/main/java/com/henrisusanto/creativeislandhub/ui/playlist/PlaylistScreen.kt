package com.henrisusanto.creativeislandhub.ui.playlist

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.LoadingState
import com.henrisusanto.creativeislandhub.ui.common.Thumbnail
import com.henrisusanto.creativeislandhub.ui.common.VideoRow
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.ui.components.BannerAdView
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    galleryId: String,
    onBack: () -> Unit,
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
    viewModel: GalleryViewModel = rememberGalleryViewModel(),
    isAdsEnabled: Boolean = false,
    bannerAdUnitId: String? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.playlist_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        when (val state = uiState) {
            GalleryUiState.Loading -> LoadingState(Modifier.padding(paddingValues))
            is GalleryUiState.Error -> ErrorState(
                message = state.error.message(),
                onRetry = viewModel::load,
                modifier = Modifier.padding(paddingValues),
            )
            GalleryUiState.Empty -> EmptyState(
                message = stringResource(R.string.empty_galleries),
                modifier = Modifier.padding(paddingValues),
            )
            is GalleryUiState.Success -> {
                val gallery = state.galleries.firstOrNull { it.id == galleryId }
                if (gallery == null) {
                    EmptyState(
                        message = stringResource(R.string.gallery_not_found),
                        modifier = Modifier.padding(paddingValues),
                    )
                } else {
                    PlaylistContent(
                        gallery = gallery,
                        bookmarks = bookmarks,
                        onVideoClick = onVideoClick,
                        onToggleBookmark = viewModel::toggleBookmark,
                        isAdsEnabled = isAdsEnabled,
                        bannerAdUnitId = bannerAdUnitId,
                        modifier = Modifier.padding(paddingValues),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistContent(
    gallery: Gallery,
    bookmarks: List<BookmarkedVideo>,
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
    onToggleBookmark: (galleryId: String, videoId: String) -> Unit,
    isAdsEnabled: Boolean = false,
    bannerAdUnitId: String? = null,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("playlist_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { GalleryHeader(gallery = gallery) }
        itemsIndexed(
            items = gallery.videos,
            key = { index, video -> "${gallery.id}-${video.id}-$index" },
        ) { index, video ->
            VideoRow(
                video = video,
                onClick = { onVideoClick(gallery.id, index) },
                isBookmarked = bookmarks.any {
                    it.galleryId == gallery.id && it.videoId == video.id
                },
                onToggleBookmark = { onToggleBookmark(gallery.id, video.id) },
                testTag = "playlist_video_${video.id}",
            )
        }
        if (isAdsEnabled && !bannerAdUnitId.isNullOrBlank()) {
            item(key = "playlist_banner") {
                BannerAdView(
                    adUnitId = bannerAdUnitId,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun GalleryHeader(gallery: Gallery) {
    Column {
        Thumbnail(
            model = gallery.effectiveThumbnail,
            contentDescription = stringResource(
                R.string.gallery_thumbnail_description,
                gallery.title,
            ),
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        Column(Modifier.padding(16.dp)) {
            Text(
                text = gallery.title,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.video_count,
                    gallery.videoCount,
                    gallery.videoCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
