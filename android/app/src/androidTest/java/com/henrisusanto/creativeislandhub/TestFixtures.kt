package com.henrisusanto.creativeislandhub

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideoStore
import kotlinx.coroutines.CompletableDeferred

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

internal class FakeWatchedVideoStore(
    var stored: WatchedVideo? = null,
    openedGalleryIds: Set<String> = emptySet(),
    completedVideos: Set<CompletedVideo> = emptySet(),
) : WatchedVideoStore {
    var openedGalleryIds: MutableSet<String> = openedGalleryIds.toMutableSet()
    var completedVideos: MutableSet<CompletedVideo> = completedVideos.toMutableSet()

    override fun read(): WatchedVideo? = stored

    override fun write(video: WatchedVideo) {
        stored = video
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
