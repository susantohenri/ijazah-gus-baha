package com.henrisusanto.creativeislandhub.ui.bookmark

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.LoadingState
import com.henrisusanto.creativeislandhub.ui.common.VideoRow
import com.henrisusanto.creativeislandhub.ui.common.formatDuration
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.ui.components.BannerAdView
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkScreen(
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
    viewModel: GalleryViewModel = rememberGalleryViewModel(),
    onOpenSettings: () -> Unit = {},
    isAdsEnabled: Boolean = false,
    bannerAdUnitId: String? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.bookmarks_title)) },
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.open_settings),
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
            is GalleryUiState.Success -> BookmarkContent(
                bookmarks = bookmarks,
                galleries = state.galleries,
                onVideoClick = onVideoClick,
                onToggleBookmark = viewModel::toggleBookmark,
                isAdsEnabled = isAdsEnabled,
                bannerAdUnitId = bannerAdUnitId,
                modifier = Modifier.padding(paddingValues),
            )
        }
    }
}

@Composable
private fun BookmarkContent(
    bookmarks: List<BookmarkedVideo>,
    galleries: List<Gallery>,
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
    onToggleBookmark: (galleryId: String, videoId: String) -> Unit,
    isAdsEnabled: Boolean = false,
    bannerAdUnitId: String? = null,
    modifier: Modifier = Modifier,
) {
    val items = remember(bookmarks, galleries) { resolveBookmarks(bookmarks, galleries) }

    when {
        bookmarks.isEmpty() -> EmptyState(
            message = stringResource(R.string.empty_bookmarks),
            modifier = modifier,
        )
        items.isEmpty() -> EmptyState(
            message = stringResource(R.string.bookmark_unavailable),
            modifier = modifier,
        )
        else -> LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("bookmark_list"),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            if (isAdsEnabled && !bannerAdUnitId.isNullOrBlank()) {
                item(key = "bookmark_banner") {
                    BannerAdView(
                        adUnitId = bannerAdUnitId,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            items(
                items = items,
                key = { item -> "${item.galleryId}/${item.video.id}" },
            ) { item ->
                VideoRow(
                    video = item.video,
                    onClick = {
                        val index = videoIndexInGallery(
                            galleries = galleries,
                            galleryId = item.galleryId,
                            videoId = item.video.id,
                        )
                        if (index >= 0) onVideoClick(item.galleryId, index)
                    },
                    supportingText = stringResource(
                        R.string.bookmark_gallery,
                        item.galleryTitle,
                        formatDuration(item.video.durationSeconds),
                    ),
                    isBookmarked = true,
                    onToggleBookmark = {
                        onToggleBookmark(item.galleryId, item.video.id)
                    },
                    testTag = "bookmark_video_${item.video.id}",
                )
            }
        }
    }
}
