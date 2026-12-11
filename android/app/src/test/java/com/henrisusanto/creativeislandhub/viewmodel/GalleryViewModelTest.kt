package com.henrisusanto.creativeislandhub.viewmodel

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.BookmarkStore
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideoStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun sampleGallery() = Gallery(
    id = "test-gallery",
    title = "Galeri Test",
    videos = listOf(
        Video(
            id = "dQw4w9WgXcQ",
            title = "Video Test",
            youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            durationSeconds = 90,
        ),
    ),
)

private class FakeContentRepository(
    var result: ContentResult,
) : ContentRepository {
    override suspend fun loadContent(): ContentResult = result
}

private class FakeWatchedVideoStore(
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

private class FakeBookmarkStore(
    initial: List<BookmarkedVideo> = emptyList(),
) : BookmarkStore {
    private val _bookmarks = MutableStateFlow(initial.sortedByDescending { it.addedAtMillis })
    override val bookmarks: StateFlow<List<BookmarkedVideo>> = _bookmarks.asStateFlow()

    var toggleCount = 0

    override fun isBookmarked(galleryId: String, videoId: String): Boolean =
        _bookmarks.value.any { it.galleryId == galleryId && it.videoId == videoId }

    override fun toggle(video: BookmarkedVideo) {
        toggleCount += 1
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

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `error is exposed and retry recovers`() = runTest(dispatcher) {
        val repository = FakeContentRepository(
            result = ContentResult.Failure(ContentError.Network(IOException("network down"))),
        )
        val viewModel = GalleryViewModel(repository)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is GalleryUiState.Error)

        repository.result = ContentResult.Success(
            GalleryResponse(galleries = listOf(sampleGallery())),
        )
        viewModel.load()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is GalleryUiState.Success)
        assertEquals(
            listOf("test-gallery"),
            (state as GalleryUiState.Success).galleries.map { it.id },
        )
    }

    @Test
    fun `empty catalog exposes empty state`() = runTest(dispatcher) {
        val repository = FakeContentRepository(
            result = ContentResult.Success(GalleryResponse(galleries = emptyList())),
        )
        val viewModel = GalleryViewModel(repository)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is GalleryUiState.Empty)
    }

    @Test
    fun `empty content error also exposes empty state`() = runTest(dispatcher) {
        val repository = FakeContentRepository(
            result = ContentResult.Failure(ContentError.Empty),
        )
        val viewModel = GalleryViewModel(repository)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is GalleryUiState.Empty)
    }

    @Test
    fun `stored last watched video is exposed`() = runTest(dispatcher) {
        val watched = WatchedVideo(galleryId = "gallery-one", videoId = "video-one")
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = FakeWatchedVideoStore(watched),
        )

        advanceUntilIdle()
        assertEquals(watched, viewModel.lastWatched.value)
    }

    @Test
    fun `record watched updates state and persists`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        viewModel.recordWatched(galleryId = "gallery-one", videoId = "video-one")

        val expected = WatchedVideo(galleryId = "gallery-one", videoId = "video-one")
        assertEquals(expected, viewModel.lastWatched.value)
        assertEquals(expected, store.stored)
    }

    @Test
    fun `resume position is kept per gallery`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        viewModel.recordWatched(galleryId = "gallery-a", videoId = "a3")
        viewModel.recordWatched(galleryId = "gallery-b", videoId = "b4")

        // The global value moved to B, but A keeps its own resume position.
        assertEquals(WatchedVideo("gallery-b", "b4"), viewModel.lastWatched.value)
        assertEquals(WatchedVideo("gallery-a", "a3"), viewModel.watchedByGallery.value["gallery-a"])
        assertEquals(WatchedVideo("gallery-b", "b4"), viewModel.watchedByGallery.value["gallery-b"])
        assertEquals("a3", store.readForGallery("gallery-a")?.videoId)
    }

    @Test
    fun `per gallery resume is restored from the store`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore(
            stored = WatchedVideo("gallery-b", "b4"),
            initialWatchedByGallery = mapOf(
                "gallery-a" to WatchedVideo("gallery-a", "a3"),
                "gallery-b" to WatchedVideo("gallery-b", "b4"),
            ),
        )
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        assertEquals("a3", viewModel.watchedByGallery.value["gallery-a"]?.videoId)
        assertEquals("b4", viewModel.watchedByGallery.value["gallery-b"]?.videoId)
    }

    @Test
    fun `markGalleryOpened reports first open only once and persists`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        assertTrue(viewModel.markGalleryOpened("test-gallery"))
        assertEquals(setOf("test-gallery"), viewModel.openedGalleryIds.value)
        assertEquals(setOf("test-gallery"), store.openedGalleryIds)

        assertEquals(false, viewModel.markGalleryOpened("test-gallery"))
        assertEquals(false, viewModel.markGalleryOpened(""))
    }

    @Test
    fun `opened galleries are restored from store`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore(
            stored = WatchedVideo(galleryId = "gallery-one", videoId = "video-one"),
            openedGalleryIds = setOf("gallery-two"),
        )
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        assertEquals(setOf("gallery-one", "gallery-two"), viewModel.openedGalleryIds.value)

        // Last-watched gallery counts as opened even without an explicit marker.
        assertEquals(false, viewModel.markGalleryOpened("gallery-one"))
    }

    @Test
    fun `record watched also marks its gallery as opened`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        viewModel.recordWatched(galleryId = "gallery-one", videoId = "video-one")

        assertEquals(setOf("gallery-one"), viewModel.openedGalleryIds.value)
        assertEquals(setOf("gallery-one"), store.openedGalleryIds)
    }

    @Test
    fun `record video completed exposes and persists it`() = runTest(dispatcher) {
        val store = FakeWatchedVideoStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = store,
        )

        viewModel.recordVideoCompleted(galleryId = "gallery-one", videoId = "video-one")

        val expected = CompletedVideo(galleryId = "gallery-one", videoId = "video-one")
        assertEquals(setOf(expected), viewModel.completedVideos.value)
        assertEquals(setOf(expected), store.completedVideos)
    }

    @Test
    fun `completed videos are restored from store`() = runTest(dispatcher) {
        val completed = CompletedVideo(galleryId = "gallery-one", videoId = "video-one")
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            watchedVideoStore = FakeWatchedVideoStore(completedVideos = setOf(completed)),
        )

        assertEquals(setOf(completed), viewModel.completedVideos.value)
    }

    @Test
    fun `toggle bookmark adds the video and reports it as bookmarked`() = runTest(dispatcher) {
        val store = FakeBookmarkStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            bookmarkStore = store,
            now = { 1000L },
        )

        viewModel.toggleBookmark(galleryId = "gallery-one", videoId = "video-one")

        val expected = BookmarkedVideo("gallery-one", "video-one", 1000L)
        assertEquals(listOf(expected), viewModel.bookmarks.value)
        assertEquals(listOf(expected), store.bookmarks.value)
        assertTrue(viewModel.isBookmarked("gallery-one", "video-one"))
    }

    @Test
    fun `toggling the same video removes the bookmark`() = runTest(dispatcher) {
        val store = FakeBookmarkStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            bookmarkStore = store,
        )

        viewModel.toggleBookmark("gallery-one", "video-one")
        viewModel.toggleBookmark("gallery-one", "video-one")

        assertTrue(viewModel.bookmarks.value.isEmpty())
        assertTrue(store.bookmarks.value.isEmpty())
        assertEquals(2, store.toggleCount)
    }

    @Test
    fun `bookmarks are newest saved first`() = runTest(dispatcher) {
        val store = FakeBookmarkStore()
        var clock = 1000L
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            bookmarkStore = store,
            now = { clock },
        )

        viewModel.toggleBookmark("gallery-one", "video-one")
        clock = 2000L
        viewModel.toggleBookmark("gallery-two", "video-two")

        assertEquals(
            listOf("video-two", "video-one"),
            viewModel.bookmarks.value.map { it.videoId },
        )
    }

    @Test
    fun `same video id in another gallery is a separate bookmark`() = runTest(dispatcher) {
        val store = FakeBookmarkStore()
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            bookmarkStore = store,
        )

        viewModel.toggleBookmark("gallery-one", "video-one")
        viewModel.toggleBookmark("gallery-two", "video-one")

        assertEquals(2, viewModel.bookmarks.value.size)
        assertTrue(viewModel.isBookmarked("gallery-one", "video-one"))
        assertTrue(viewModel.isBookmarked("gallery-two", "video-one"))
    }

    @Test
    fun `bookmarks are restored from the store and ignore blank ids`() = runTest(dispatcher) {
        val stored = BookmarkedVideo("gallery-one", "video-one", 500L)
        val store = FakeBookmarkStore(listOf(stored))
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                result = ContentResult.Success(GalleryResponse(galleries = listOf(sampleGallery()))),
            ),
            bookmarkStore = store,
        )

        assertEquals(listOf(stored), viewModel.bookmarks.value)

        viewModel.toggleBookmark("", "video-one")
        assertEquals(0, store.toggleCount)
        assertEquals(1, viewModel.bookmarks.value.size)
    }

    @Test
    fun `cached success exposes the offline flag`() = runTest(dispatcher) {
        val repository = FakeContentRepository(
            result = ContentResult.Success(
                content = GalleryResponse(galleries = listOf(sampleGallery())),
                isFromCache = true,
            ),
        )
        val viewModel = GalleryViewModel(repository)

        advanceUntilIdle()
        val state = viewModel.uiState.value as GalleryUiState.Success
        assertTrue(state.isFromCache)
    }
}