package com.henrisusanto.creativeislandhub.ui.player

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
import com.henrisusanto.creativeislandhub.viewmodel.PlayerViewModel
import java.io.IOException
import org.junit.Rule
import org.junit.Test

class PlayerScreenStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setPlayer(galleryId: String, galleryViewModel: GalleryViewModel) {
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreen(
                    galleryId = galleryId,
                    videoIndex = 0,
                    onBack = {},
                    galleryViewModel = galleryViewModel,
                    playerViewModel = PlayerViewModel(),
                )
            }
        }
    }

    @Test
    fun loadingShowsSpinner() {
        setPlayer("gallery-one", GalleryViewModel(DeferredContentRepository()))

        composeRule.onNodeWithTag("loading_state").assertIsDisplayed()
    }

    @Test
    fun networkErrorShowsNetworkMessage() {
        setPlayer(
            "gallery-one",
            GalleryViewModel(
                FakeContentRepository(
                    ContentResult.Failure(ContentError.Network(IOException("offline"))),
                ),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(
                "Koneksi gagal. Periksa jaringan internet dan coba lagi.",
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(
            "Koneksi gagal. Periksa jaringan internet dan coba lagi.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Coba Lagi").assertIsDisplayed()
    }

    @Test
    fun missingVideoShowsNotFound() {
        setPlayer(
            "gallery-one",
            GalleryViewModel(
                FakeContentRepository(
                    ContentResult.Success(
                        GalleryResponse(galleries = listOf(stateTestGallery(id = "other-gallery"))),
                    ),
                ),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video tidak ditemukan.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Video tidak ditemukan.").assertIsDisplayed()
    }

    @Test
    fun galleryWithoutVideosShowsEmptyMessage() {
        setPlayer(
            "gallery-one",
            GalleryViewModel(
                FakeContentRepository(
                    ContentResult.Success(
                        GalleryResponse(
                            galleries = listOf(stateTestGallery(id = "gallery-one", videoCount = 0)),
                        ),
                    ),
                ),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Belum ada video di galeri ini.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Belum ada video di galeri ini.").assertIsDisplayed()
    }
}
