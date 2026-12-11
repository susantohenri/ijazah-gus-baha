package com.henrisusanto.creativeislandhub.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.henrisusanto.creativeislandhub.AppNavigation
import com.henrisusanto.creativeislandhub.FakeBookmarkStore
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.FakeWatchedVideoStore
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.stateTestGallery
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Verifies the Galeri | Favorit bottom navigation and that the player returns to
 * the page that opened it.
 */
class MainNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun galleries() = listOf(
        stateTestGallery(id = "gallery-one", title = "Galeri Satu", videoCount = 2),
    )

    private fun setApp(bookmarks: List<BookmarkedVideo> = emptyList()) {
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = galleries())),
            ),
            watchedVideoStore = FakeWatchedVideoStore(),
            bookmarkStore = FakeBookmarkStore(bookmarks),
        )

        composeRule.setContent {
            IjazahGusBahaTheme {
                AppNavigation(
                    galleryViewModel = viewModel,
                    playerContent = { modifier -> Box(modifier) },
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("gallery_card_gallery-one").fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertTagMissing(tag: String) {
        assertTrue(
            "Expected no node with tag: $tag",
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun bottomBarIsOnlyShownOnRootPages() {
        setApp()

        composeRule.onNodeWithTag("nav_tab_gallery").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_bookmarks").assertIsDisplayed()

        composeRule.onNodeWithTag("gallery_list_gallery-one").performClick()
        waitForTag("playlist_list")
        assertTagMissing("nav_tab_gallery")
        assertTagMissing("nav_tab_bookmarks")
    }

    @Test
    fun backFromDirectGalleryPlayerShowsTheVideoList() {
        setApp()

        composeRule.onNodeWithTag("gallery_card_gallery-one").performClick()
        waitForText("Video 1 dari 2")

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        waitForTag("playlist_list")
        composeRule.onNodeWithTag("playlist_list").assertIsDisplayed()
        assertTagMissing("gallery_card_gallery-one")
    }

    @Test
    fun selectingATabOpensItsRootAndDropsTheDetailPage() {
        setApp()

        composeRule.onNodeWithTag("gallery_list_gallery-one").performClick()
        waitForTag("playlist_list")

        // The bar is hidden on the detail page, so go back to the tab root first.
        composeRule.onNodeWithContentDescription("Kembali").performClick()
        waitForTag("gallery_card_gallery-one")

        composeRule.onNodeWithTag("nav_tab_bookmarks").performClick()
        waitForText("Favorit")
        composeRule.onNodeWithTag("nav_tab_bookmarks").assertIsDisplayed()
        assertTagMissing("playlist_list")

        composeRule.onNodeWithTag("nav_tab_gallery").performClick()
        waitForTag("gallery_card_gallery-one")
        assertTagMissing("playlist_list")
    }

    @Test
    fun playerFromFavoritReturnsToFavoritAndShowsTheVideoTitle() {
        setApp(bookmarks = listOf(BookmarkedVideo("gallery-one", "video0", 1000L)))

        composeRule.onNodeWithTag("nav_tab_bookmarks").performClick()
        waitForTag("bookmark_video_video0")

        composeRule.onNodeWithTag("bookmark_video_video0").performClick()

        // The Favorit queue holds one video, so the player counts within it.
        waitForText("Video 1 dari 1")
        composeRule.onNodeWithTag("player_gesture_surface").assertExists()
        // The overlay shows the video title, not the page name.
        composeRule.onNodeWithText("Video 1").assertExists()
        assertTagMissing("nav_tab_bookmarks")

        composeRule.onNodeWithContentDescription("Kembali").performClick()

        waitForTag("bookmark_video_video0")
        composeRule.onNodeWithTag("bookmark_video_video0").assertIsDisplayed()
    }

    @Test
    fun settingsOpensFromGalleryAndBackReturns() {
        setApp()

        composeRule.onNodeWithTag("open_settings").performClick()
        waitForTag("settings_screen")
        assertTagMissing("nav_tab_gallery")
        assertTagMissing("nav_tab_bookmarks")

        composeRule.onNodeWithContentDescription("Kembali").performClick()
        waitForTag("gallery_card_gallery-one")
        composeRule.onNodeWithTag("nav_tab_gallery").assertIsDisplayed()
    }

    @Test
    fun settingsOpensFromFavoritAndBackReturns() {
        setApp(bookmarks = listOf(BookmarkedVideo("gallery-one", "video0", 1000L)))

        composeRule.onNodeWithTag("nav_tab_bookmarks").performClick()
        waitForTag("bookmark_video_video0")

        composeRule.onNodeWithTag("open_settings").performClick()
        waitForTag("settings_screen")
        assertTagMissing("nav_tab_bookmarks")

        composeRule.onNodeWithContentDescription("Kembali").performClick()
        waitForTag("bookmark_video_video0")
        composeRule.onNodeWithTag("nav_tab_bookmarks").assertIsDisplayed()
    }
}
