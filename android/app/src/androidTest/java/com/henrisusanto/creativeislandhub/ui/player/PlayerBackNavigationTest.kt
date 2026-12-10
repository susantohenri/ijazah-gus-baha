package com.henrisusanto.creativeislandhub.ui.player

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.ui.gallery.GalleryScreen
import com.henrisusanto.creativeislandhub.ui.navigation.NavRoutes
import com.henrisusanto.creativeislandhub.ui.playlist.PlaylistScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Rule
import org.junit.Test

/**
 * Verifies that leaving the player - via the top-bar back arrow or the system
 * back - always lands on the video list (playlist) of that gallery, never on
 * the gallery list.
 */
class PlayerBackNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val gallery = Gallery(
        id = "gallery-one",
        title = "Galeri Satu",
        videos = listOf(
            Video(
                id = "video0",
                title = "Video 1",
                youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                durationSeconds = 60,
            ),
            Video(
                id = "video1",
                title = "Video 2",
                youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                durationSeconds = 60,
            ),
        ),
    )

    private fun setApp() {
        val viewModel = GalleryViewModel(
            FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = listOf(gallery))),
            ),
        )

        composeRule.setContent {
            IjazahGusBahaTheme {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = NavRoutes.GALLERY,
                ) {
                    composable(NavRoutes.GALLERY) {
                        GalleryScreen(
                            onGalleryClick = { galleryId ->
                                navController.navigate(NavRoutes.playlist(galleryId))
                            },
                            onPlayVideo = { galleryId, videoIndex ->
                                navController.navigate(
                                    NavRoutes.player(galleryId, videoIndex),
                                )
                            },
                            viewModel = viewModel,
                        )
                    }

                    composable(
                        route = NavRoutes.PLAYLIST,
                        arguments = listOf(
                            navArgument("galleryId") { type = NavType.StringType },
                        ),
                    ) { backStackEntry ->
                        val galleryId = Uri.decode(
                            backStackEntry.arguments?.getString("galleryId").orEmpty(),
                        )
                        PlaylistScreen(
                            galleryId = galleryId,
                            onBack = { navController.popBackStack() },
                            onVideoClick = { selectedGalleryId, videoIndex ->
                                navController.navigate(
                                    NavRoutes.player(selectedGalleryId, videoIndex),
                                )
                            },
                            viewModel = viewModel,
                        )
                    }

                    composable(
                        route = NavRoutes.PLAYER,
                        arguments = listOf(
                            navArgument("galleryId") { type = NavType.StringType },
                            navArgument("videoIndex") { type = NavType.IntType },
                        ),
                    ) { backStackEntry ->
                        val galleryId = Uri.decode(
                            backStackEntry.arguments?.getString("galleryId").orEmpty(),
                        )
                        val videoIndex =
                            backStackEntry.arguments?.getInt("videoIndex") ?: 0
                        PlayerScreenContent(
                            gallery = gallery,
                            initialIndex = videoIndex,
                            onBack = {
                                if (!NavRoutes.navigateBackToPlaylist(
                                        navController,
                                        galleryId,
                                    )
                                ) {
                                    navController.popBackStack()
                                }
                            },
                            playerContent = { modifier -> Box(modifier) },
                        )
                    }
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_gallery-one")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun openPlayerDirectlyFromGallery() {
        // gallery-one has never been opened, so the first click plays video 1.
        composeRule.onNodeWithTag("gallery_card_gallery-one").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Galeri Satu").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Video 1 dari 2").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertPlaylistShown() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("playlist_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("playlist_list").assertIsDisplayed()
    }

    @Test
    fun topBarBackFromDirectPlayerGoesToVideoList() {
        setApp()
        openPlayerDirectlyFromGallery()

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertPlaylistShown()
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertDoesNotExist()

        // And from the playlist, back returns to the gallery list as usual.
        composeRule.onNodeWithContentDescription("Kembali").performClick()
        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_gallery-one")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun systemBackFromDirectPlayerGoesToVideoList() {
        setApp()
        openPlayerDirectlyFromGallery()

        composeRule.activity.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }

        assertPlaylistShown()
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertDoesNotExist()
    }

    @Test
    fun topBarBackFromPlaylistPlayerGoesToVideoList() {
        setApp()

        // First click plays directly (first open). Back lands on the playlist,
        // which is now on the back stack. From there open a video the regular
        // way and press back again: it must return to that playlist instance.
        openPlayerDirectlyFromGallery()
        composeRule.onNodeWithContentDescription("Kembali").performClick()
        assertPlaylistShown()

        composeRule.onNodeWithTag("playlist_video_video0").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video 1 dari 2").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertPlaylistShown()
    }
}
