package com.henrisusanto.creativeislandhub.ui.gallery

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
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
import com.henrisusanto.creativeislandhub.ui.navigation.NavRoutes
import com.henrisusanto.creativeislandhub.ui.playlist.PlaylistScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Instrumentation test for the gallery -> playlist -> back flow using the real
 * screens and a fake repository. This verifies the navigation contract and that
 * every video row is reachable (including the tail of a long list).
 */
class GalleryPlaylistFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val thumbnailId = "dQw4w9WgXcQ"

    private fun video(galleryIndex: Int, videoIndex: Int): Video = Video(
        id = "v${galleryIndex}${videoIndex}abcdefg",
        title = "Video ${galleryIndex + 1}-${(videoIndex + 1).toString().padStart(2, '0')}",
        youtubeUrl = "https://www.youtube.com/watch?v=$thumbnailId",
        durationSeconds = 60 + videoIndex,
    )

    private fun sampleGallery(index: Int, videoCount: Int = 8) = Gallery(
        id = "gallery-$index",
        title = "Galeri $index",
        thumbnail = "https://i.ytimg.com/vi/$thumbnailId/hqdefault.jpg",
        videos = List(videoCount) { video(index, it) },
    )

    private fun setApp(galleries: List<Gallery>) {
        val viewModel = GalleryViewModel(
            FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = galleries)),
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
                            // Playing is not part of this flow; the list button is used.
                            onPlayVideo = { _, _ -> },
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
                }
            }
        }
    }

    private fun waitUntilAllGalleriesAreDisplayed(galleries: List<Gallery>) {
        composeRule.waitUntil(5_000) {
            galleries.all { gallery ->
                composeRule
                    .onAllNodesWithTag("gallery_card_${gallery.id}")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }
    }

    @Test
    fun galleryToPlaylistShowsAllVideosAndBackReturnsToGallery() {
        val galleries = List(5) { sampleGallery(it) }
        setApp(galleries)

        waitUntilAllGalleriesAreDisplayed(galleries)

        composeRule.onNodeWithTag("gallery_list_gallery-1").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Galeri 1").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("8 video").fetchSemanticsNodes().isNotEmpty()
        }

        val gallery = galleries.first { it.id == "gallery-1" }
        assertEquals(8, gallery.videos.size)

        gallery.videos.forEachIndexed { index, video ->
            composeRule.onNodeWithTag("playlist_list").performScrollToIndex(index)
            composeRule.onNodeWithTag("playlist_video_${video.id}").assertIsDisplayed()
        }

        composeRule.onNodeWithContentDescription("Kembali").performClick()
        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_gallery-1")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun searchFiltersGalleriesByTitle() {
        val galleries = listOf(
            sampleGallery(1),
            Gallery(
                id = "kajian",
                title = "Kajian Kitab",
                thumbnail = "https://i.ytimg.com/vi/$thumbnailId/hqdefault.jpg",
                videos = listOf(video(2, 0)),
            ),
        )
        setApp(galleries)

        waitUntilAllGalleriesAreDisplayed(galleries)

        composeRule.onNodeWithTag("gallery_search").performTextInput("kajian")

        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_kajian")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_card_kajian").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_card_gallery-1").assertDoesNotExist()
    }

    @Test
    fun searchFindsGalleriesByVideoTitle() {
        val galleries = listOf(
            Gallery(
                id = "kajian",
                title = "Kajian Kitab",
                thumbnail = "https://i.ytimg.com/vi/$thumbnailId/hqdefault.jpg",
                videos = listOf(
                    Video(
                        id = "v2abcdefgh",
                        title = "Tafsir Surat Al-Fatihah",
                        youtubeUrl = "https://www.youtube.com/watch?v=$thumbnailId",
                        durationSeconds = 90,
                    ),
                ),
            ),
            Gallery(
                id = "lain",
                title = "Galeri Lain",
                thumbnail = "https://i.ytimg.com/vi/$thumbnailId/hqdefault.jpg",
                videos = listOf(video(3, 0)),
            ),
        )
        setApp(galleries)

        waitUntilAllGalleriesAreDisplayed(galleries)

        composeRule.onNodeWithTag("gallery_search").performTextInput("al-fatihah")

        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithTag("gallery_card_kajian")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("gallery_card_kajian").assertIsDisplayed()
        composeRule.onNodeWithTag("gallery_card_lain").assertDoesNotExist()
    }

    @Test
    fun playlistScrollsThroughLongList() {
        val longGallery = Gallery(
            id = "long",
            title = "Galeri Panjang",
            thumbnail = "https://i.ytimg.com/vi/$thumbnailId/hqdefault.jpg",
            videos = List(50) { video(0, it) },
        )
        setApp(listOf(longGallery))

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("gallery_card_long").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("gallery_list_long").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("50 video").fetchSemanticsNodes().isNotEmpty()
        }

        val last = longGallery.videos.last()
        composeRule.onNodeWithTag("playlist_list").performScrollToIndex(longGallery.videos.lastIndex)
        composeRule.onNodeWithTag("playlist_video_${last.id}").assertIsDisplayed()
    }
}