package com.henrisusanto.creativeislandhub

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.BookmarkStore
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideoStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun stateTestGallery(
    id: String = "gallery-one",
    title: String = "Galeri Satu",
    videoCount: Int = 2,
): Gallery = Gallery(
    id = id,
    title = title,
    videos = List(videoCount) { index ->
        Video(
            id = "video$index",
            title = "Video ${index + 1}",
            youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            durationSeconds = 60,
        )
    },
)

internal class FakeContentRepository(
    private val result: ContentResult,
) : ContentRepository {
    override suspend fun loadContent(): ContentResult = result
}

/** A repository whose request never completes, so the ViewModel stays in Loading. */
internal class DeferredContentRepository : ContentRepository {
    val result = CompletableDeferred<ContentResult>()

    override suspend fun loadContent(): ContentResult = result.await()
}

/** In-memory bookmark store that keeps the newest saved video first. */
internal class FakeBookmarkStore(
    initial: List<BookmarkedVideo> = emptyList(),
) : BookmarkStore {
    private val _bookmarks = MutableStateFlow(initial.sortedByDescending { it.addedAtMillis })
    override val bookmarks: StateFlow<List<BookmarkedVideo>> = _bookmarks.asStateFlow()

    override fun isBookmarked(galleryId: String, videoId: String): Boolean =
        _bookmarks.value.any { it.galleryId == galleryId && it.videoId == videoId }

    override fun toggle(video: BookmarkedVideo) {
        val current = _bookmarks.value
        val existing = current.firstOrNull {
            it.galleryId == video.galleryId && it.videoId == video.videoId
        }
        _bookmarks.value = if (existing != null) {
            current - existing
        } else {
            (listOf(video) + current).sortedByDescending { it.addedAtMillis }
        }
    }
}

internal class FakeWatchedVideoStore(
    var stored: WatchedVideo? = null,
    openedGalleryIds: Set<String> = emptySet(),
    completedVideos: Set<CompletedVideo> = emptySet(),
    initialWatchedByGallery: Map<String, WatchedVideo> = emptyMap(),
) : WatchedVideoStore {
    var openedGalleryIds: MutableSet<String> = openedGalleryIds.toMutableSet()
    var completedVideos: MutableSet<CompletedVideo> = completedVideos.toMutableSet()
    var watchedByGallery: MutableMap<String, WatchedVideo> =
        initialWatchedByGallery.toMutableMap()

    override fun read(): WatchedVideo? = stored

    override fun readForGallery(galleryId: String): WatchedVideo? =
        readAllByGallery()[galleryId]

    override fun readAllByGallery(): Map<String, WatchedVideo> =
        watchedByGallery + listOfNotNull(stored).associateBy { it.galleryId }

    override fun write(video: WatchedVideo) {
        stored = video
        watchedByGallery[video.galleryId] = video
    }

    override fun readOpenedGalleryIds(): Set<String> =
        openedGalleryIds + listOfNotNull(stored?.galleryId)

    override fun markGalleryOpened(galleryId: String) {
        openedGalleryIds.add(galleryId)
    }

    override fun readCompletedVideos(): Set<CompletedVideo> = completedVideos

    override fun markVideoCompleted(video: CompletedVideo) {
        completedVideos.add(video)
    }
}
