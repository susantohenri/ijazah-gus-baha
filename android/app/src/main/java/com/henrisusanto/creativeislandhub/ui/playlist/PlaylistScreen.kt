package com.henrisusanto.creativeislandhub.ui.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.LoadingState
import com.henrisusanto.creativeislandhub.ui.common.Thumbnail
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    galleryId: String,
    onBack: () -> Unit,
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
    viewModel: GalleryViewModel = rememberGalleryViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
                        onVideoClick = onVideoClick,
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
    onVideoClick: (galleryId: String, videoIndex: Int) -> Unit,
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
            )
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

@Composable
private fun VideoRow(
    video: Video,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("playlist_video_${video.id}"),
        headlineContent = {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = formatDuration(video.durationSeconds),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        leadingContent = {
            Thumbnail(
                model = video.thumbnailUrl,
                contentDescription = stringResource(
                    R.string.video_thumbnail_description,
                    video.title,
                ),
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        },
    )
}

private fun formatDuration(seconds: Int?): String {
    if (seconds == null) return "--:--"
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainingSeconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, remainingSeconds)
    }
}