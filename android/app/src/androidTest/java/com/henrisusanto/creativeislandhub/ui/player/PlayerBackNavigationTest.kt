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
import androidx.compose.ui.test.performClick
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.FakeWatchedVideoStore
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.ui.gallery.GalleryScreen
import com.henrisusanto.creativeislandhub.ui.navigation.NavRoutes
import com.henrisusanto.creativeislandhub.ui.playlist.PlaylistScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Rule
import org.junit.Test

/**
 * Leaving the player - via the top-bar back arrow or the system back - returns
 * to the video list of the gallery being played. A player opened from Favorit
 * returns to Favorit instead.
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

    private fun setApp(store: FakeWatchedVideoStore = FakeWatchedVideoStore()) {
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = listOf(gallery))),
            ),
            watchedVideoStore = store,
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
                            navArgument(NavRoutes.ARG_SOURCE) {
                                type = NavType.StringType
                                defaultValue = NavRoutes.SOURCE_GALLERY
                            },
                        ),
                    ) { backStackEntry ->
                        val galleryId = Uri.decode(
                            backStackEntry.arguments?.getString("galleryId").orEmpty(),
                        )
                        val videoIndex =
                            backStackEntry.arguments?.getInt("videoIndex") ?: 0
                        PlayerScreen(
                            galleryId = galleryId,
                            videoIndex = videoIndex,
                            onBack = {
                                val source = backStackEntry.arguments
                                    ?.getString(NavRoutes.ARG_SOURCE)
                                    ?: NavRoutes.SOURCE_GALLERY
                                if (source == NavRoutes.SOURCE_BOOKMARKS) {
                                    navController.popBackStack()
                                } else if (
                                    !NavRoutes.navigateBackToPlaylist(
                                        navController,
                                        galleryId,
                                    )
                                ) {
                                    navController.popBackStack()
                                }
                            },
                            galleryViewModel = viewModel,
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
            composeRule.onAllNodesWithText("Video 1 dari 2").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertGalleryShown() {
        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_gallery-one")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertIsDisplayed()
    }

    private fun assertPlaylistShown() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("playlist_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("playlist_list").assertIsDisplayed()
    }

    private fun pressSystemBack() {
        composeRule.activity.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
    }

    @Test
    fun topBarBackFromDirectPlayerGoesToVideoList() {
        setApp()
        openPlayerDirectlyFromGallery()

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertPlaylistShown()
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertDoesNotExist()
    }

    @Test
    fun systemBackFromDirectPlayerGoesToVideoList() {
        setApp()
        openPlayerDirectlyFromGallery()

        pressSystemBack()

        assertPlaylistShown()
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertDoesNotExist()
    }

    @Test
    fun backFromLastWatchedDirectPlayerGoesToVideoList() {
        setApp(
            store = FakeWatchedVideoStore(
                stored = WatchedVideo("gallery-one", "video1"),
            ),
        )

        composeRule.onNodeWithTag("gallery_card_gallery-one").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video 2 dari 2").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertPlaylistShown()
        composeRule.onNodeWithTag("gallery_card_gallery-one").assertDoesNotExist()
    }

    @Test
    fun secondBackFromVideoListGoesToGallery() {
        setApp()
        openPlayerDirectlyFromGallery()

        composeRule.onNodeWithContentDescription("Kembali").performClick()
        assertPlaylistShown()

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertGalleryShown()
        composeRule.onNodeWithTag("playlist_list").assertDoesNotExist()
    }

    @Test
    fun backFromPlaylistPlayerGoesToPlaylist() {
        setApp()

        composeRule.onNodeWithTag("gallery_list_gallery-one").performClick()
        assertPlaylistShown()

        composeRule.onNodeWithTag("playlist_video_video0").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video 1 dari 2").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        assertPlaylistShown()
    }
}
