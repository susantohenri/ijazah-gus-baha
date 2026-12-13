package com.henrisusanto.creativeislandhub.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.ads.AdManager
import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.ui.common.EmptyState
import com.henrisusanto.creativeislandhub.ui.common.ErrorState
import com.henrisusanto.creativeislandhub.ui.common.Thumbnail
import com.henrisusanto.creativeislandhub.ui.common.message
import com.henrisusanto.creativeislandhub.ui.components.NativeAdCard
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.viewmodel.GalleryUiState
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    onGalleryClick: (String) -> Unit,
    onPlayVideo: (galleryId: String, videoIndex: Int) -> Unit = { galleryId, _ ->
        onGalleryClick(galleryId)
    },
    viewModel: GalleryViewModel = rememberGalleryViewModel(),
    onOpenSettings: () -> Unit = {},
    isAdsEnabled: Boolean = false,
    nativeAdUnitId: String? = null,
    adManager: AdManager? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lastWatched by viewModel.lastWatched.collectAsStateWithLifecycle()
    val watchedByGallery by viewModel.watchedByGallery.collectAsStateWithLifecycle()
    val completedVideos by viewModel.completedVideos.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    GallerySearchField(
                        query = query,
                        onQueryChange = { newQuery -> query = newQuery },
                        onSearch = { submitted ->
                            // Only the length is sent, never the text (TD-10).
                            if (submitted.isNotBlank()) {
                                AnalyticsLogger.logSearch(submitted.trim().length)
                            }
                        },
                    )
                },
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
            GalleryUiState.Loading -> LoadingGalleries(Modifier.padding(paddingValues))
            is GalleryUiState.Success -> Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize(),
            ) {
                if (state.isFromCache) {
                    OfflineBanner()
                }
                val filteredGalleries = remember(
                    state.galleries,
                    query,
                    lastWatched,
                    completedVideos,
                ) {
                    val matching = if (query.isBlank()) {
                        state.galleries
                    } else {
                        val normalizedQuery = query.trim()
                        state.galleries.filter { gallery ->
                            gallery.title.contains(normalizedQuery, ignoreCase = true) ||
                                gallery.videos.any { video ->
                                    video.title.contains(normalizedQuery, ignoreCase = true)
                                }
                        }
                    }
                    prioritizeLastWatched(matching, lastWatched, completedVideos)
                }
                if (filteredGalleries.isEmpty()) {
                    EmptyState(
                        message = stringResource(R.string.gallery_not_found),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    GalleryGrid(
                        galleries = filteredGalleries,
                        // A card always plays the video this gallery stopped at,
                        // or its first video when nothing was watched yet.
                        onGalleryClick = { gallery ->
                            if (gallery.videos.isEmpty()) {
                                onGalleryClick(gallery.id)
                            } else {
                                val resume = watchedByGallery[gallery.id]
                                val resumeIndex = resume?.let { watched ->
                                    gallery.videos.indexOfFirst { it.id == watched.videoId }
                                } ?: -1
                                onPlayVideo(
                                    gallery.id,
                                    if (resumeIndex >= 0) resumeIndex else 0,
                                )
                            }
                        },
                        onGalleryListClick = { gallery -> onGalleryClick(gallery.id) },
                        isAdsEnabled = isAdsEnabled &&
                            adManager != null &&
                            !nativeAdUnitId.isNullOrBlank(),
                        adManager = adManager,
                        nativeAdUnitId = nativeAdUnitId,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            GalleryUiState.Empty -> EmptyState(
                message = stringResource(R.string.empty_galleries),
                modifier = Modifier.padding(paddingValues),
            )
            is GalleryUiState.Error -> ErrorState(
                message = state.error.message(),
                onRetry = viewModel::load,
                modifier = Modifier.padding(paddingValues),
            )
        }
    }
}

@Composable
private fun GallerySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("gallery_search"),
        placeholder = { Text(text = stringResource(R.string.search_galleries)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
    )
}

/**
 * Sorts galleries for the home screen:
 * - galleries whose videos are all finished go last (lowest priority),
 * - the gallery holding the last watched video goes first among the others,
 * - the remaining galleries keep their original order.
 */
private fun prioritizeLastWatched(
    galleries: List<Gallery>,
    lastWatched: WatchedVideo?,
    completedVideos: Set<CompletedVideo>,
): List<Gallery> {
    val (unfinished, finished) = galleries.partition { gallery ->
        !isGalleryFinished(gallery, completedVideos)
    }
    return moveLastWatchedFirst(unfinished, lastWatched) + finished
}

/** A gallery is finished when it has videos and all of them were watched to the end. */
private fun isGalleryFinished(
    gallery: Gallery,
    completedVideos: Set<CompletedVideo>,
): Boolean = gallery.videos.isNotEmpty() && gallery.videos.all { video ->
    CompletedVideo(galleryId = gallery.id, videoId = video.id) in completedVideos
}

private fun moveLastWatchedFirst(
    galleries: List<Gallery>,
    lastWatched: WatchedVideo?,
): List<Gallery> {
    if (lastWatched == null) return galleries
    val prioritizedIndex = galleries.indexOfFirst { it.id == lastWatched.galleryId }
    if (prioritizedIndex <= 0) return galleries
    return buildList(galleries.size) {
        add(galleries[prioritizedIndex])
        galleries.forEachIndexed { index, gallery ->
            if (index != prioritizedIndex) add(gallery)
        }
    }
}

/**
 * Ad density rule (TD-24): ads only with 6 or more galleries, after the second
 * gallery and then every 6 galleries, and never after the last one.
 */
internal fun nativeAdSlotIndexes(itemCount: Int): Set<Int> {
    if (itemCount < MIN_GALLERIES_FOR_ADS) return emptySet()
    val slots = mutableSetOf<Int>()
    var index = 2
    while (index < itemCount - 1) {
        slots += index
        index += AD_INTERVAL
    }
    return slots
}

private const val MIN_GALLERIES_FOR_ADS = 6
private const val AD_INTERVAL = 6

private sealed interface GalleryGridEntry {
    data class Card(val gallery: Gallery) : GalleryGridEntry
    data class Ad(val slot: Int) : GalleryGridEntry
}

@Composable
private fun GalleryGrid(
    galleries: List<Gallery>,
    onGalleryClick: (Gallery) -> Unit,
    onGalleryListClick: (Gallery) -> Unit,
    isAdsEnabled: Boolean,
    adManager: AdManager?,
    nativeAdUnitId: String?,
    modifier: Modifier = Modifier,
) {
    val entries = remember(galleries, isAdsEnabled, nativeAdUnitId) {
        val slots = if (isAdsEnabled) nativeAdSlotIndexes(galleries.size) else emptySet()
        buildList {
            galleries.forEachIndexed { index, gallery ->
                add(GalleryGridEntry.Card(gallery))
                if (index in slots) add(GalleryGridEntry.Ad(index))
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        entries.forEach { entry ->
            when (entry) {
                is GalleryGridEntry.Card -> item(key = "gallery_${entry.gallery.id}") {
                    GalleryCard(
                        gallery = entry.gallery,
                        onClick = { onGalleryClick(entry.gallery) },
                        onListClick = { onGalleryListClick(entry.gallery) },
                    )
                }

                is GalleryGridEntry.Ad -> item(
                    key = "native_ad_${entry.slot}",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    if (adManager != null && nativeAdUnitId != null) {
                        NativeAdCard(
                            adUnitId = nativeAdUnitId,
                            adManager = adManager,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryCard(
    gallery: Gallery,
    onClick: () -> Unit,
    onListClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_card_${gallery.id}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Thumbnail(
                model = gallery.effectiveThumbnail,
                contentDescription = stringResource(
                    R.string.gallery_thumbnail_description,
                    gallery.title,
                ),
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = gallery.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.video_count,
                        gallery.videoCount,
                        gallery.videoCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onListClick,
                modifier = Modifier.testTag("gallery_list_${gallery.id}"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = stringResource(R.string.open_video_list),
                )
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_banner"),
    ) {
        Text(
            text = stringResource(R.string.offline_banner),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun LoadingGalleries(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(6) {
            GalleryCardSkeleton()
        }
    }
}

@Composable
private fun GalleryCardSkeleton(modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(12.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }
    }
}