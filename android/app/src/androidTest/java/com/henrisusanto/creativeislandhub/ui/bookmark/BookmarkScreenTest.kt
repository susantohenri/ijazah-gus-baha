package com.henrisusanto.creativeislandhub.ui.bookmark

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.henrisusanto.creativeislandhub.DeferredContentRepository
import com.henrisusanto.creativeislandhub.FakeBookmarkStore
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.stateTestGallery
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookmarkScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val gallery = stateTestGallery(
        id = "gallery-one",
        title = "Galeri Satu",
        videoCount = 2,
    )

    private fun setBookmarks(
        viewModel: GalleryViewModel,
        onVideoClick: (String, Int) -> Unit = { _, _ -> },
    ) {
        composeRule.setContent {
            IjazahGusBahaTheme {
                BookmarkScreen(
                    onVideoClick = onVideoClick,
                    viewModel = viewModel,
                )
            }
        }
    }

    private fun catalogViewModel(bookmarks: FakeBookmarkStore = FakeBookmarkStore()) =
        GalleryViewModel(
            repository = FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = listOf(gallery))),
            ),
            bookmarkStore = bookmarks,
        )

    @Test
    fun loadingShowsSpinner() {
        setBookmarks(
            GalleryViewModel(
                repository = DeferredContentRepository(),
                bookmarkStore = FakeBookmarkStore(),
            ),
        )

        composeRule.onNodeWithTag("loading_state").assertIsDisplayed()
    }

    @Test
    fun networkErrorShowsMessageAndRetry() {
        setBookmarks(
            GalleryViewModel(
                repository = FakeContentRepository(
                    ContentResult.Failure(ContentError.Network(IOException("offline"))),
                ),
                bookmarkStore = FakeBookmarkStore(),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Koneksi gagal. Periksa jaringan internet dan coba lagi.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Coba Lagi").assertIsDisplayed()
    }

    @Test
    fun emptyCatalogShowsEmptyGalleriesMessage() {
        setBookmarks(
            GalleryViewModel(
                repository = FakeContentRepository(
                    ContentResult.Success(GalleryResponse(galleries = emptyList())),
                ),
                bookmarkStore = FakeBookmarkStore(),
            ),
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Belum ada galeri.").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Belum ada galeri.").assertIsDisplayed()
    }

    @Test
    fun noBookmarksShowsEmptyHint() {
        setBookmarks(catalogViewModel())

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(
                "Belum ada video Favorit. Ketuk ikon bookmark pada video untuk menyimpannya.",
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Favorit").assertIsDisplayed()
    }

    @Test
    fun bookmarkOfAMissingVideoIsHiddenButKeptInStorage() {
        val orphan = BookmarkedVideo("gallery-gone", "video0", 1000L)
        val store = FakeBookmarkStore(listOf(orphan))

        setBookmarks(catalogViewModel(store))

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Video Favorit tidak lagi tersedia.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("bookmark_list").assertDoesNotExist()
        assertEquals(listOf(orphan), store.bookmarks.value)
    }

    @Test
    fun validBookmarkIsShownAndOpensItsVideo() {
        var clicked: Pair<String, Int>? = null
        val orphan = BookmarkedVideo("gallery-gone", "video0", 5000L)
        val valid = BookmarkedVideo("gallery-one", "video1", 2000L)

        setBookmarks(
            viewModel = catalogViewModel(FakeBookmarkStore(listOf(orphan, valid))),
            onVideoClick = { galleryId, videoIndex -> clicked = galleryId to videoIndex },
        )

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("bookmark_video_video1").fetchSemanticsNodes().isNotEmpty()
        }
        // The orphan is not listed.
        composeRule.onNodeWithTag("bookmark_video_video0").assertDoesNotExist()
        composeRule.onNodeWithText("Video 2").assertIsDisplayed()
        // The gallery name and the duration give context on the Favorit row.
        composeRule.onNodeWithText("Galeri Satu • 01:00").assertIsDisplayed()

        composeRule.onNodeWithTag("bookmark_video_video1").performClick()
        assertEquals("gallery-one" to 1, clicked)
    }

    @Test
    fun toggleIconRemovesTheRowAndTheBookmark() {
        val store = FakeBookmarkStore(
            listOf(BookmarkedVideo("gallery-one", "video1", 2000L)),
        )

        setBookmarks(catalogViewModel(store))

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("bookmark_video_video1").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("bookmark_toggle_video1").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("bookmark_video_video1").fetchSemanticsNodes().isEmpty()
        }
        assertTrue(store.bookmarks.value.isEmpty())
        composeRule.onNodeWithText(
            "Belum ada video Favorit. Ketuk ikon bookmark pada video untuk menyimpannya.",
        ).assertIsDisplayed()
    }
}
