package com.henrisusanto.creativeislandhub.ui.common

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.henrisusanto.creativeislandhub.FakeContentRepository
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import com.henrisusanto.creativeislandhub.ui.gallery.GalleryScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel
import org.junit.Rule
import org.junit.Test

class ThumbnailPlaceholderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun brokenThumbnailShowsPlaceholderInsteadOfBlank() {
        val gallery = Gallery(
            id = "broken-thumbnail",
            title = "Galeri Thumbnail Rusak",
            thumbnail = "data:image/png;base64,AAAA",
            videos = listOf(
                Video(
                    id = "dQw4w9WgXcQ",
                    title = "Video Thumbnail Rusak",
                    youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    durationSeconds = 60,
                ),
            ),
        )

        composeRule.setContent {
            IjazahGusBahaTheme {
                GalleryScreen(
                    onGalleryClick = {},
                    viewModel = GalleryViewModel(
                        FakeContentRepository(
                            ContentResult.Success(GalleryResponse(galleries = listOf(gallery))),
                        ),
                    ),
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Galeri Thumbnail Rusak").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(THUMBNAIL_PLACEHOLDER_TAG, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithTag(THUMBNAIL_PLACEHOLDER_TAG, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Galeri Thumbnail Rusak").assertIsDisplayed()
        composeRule.onNodeWithText("1 video").assertIsDisplayed()
    }

    @Test
    fun thumbnailWithoutModelShowsPlaceholder() {
        composeRule.setContent {
            IjazahGusBahaTheme {
                Thumbnail(
                    model = null,
                    contentDescription = "Thumbnail tanpa model",
                    modifier = Modifier
                        .size(120.dp)
                        .aspectRatio(16f / 9f),
                )
            }
        }

        composeRule.onNodeWithTag(THUMBNAIL_PLACEHOLDER_TAG).assertIsDisplayed()
    }
}