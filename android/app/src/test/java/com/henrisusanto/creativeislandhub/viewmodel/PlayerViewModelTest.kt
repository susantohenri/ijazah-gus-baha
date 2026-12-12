package com.henrisusanto.creativeislandhub.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerViewModelTest {

    private fun sampleGallery() = Gallery(
        id = "rezeki-kerja-kehidupan",
        title = "Rezeki, Kerja & Kehidupan",
        videos = listOf(
            Video(
                id = "25O9SeZcbJg",
                title = "Video 1",
                youtubeUrl = "https://www.youtube.com/watch?v=25O9SeZcbJg",
                durationSeconds = 54,
            ),
            Video(
                id = "y1qqtzV8oVk",
                title = "Video 2",
                youtubeUrl = "https://www.youtube.com/watch?v=y1qqtzV8oVk",
                durationSeconds = 62,
            ),
            Video(
                id = "1K7ZOp0IMZ4",
                title = "Video 3",
                youtubeUrl = "https://www.youtube.com/watch?v=1K7ZOp0IMZ4",
                durationSeconds = 137,
            ),
        ),
    )

    @Test
    fun `binds playlist and enforces prev and next boundaries without wrap-around`() {
        val viewModel = PlayerViewModel()
        val gallery = sampleGallery()

        viewModel.bindPlaylist(gallery, initialIndex = 0)

        var state = viewModel.uiState.value
        assertEquals(0, state.currentIndex)
        assertEquals("Video 1", state.currentVideo?.title)
        assertFalse(state.hasPrevious)
        assertTrue(state.hasNext)

        viewModel.previous()
        assertEquals(0, viewModel.uiState.value.currentIndex)

        viewModel.next()
        state = viewModel.uiState.value
        assertEquals(1, state.currentIndex)
        assertEquals("Video 2", state.currentVideo?.title)
        assertTrue(state.hasPrevious)
        assertTrue(state.hasNext)

        viewModel.next()
        state = viewModel.uiState.value
        assertEquals(2, state.currentIndex)
        assertEquals("Video 3", state.currentVideo?.title)
        assertTrue(state.hasPrevious)
        assertFalse(state.hasNext)

        viewModel.next()
        assertEquals(2, viewModel.uiState.value.currentIndex)

        viewModel.previous()
        assertEquals(1, viewModel.uiState.value.currentIndex)
    }

    @Test
    fun `preserves current index across rebind and restores from savedStateHandle`() {
        val savedState = SavedStateHandle()
        val viewModel = PlayerViewModel(savedState)
        val gallery = sampleGallery()

        viewModel.bindPlaylist(gallery, initialIndex = 0)
        viewModel.next()
        assertEquals(1, viewModel.uiState.value.currentIndex)

        // Same ViewModel rebind after configuration change keeps current index.
        viewModel.bindPlaylist(gallery, initialIndex = 0)
        assertEquals(1, viewModel.uiState.value.currentIndex)

        // Recreated ViewModel with same SavedStateHandle restores index 1.
        val recreated = PlayerViewModel(savedState)
        recreated.bindPlaylist(gallery, initialIndex = 0)
        assertEquals(1, recreated.uiState.value.currentIndex)
    }

    @Test
    fun `backgrounding pauses playback and prevents forced autoplay on resume`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()
        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING)

        assertTrue(viewModel.uiState.value.isPlaying)
        assertFalse(viewModel.uiState.value.showPlayOverlay)

        viewModel.onAppBackgrounded()
        val state = viewModel.uiState.value
        assertFalse(state.isPlaying)
        assertTrue(state.pausedByLifecycle)
        assertFalse(state.autoplayRequested)
        assertFalse(state.autoplayOnLoad)
        assertTrue(state.showPlayOverlay)
        assertEquals(PlayerPlaybackState.PAUSED, state.playbackState)
    }

    @Test
    fun `autoplay blocked shows play overlay until user starts playback`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()

        viewModel.onAutoplayBlocked()
        assertTrue(viewModel.uiState.value.autoplayBlocked)
        assertTrue(viewModel.uiState.value.showPlayOverlay)

        viewModel.play()
        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING)
        assertFalse(viewModel.uiState.value.autoplayBlocked)
        assertFalse(viewModel.uiState.value.showPlayOverlay)
        assertTrue(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun `embed restricted errors 101 and 150 emit snackbar effect and clear on next`() = runBlocking {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)

        viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)

        val state = viewModel.uiState.value
        assertTrue(state.error is PlayerError.EmbedNotAllowed)
        assertEquals(PlayerPlaybackState.ERROR, state.playbackState)

        val effect = viewModel.effects.first() as PlayerEffect.ShowErrorSnackbar
        assertTrue(effect.error is PlayerError.EmbedNotAllowed)
        assertTrue(viewModel.uiState.value.hasNext)

        viewModel.next()
        assertNull(viewModel.uiState.value.error)
        assertEquals(1, viewModel.uiState.value.currentIndex)
        assertEquals(PlayerPlaybackState.LOADING, viewModel.uiState.value.playbackState)
    }

    @Test
    fun `error 100 maps to VideoUnavailable and blocks retry`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 2)
        val initialToken = viewModel.uiState.value.loadToken

        viewModel.onPlayerError(PlayerViewModel.ERROR_NOT_FOUND)
        assertTrue(viewModel.uiState.value.error is PlayerError.VideoUnavailable)

        viewModel.retry()
        val retried = viewModel.uiState.value
        assertNotNull(retried.error)
        assertEquals(2, retried.currentIndex)
        assertEquals(initialToken, retried.loadToken)
        assertFalse(retried.autoplayRequested)
    }

    @Test
    fun `retry on API load failure reloads page and clears error`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()
        val pageToken = viewModel.uiState.value.pageReloadToken
        val loadToken = viewModel.uiState.value.loadToken

        viewModel.onPlayerError(PlayerViewModel.ERROR_API_LOAD_FAILED)
        assertTrue(viewModel.uiState.value.error is PlayerError.ApiLoadFailed)
        assertTrue(viewModel.uiState.value.error?.canRetry == true)

        viewModel.retry()
        val retried = viewModel.uiState.value
        assertNull(retried.error)
        assertEquals(pageToken + 1L, retried.pageReloadToken)
        assertEquals(loadToken + 1L, retried.loadToken)
        assertTrue(retried.autoplayRequested)
    }

    @Test
    fun `cued state with pending autoplay is reported as blocked`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_CUED)

        val state = viewModel.uiState.value
        assertTrue(state.autoplayBlocked)
        assertTrue(state.showPlayOverlay)
        assertFalse(state.autoplayRequested)
        assertEquals(PlayerPlaybackState.CUED, state.playbackState)
    }

    @Test
    fun `youtube pause disables autoplay for later recreation`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()
        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING)

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PAUSED)

        val state = viewModel.uiState.value
        assertEquals(PlayerPlaybackState.PAUSED, state.playbackState)
        assertFalse(state.autoplayRequested)
        assertFalse(state.autoplayOnLoad)
    }

    @Test
    fun `retry on embed error 150 is blocked`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        val initialToken = viewModel.uiState.value.loadToken

        viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)
        assertTrue(viewModel.uiState.value.error?.canRetry == false)

        viewModel.retry()
        val retried = viewModel.uiState.value
        assertNotNull(retried.error)
        assertEquals(initialToken, retried.loadToken)
    }

    @Test
    fun `first video of a gallery autoplays on bind`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)

        val state = viewModel.uiState.value
        assertEquals(0, state.currentIndex)
        assertTrue(state.autoplayRequested)
        assertTrue(state.autoplayOnLoad)
        assertEquals(PlayerPlaybackState.LOADING, state.playbackState)
    }

    @Test
    fun `video ending automatically advances to the next video`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)

        val state = viewModel.uiState.value
        assertEquals(1, state.currentIndex)
        assertEquals("Video 2", state.currentVideo?.title)
        assertEquals(PlayerPlaybackState.LOADING, state.playbackState)
        assertTrue(state.autoplayRequested)
    }

    @Test
    fun `video ending emits a completion effect`() = runBlocking {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 0)
        viewModel.onPlayerReady()

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)

        val effect = viewModel.effects.first() as PlayerEffect.VideoCompleted
        assertEquals("rezeki-kerja-kehidupan", effect.galleryId)
        assertEquals("25O9SeZcbJg", effect.videoId)
    }

    private fun queueItem(galleryId: String, galleryTitle: String, videoId: String) =
        PlayerQueueItem(
            galleryId = galleryId,
            galleryTitle = galleryTitle,
            video = Video(
                id = videoId,
                title = "Judul $videoId",
                youtubeUrl = "https://www.youtube.com/watch?v=$videoId",
                durationSeconds = 60,
            ),
        )

    @Test
    fun `bookmarks queue auto-next loops back to the first video after the last`() {
        val viewModel = PlayerViewModel()
        val queue = listOf(
            queueItem("gallery-a", "Galeri A", "aaa111bbb22"),
            queueItem("gallery-b", "Galeri B", "bbb111ccc33"),
        )

        viewModel.bindQueue(queue, initialIndex = 0, queueKey = PlayerViewModel.BOOKMARKS_QUEUE_KEY)

        var state = viewModel.uiState.value
        assertEquals("gallery-a", state.galleryId)
        assertEquals("Galeri A", state.galleryTitle)
        assertEquals("Judul aaa111bbb22", state.currentVideo?.title)

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)

        state = viewModel.uiState.value
        assertEquals(1, state.currentIndex)
        assertEquals("gallery-b", state.galleryId)
        assertEquals("Galeri B", state.galleryTitle)
        assertEquals("Judul bbb111ccc33", state.currentVideo?.title)

        // At the end of the Favorit queue playback wraps to the first item.
        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)

        state = viewModel.uiState.value
        assertEquals(0, state.currentIndex)
        assertEquals("gallery-a", state.galleryId)
        assertEquals("Galeri A", state.galleryTitle)
        assertEquals("Judul aaa111bbb22", state.currentVideo?.title)
        assertEquals(PlayerPlaybackState.LOADING, state.playbackState)
        assertTrue(state.autoplayRequested)
    }

    @Test
    fun `bookmarks queue starts at the chosen item and keeps gallery metadata`() {
        val viewModel = PlayerViewModel()
        val queue = listOf(
            queueItem("gallery-a", "Galeri A", "aaa111bbb22"),
            queueItem("gallery-b", "Galeri B", "bbb111ccc33"),
            queueItem("gallery-a", "Galeri A", "aaa222bbb44"),
        )

        viewModel.bindQueue(queue, initialIndex = 1, queueKey = PlayerViewModel.BOOKMARKS_QUEUE_KEY)

        var state = viewModel.uiState.value
        assertEquals("gallery-b", state.galleryId)
        assertEquals("Galeri B", state.galleryTitle)

        viewModel.next()
        state = viewModel.uiState.value
        assertEquals("gallery-a", state.galleryId)
        assertEquals("Galeri A", state.galleryTitle)

        viewModel.previous()
        assertEquals("gallery-b", viewModel.uiState.value.galleryId)
    }

    @Test
    fun `rebinding the same gallery queue keeps the current video`() {
        val viewModel = PlayerViewModel()
        val gallery = sampleGallery()

        viewModel.bindPlaylist(gallery, initialIndex = 0)
        viewModel.next()

        viewModel.bindPlaylist(gallery, initialIndex = 0)

        assertEquals(1, viewModel.uiState.value.currentIndex)
        assertEquals("rezeki-kerja-kehidupan", viewModel.uiState.value.galleryId)
    }

    @Test
    fun `last video ending loops back to the first video`() {
        val viewModel = PlayerViewModel()
        viewModel.bindPlaylist(sampleGallery(), initialIndex = 2)
        viewModel.onPlayerReady()

        viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)

        val state = viewModel.uiState.value
        assertEquals(0, state.currentIndex)
        assertEquals("Video 1", state.currentVideo?.title)
        assertEquals(PlayerPlaybackState.LOADING, state.playbackState)
        assertTrue(state.autoplayRequested)
    }
}
