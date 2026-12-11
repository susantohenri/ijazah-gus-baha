package com.henrisusanto.creativeislandhub.ui.gallery

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.FakeWatchedVideoStore
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.repository.CompletedVideo
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideo
import com.henrisusanto.creativeislandhub.stateTestGallery
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GalleryLastWatchedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setGallery(
        store: FakeWatchedVideoStore,
        galleries: List<Gallery> = listOf(
            stateTestGallery(id = "gallery-zero", title = "Galeri Nol"),
            stateTestGallery(id = "gallery-one", title = "Galeri Satu"),
            stateTestGallery(id = "gallery-two", title = "Galeri Dua"),
        ),
        onGalleryClick: (String) -> Unit = {},
        onPlayVideo: (String, Int) -> Unit = { _, _ -> },
    ) {
        val viewModel = GalleryViewModel(
            repository = FakeContentRepository(
                ContentResult.Success(GalleryResponse(galleries = galleries)),
            ),
            watchedVideoStore = store,
        )

        composeRule.setContent {
            IjazahGusBahaTheme {
                GalleryScreen(
                    onGalleryClick = onGalleryClick,
                    onPlayVideo = onPlayVideo,
                    viewModel = viewModel,
                )
            }
        }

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
    fun lastWatchedGalleryIsShownFirst() {
        setGallery(FakeWatchedVideoStore(WatchedVideo("gallery-two", "video0")))

        val prioritizedTop = composeRule
            .onNodeWithTag("gallery_card_gallery-two")
            .fetchSemanticsNode()
            .boundsInRoot.top
        val otherTop = composeRule
            .onNodeWithTag("gallery_card_gallery-one")
            .fetchSemanticsNode()
            .boundsInRoot.top

        assertTrue("gallery-two should be in the first row", prioritizedTop < otherTop)
    }

    @Test
    fun clickingLastWatchedGalleryPlaysLastWatchedVideo() {
        var played: Pair<String, Int>? = null
        var clicked: String? = null
        setGallery(
            store = FakeWatchedVideoStore(WatchedVideo("gallery-two", "video1")),
            onGalleryClick = { clicked = it },
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_card_gallery-two").performClick()

        composeRule.runOnIdle {
            assertEquals("gallery-two" to 1, played)
            assertNull(clicked)
        }
    }

    @Test
    fun clickingOtherGalleryPlaysItsFirstVideo() {
        var played: Pair<String, Int>? = null
        var clicked: String? = null
        setGallery(
            store = FakeWatchedVideoStore(WatchedVideo("gallery-two", "video1")),
            onGalleryClick = { clicked = it },
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_card_gallery-zero").performClick()

        composeRule.runOnIdle {
            assertEquals("gallery-zero" to 0, played)
            assertNull(clicked)
        }
    }

    @Test
    fun clickingTheSameGalleryTwiceAlwaysPlaysTheSameVideo() {
        var played: Pair<String, Int>? = null
        var clicked: String? = null
        setGallery(
            store = FakeWatchedVideoStore(WatchedVideo("gallery-two", "video1")),
            onGalleryClick = { clicked = it },
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        // gallery-zero has never been opened.
        composeRule.onNodeWithTag("gallery_card_gallery-zero").performClick()
        composeRule.runOnIdle { assertEquals("gallery-zero" to 0, played) }

        composeRule.onNodeWithTag("gallery_card_gallery-zero").performClick()
        composeRule.runOnIdle {
            assertEquals("gallery-zero" to 0, played)
            assertNull(clicked)
        }
    }

    @Test
    fun listButtonOpensPlaylistWithoutPlaying() {
        var played: Pair<String, Int>? = null
        var clicked: String? = null
        setGallery(
            store = FakeWatchedVideoStore(WatchedVideo("gallery-two", "video1")),
            onGalleryClick = { clicked = it },
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_list_gallery-zero").performClick()

        composeRule.runOnIdle {
            assertEquals("gallery-zero", clicked)
            assertNull(played)
        }
    }

    @Test
    fun everyGalleryResumesItsOwnLastVideo() {
        val played = mutableListOf<Pair<String, Int>>()
        setGallery(
            store = FakeWatchedVideoStore(
                stored = WatchedVideo("gallery-two", "video1"),
                initialWatchedByGallery = mapOf(
                    "gallery-zero" to WatchedVideo("gallery-zero", "video1"),
                    "gallery-two" to WatchedVideo("gallery-two", "video1"),
                ),
            ),
            onPlayVideo = { galleryId, videoIndex -> played += galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_card_gallery-zero").performClick()
        composeRule.onNodeWithTag("gallery_card_gallery-two").performClick()

        composeRule.runOnIdle {
            assertEquals(listOf("gallery-zero" to 1, "gallery-two" to 1), played)
        }
    }

    @Test
    fun firstTimeGalleryWithNoVideosOpensPlaylist() {
        var played: Pair<String, Int>? = null
        var clicked: String? = null
        val empty = Gallery(id = "empty", title = "Galeri Kosong", videos = emptyList())
        setGallery(
            store = FakeWatchedVideoStore(),
            galleries = listOf(empty),
            onGalleryClick = { clicked = it },
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_card_empty").performClick()

        composeRule.runOnIdle {
            assertNull(played)
            assertEquals("empty", clicked)
        }
    }

    @Test
    fun finishedGalleryIsShownLast() {
        setGallery(
            store = FakeWatchedVideoStore(
                completedVideos = setOf(
                    CompletedVideo("gallery-zero", "video0"),
                    CompletedVideo("gallery-zero", "video1"),
                ),
            ),
        )

        val finishedTop = composeRule
            .onNodeWithTag("gallery_card_gallery-zero")
            .fetchSemanticsNode()
            .boundsInRoot.top
        val lastGalleryTop = composeRule
            .onNodeWithTag("gallery_card_gallery-two")
            .fetchSemanticsNode()
            .boundsInRoot.top

        assertTrue(
            "gallery-zero should come after the unfinished galleries",
            finishedTop > lastGalleryTop,
        )
    }

    @Test
    fun partiallyWatchedGalleryKeepsItsOrder() {
        setGallery(
            store = FakeWatchedVideoStore(
                completedVideos = setOf(CompletedVideo("gallery-zero", "video0")),
            ),
        )

        val partlyWatchedTop = composeRule
            .onNodeWithTag("gallery_card_gallery-zero")
            .fetchSemanticsNode()
            .boundsInRoot.top
        val otherTop = composeRule
            .onNodeWithTag("gallery_card_gallery-one")
            .fetchSemanticsNode()
            .boundsInRoot.top

        assertTrue("gallery-zero should stay in the first row", partlyWatchedTop < otherTop)
    }

    @Test
    fun missingLastWatchedVideoFallsBackToFirstVideo() {
        var played: Pair<String, Int>? = null
        setGallery(
            store = FakeWatchedVideoStore(WatchedVideo("gallery-two", "removed-video")),
            onPlayVideo = { galleryId, videoIndex -> played = galleryId to videoIndex },
        )

        composeRule.onNodeWithTag("gallery_card_gallery-two").performClick()

        composeRule.runOnIdle {
            assertEquals("gallery-two" to 0, played)
        }
    }
}
