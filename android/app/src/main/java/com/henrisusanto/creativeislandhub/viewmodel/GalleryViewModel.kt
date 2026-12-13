package com.henrisusanto.creativeislandhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.BookmarkStore
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideoStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(
        val galleries: List<Gallery>,
        val isFromCache: Boolean = false,
    ) : GalleryUiState
    data object Empty : GalleryUiState
    data class Error(val error: ContentError) : GalleryUiState
}

class GalleryViewModel(
    private val repository: ContentRepository,
    private val watchedVideoStore: WatchedVideoStore? = null,
    private val bookmarkStore: BookmarkStore? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val _lastWatched = MutableStateFlow(watchedVideoStore?.read())
    val lastWatched: StateFlow<WatchedVideo?> = _lastWatched.asStateFlow()

    private val _watchedByGallery = MutableStateFlow(
        watchedVideoStore?.readAllByGallery().orEmpty(),
    )
    /** Resume position of each gallery, keyed by gallery id. */
    val watchedByGallery: StateFlow<Map<String, WatchedVideo>> =
        _watchedByGallery.asStateFlow()

    private val _openedGalleryIds = MutableStateFlow<Set<String>>(
        watchedVideoStore?.readOpenedGalleryIds().orEmpty(),
    )
    /** Galleries opened at least once; a gallery absent here is opened for the first time. */
    val openedGalleryIds: StateFlow<Set<String>> = _openedGalleryIds.asStateFlow()

    private val _completedVideos = MutableStateFlow<Set<CompletedVideo>>(
        watchedVideoStore?.readCompletedVideos().orEmpty(),
    )
    /** Videos finished watching; the home screen deprioritizes galleries that are all finished. */
    val completedVideos: StateFlow<Set<CompletedVideo>> = _completedVideos.asStateFlow()

    private val _emptyBookmarks = MutableStateFlow<List<BookmarkedVideo>>(emptyList())

    /** Favorite videos, newest saved first. Shared with every screen. */
    val bookmarks: StateFlow<List<BookmarkedVideo>> =
        bookmarkStore?.bookmarks ?: _emptyBookmarks.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    /** Records the video that just started playing so the home screen can prioritize it. */
    fun recordWatched(galleryId: String, videoId: String) {
        if (galleryId.isBlank() || videoId.isBlank()) return
        val watched = WatchedVideo(galleryId = galleryId, videoId = videoId)
        watchedVideoStore?.write(watched)
        _lastWatched.value = watched
        _watchedByGallery.value = _watchedByGallery.value + (galleryId to watched)
        markGalleryOpened(galleryId)
    }

    /** Records that [videoId] of [galleryId] was played to the end. */
    fun recordVideoCompleted(galleryId: String, videoId: String) {
        val completed = CompletedVideo(galleryId = galleryId, videoId = videoId)
        if (completed in _completedVideos.value) return
        watchedVideoStore?.markVideoCompleted(completed)
        _completedVideos.value = _completedVideos.value + completed
    }

    /** Adds the video to Favorit when it is not saved yet, removes it otherwise. */
    fun toggleBookmark(galleryId: String, videoId: String) {
        if (galleryId.isBlank() || videoId.isBlank()) return
        val wasBookmarked = isBookmarked(galleryId, videoId)
        AnalyticsLogger.logBookmark(
            action = if (wasBookmarked) "bookmark_remove" else "bookmark_add",
            galleryId = galleryId,
            videoId = videoId,
        )
        bookmarkStore?.toggle(
            BookmarkedVideo(
                galleryId = galleryId,
                videoId = videoId,
                addedAtMillis = now(),
            ),
        )
    }

    fun isBookmarked(galleryId: String, videoId: String): Boolean =
        bookmarks.value.any { it.galleryId == galleryId && it.videoId == videoId }

    /** Video id of [videoIndex] in [galleryId], for analytics and navigation. */
    fun videoIdAt(galleryId: String, videoIndex: Int): String? {
        val state = _uiState.value as? GalleryUiState.Success ?: return null
        return state.galleries
            .firstOrNull { gallery -> gallery.id == galleryId }
            ?.videos
            ?.getOrNull(videoIndex)
            ?.id
    }

    /**
     * Marks [galleryId] as opened.
     *
     * @return `true` when this is the first time the gallery is opened.
     */
    fun markGalleryOpened(galleryId: String): Boolean {
        if (galleryId.isBlank() || galleryId in _openedGalleryIds.value) return false
        watchedVideoStore?.markGalleryOpened(galleryId)
        _openedGalleryIds.value = _openedGalleryIds.value + galleryId
        return true
    }

    fun load() {
        // Ignore rapid retries: only the newest request may publish state.
        loadJob?.cancel()
        _uiState.value = GalleryUiState.Loading
        loadJob = viewModelScope.launch {
            when (val result = repository.loadContent()) {
                is ContentResult.Success -> _uiState.value =
                    if (result.content.galleries.isEmpty()) {
                        GalleryUiState.Empty
                    } else {
                        GalleryUiState.Success(
                            galleries = result.content.galleries,
                            isFromCache = result.isFromCache,
                        )
                    }

                is ContentResult.Failure -> _uiState.value =
                    if (result.error == ContentError.Empty) {
                        GalleryUiState.Empty
                    } else {
                        GalleryUiState.Error(result.error)
                    }
            }
        }
    }

    companion object {
        fun factory(
            repository: ContentRepository,
            watchedVideoStore: WatchedVideoStore? = null,
            bookmarkStore: BookmarkStore? = null,
        ) = viewModelFactory {
            initializer { GalleryViewModel(repository, watchedVideoStore, bookmarkStore) }
        }
    }
}
