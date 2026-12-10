package com.henrisusanto.creativeislandhub

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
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
