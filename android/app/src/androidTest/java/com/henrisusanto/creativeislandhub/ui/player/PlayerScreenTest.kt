package com.henrisusanto.creativeislandhub.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.PlayerViewModel
import org.junit.Rule
import org.junit.Test

class PlayerScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testGallery() = Gallery(
        id = "rezeki-kerja-kehidupan",
        title = "Rezeki, Kerja & Kehidupan",
        videos = listOf(
            Video(
                id = "25O9SeZcbJg",
                title = "Gus Baha Video Satu",
                youtubeUrl = "https://www.youtube.com/watch?v=25O9SeZcbJg",
                durationSeconds = 54,
            ),
            Video(
                id = "y1qqtzV8oVk",
                title = "Gus Baha Video Dua",
                youtubeUrl = "https://www.youtube.com/watch?v=y1qqtzV8oVk",
                durationSeconds = 62,
            ),
            Video(
                id = "1K7ZOp0IMZ4",
                title = "Gus Baha Video Tiga",
                youtubeUrl = "https://www.youtube.com/watch?v=1K7ZOp0IMZ4",
                durationSeconds = 137,
            ),
        ),
    )

    @Test
    fun nextAndPreviousUpdateTitleAndRespectBoundaries() {
        val viewModel = PlayerViewModel()
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreenContent(
                    gallery = testGallery(),
                    initialIndex = 0,
                    onBack = {},
                    playerViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }

        composeRule.onNodeWithText("Gus Baha Video Satu").assertIsDisplayed()
        composeRule.onNodeWithText("Video 1 dari 3").assertIsDisplayed()
        composeRule.onNodeWithText("Sebelumnya").assertIsNotEnabled()
        composeRule.onNodeWithText("Berikutnya").assertIsEnabled()

        composeRule.onNodeWithTag("player_control_next").performClick()
        composeRule.onNodeWithText("Gus Baha Video Dua").assertIsDisplayed()
        composeRule.onNodeWithText("Video 2 dari 3").assertIsDisplayed()
        composeRule.onNodeWithText("Sebelumnya").assertIsEnabled()
        composeRule.onNodeWithText("Berikutnya").assertIsEnabled()

        composeRule.onNodeWithTag("player_control_next").performClick()
        composeRule.onNodeWithText("Gus Baha Video Tiga").assertIsDisplayed()
        composeRule.onNodeWithText("Video 3 dari 3").assertIsDisplayed()
        composeRule.onNodeWithText("Berikutnya").assertIsNotEnabled()

        composeRule.onNodeWithTag("player_control_previous").performClick()
        composeRule.onNodeWithText("Gus Baha Video Dua").assertIsDisplayed()
        composeRule.onNodeWithText("Video 2 dari 3").assertIsDisplayed()
    }

    @Test
    fun embedError150ShowsMessageAndAllowsSkippingToNext() {
        val viewModel = PlayerViewModel()
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreenContent(
                    gallery = testGallery(),
                    initialIndex = 0,
                    onBack = {},
                    playerViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }

        composeRule.runOnUiThread {
            viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video tidak dapat diputar di aplikasi")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("player_error_next").performClick()
        composeRule.onNodeWithText("Gus Baha Video Dua").assertIsDisplayed()
    }

    @Test
    fun autoplayBlockedAndLifecyclePauseShowPlayOverlay() {
        val viewModel = PlayerViewModel()
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreenContent(
                    gallery = testGallery(),
                    initialIndex = 0,
                    onBack = {},
                    playerViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }

        composeRule.runOnUiThread {
            viewModel.onAutoplayBlocked()
        }
        composeRule.onNodeWithTag("player_play_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Ketuk Putar untuk memulai video").assertIsDisplayed()

        composeRule.runOnUiThread {
            viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING)
        }
        composeRule.onNodeWithTag("player_control_play_pause").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Jeda video").assertIsDisplayed()

        composeRule.runOnUiThread {
            viewModel.onAppBackgrounded()
        }
        composeRule.onNodeWithTag("player_play_overlay").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Putar video").assertIsDisplayed()
    }

    @Test
    fun permanentEmbedErrorOffersWatchOnYouTubeInsteadOfRetry() {
        val viewModel = PlayerViewModel()
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreenContent(
                    gallery = testGallery(),
                    initialIndex = 0,
                    onBack = {},
                    playerViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }

        composeRule.runOnUiThread {
            viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video tidak dapat diputar di aplikasi")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("player_error_watch_youtube").assertIsDisplayed()
        composeRule.onNodeWithTag("player_error_retry").assertDoesNotExist()
    }
}
