package com.henrisusanto.creativeislandhub.viewmodel

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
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