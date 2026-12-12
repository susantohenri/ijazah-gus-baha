package com.henrisusanto.creativeislandhub.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.PlayerPlaybackState
import com.henrisusanto.creativeislandhub.viewmodel.PlayerViewModel
import org.junit.Assert.assertTrue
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

    private fun setPlayer(viewModel: PlayerViewModel, initialIndex: Int = 0) {
        composeRule.setContent {
            IjazahGusBahaTheme {
                PlayerScreenContent(
                    gallery = testGallery(),
                    initialIndex = initialIndex,
                    onBack = {},
                    playerViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }
    }

    private fun waitUntilVideoShown(title: String) {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertNodeDoesNotExist(tag: String) {
        assertTrue(
            "Expected no node with tag: $tag",
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun titleOverlayShowsVideoTitleAndPosition() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        waitUntilVideoShown("Gus Baha Video Satu")
        composeRule.onNodeWithText("Gus Baha Video Satu").assertIsDisplayed()
        composeRule.onNodeWithText("Video 1 dari 3").assertIsDisplayed()
    }

    @Test
    fun tapTogglesPlayPause() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.runOnUiThread { viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING) }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.isPlaying }

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { click() }
        composeRule.waitUntil(5_000) { !viewModel.uiState.value.isPlaying }

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { click() }
        composeRule.waitUntil(5_000) {
            viewModel.uiState.value.playbackState == PlayerPlaybackState.BUFFERING
        }
        composeRule.runOnUiThread { viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING) }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.isPlaying }
    }

    @Test
    fun swipeUpGoesNextAndSwipeDownGoesPrevious() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel, initialIndex = 1)
        waitUntilVideoShown("Gus Baha Video Dua")

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { swipeUp() }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.currentIndex == 2 }
        composeRule.onNodeWithText("Gus Baha Video Tiga").assertIsDisplayed()

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { swipeDown() }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.currentIndex == 1 }
        composeRule.onNodeWithText("Gus Baha Video Dua").assertIsDisplayed()
    }

    @Test
    fun swipeAtBoundariesStaysOnCurrentVideo() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel, initialIndex = 0)
        waitUntilVideoShown("Gus Baha Video Satu")

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { swipeDown() }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.currentIndex == 0 }

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { swipeUp() }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.currentIndex == 1 }
    }

    @Test
    fun playerHasNoPlaybackControls() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        assertNodeDoesNotExist("player_control_previous")
        assertNodeDoesNotExist("player_control_next")
        assertNodeDoesNotExist("player_control_play_pause")
        assertNodeDoesNotExist("player_error_previous")
        assertNodeDoesNotExist("player_error_next")
    }

    @Test
    fun topBarShowsBackArrowAndGalleryName() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.onNodeWithContentDescription("Kembali").assertIsDisplayed()
        composeRule.onNodeWithText("Rezeki, Kerja & Kehidupan").assertIsDisplayed()
    }

    @Test
    fun embedErrorShowsMessageAndSwipeUpSkipsToNext() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.runOnUiThread {
            viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video tidak dapat diputar di aplikasi")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("player_gesture_surface").performTouchInput { swipeUp() }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.currentIndex == 1 }
        composeRule.onNodeWithText("Gus Baha Video Dua").assertIsDisplayed()
    }

    @Test
    fun autoplayBlockedShowsPlayOverlayAndStartsPlayback() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.runOnUiThread { viewModel.onAutoplayBlocked() }
        composeRule.onNodeWithTag("player_play_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Ketuk Putar untuk memulai video").assertIsDisplayed()

        composeRule.onNodeWithTag("player_play_overlay").performClick()
        composeRule.waitUntil(5_000) {
            viewModel.uiState.value.playbackState == PlayerPlaybackState.BUFFERING
        }
    }

    @Test
    fun lifecyclePauseShowsPlayOverlay() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.runOnUiThread { viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_PLAYING) }
        composeRule.waitUntil(5_000) { viewModel.uiState.value.isPlaying }

        composeRule.runOnUiThread { viewModel.onAppBackgrounded() }
        composeRule.onNodeWithTag("player_play_overlay").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Putar video").assertIsDisplayed()
    }

    @Test
    fun permanentEmbedErrorOffersWatchOnYouTubeInsteadOfRetry() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel)

        composeRule.runOnUiThread {
            viewModel.onPlayerError(PlayerViewModel.ERROR_EMBED_DISABLED_150)
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video tidak dapat diputar di aplikasi")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("player_error_watch_youtube").assertIsDisplayed()
        assertNodeDoesNotExist("player_error_retry")
    }

    @Test
    fun lastVideoEndingLoopsBackToFirstVideo() {
        val viewModel = PlayerViewModel()
        setPlayer(viewModel, initialIndex = 2)
        waitUntilVideoShown("Gus Baha Video Tiga")

        composeRule.runOnUiThread {
            viewModel.onPlayerStateChange(PlayerViewModel.YT_STATE_ENDED)
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Gus Baha Video Satu").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Gus Baha Video Satu").assertIsDisplayed()
        composeRule.onNodeWithText("Video 1 dari 3").assertIsDisplayed()
        assertTrue(viewModel.uiState.value.autoplayRequested)
    }
}
