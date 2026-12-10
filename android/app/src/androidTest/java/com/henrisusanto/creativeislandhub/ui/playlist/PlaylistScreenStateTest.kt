package com.henrisusanto.creativeislandhub.ui.playlist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.henrisusanto.creativeislandhub.DeferredContentRepository
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.stateTestGallery
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import java.io.IOException
import org.junit.Rule
import org.junit.Test

class PlaylistScreenStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setPlaylist(viewModel: GalleryViewModel) {
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlaylistScreen(
                    galleryId = "gallery-one",
                    onBack = {},
                    onVideoClick = { _, _ -> },
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun loadingShowsSpinner() {
        setPlaylist(GalleryViewModel(DeferredContentRepository()))

        composeRule.onNodeWithTag("loading_state").assertIsDisplayed()
    }

    @Test
    fun networkErrorShowsMessageAndRetry() {
        setPlaylist(
            GalleryViewModel(
                FakeContentRepository(
                    ContentResult.Failure(ContentError.Network(IOException("offline"))),
                ),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Koneksi gagal. Periksa jaringan internet dan coba lagi.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Koneksi gagal. Periksa jaringan internet dan coba lagi.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Coba Lagi").assertIsDisplayed()
    }

    @Test
    fun missingGalleryShowsNotFound() {
        setPlaylist(
            GalleryViewModel(
                FakeContentRepository(
                    ContentResult.Success(
                        GalleryResponse(galleries = listOf(stateTestGallery(id = "other-gallery"))),
                    ),
                ),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Galeri tidak ditemukan.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Galeri tidak ditemukan.").assertIsDisplayed()
    }
}
