package com.henrisusanto.creativeislandhub.ui.bookmark

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkQueueTest {

    private fun video(id: String) = Video(
        id = id,
        title = "Judul $id",
        youtubeUrl = "https://www.youtube.com/watch?v=$id",
        durationSeconds = 60,
    )

    private val galleries = listOf(
        Gallery(
            id = "gallery-a",
            title = "Galeri A",
            videos = listOf(video("aaa111"), video("aaa222")),
        ),
        Gallery(
            id = "gallery-b",
            title = "Galeri B",
            videos = listOf(video("bbb111")),
        ),
    )

    @Test
    fun `resolves valid bookmarks newest first with their own gallery`() {
        val bookmarks = listOf(
            BookmarkedVideo("gallery-b", "bbb111", 3000L),
            BookmarkedVideo("gallery-a", "aaa222", 1000L),
        )

        val items = resolveBookmarks(bookmarks, galleries)

        assertEquals(listOf("bbb111", "aaa222"), items.map { it.video.id })
        assertEquals(listOf("Galeri B", "Galeri A"), items.map { it.galleryTitle })
        assertEquals(listOf("gallery-b", "gallery-a"), items.map { it.galleryId })
    }

    @Test
    fun `stored order is ignored in favor of the saved timestamp`() {
        val bookmarks = listOf(
            BookmarkedVideo("gallery-a", "aaa222", 1000L),
            BookmarkedVideo("gallery-b", "bbb111", 5000L),
        )

        assertEquals(
            listOf("bbb111", "aaa222"),
            resolveBookmarks(bookmarks, galleries).map { it.video.id },
        )
    }

    @Test
    fun `orphan bookmarks are hidden but keep their place in storage`() {
        val orphan = BookmarkedVideo("gallery-gone", "zzz999", 9000L)
        val bookmarks = listOf(orphan, BookmarkedVideo("gallery-a", "aaa111", 1000L))

        val items = resolveBookmarks(bookmarks, galleries)

        assertEquals(listOf("aaa111"), items.map { it.video.id })
        assertEquals(2, bookmarks.size)
        assertTrue(bookmarks.contains(orphan))
    }

    @Test
    fun `bookmark of a video that moved out of its gallery is hidden`() {
        val bookmarks = listOf(BookmarkedVideo("gallery-a", "bbb111", 1000L))

        assertTrue(resolveBookmarks(bookmarks, galleries).isEmpty())
    }

    @Test
    fun `same video id in two galleries keeps both entries`() {
        val shared = listOf(
            Gallery("gallery-a", "Galeri A", videos = listOf(video("shared123"))),
            Gallery("gallery-b", "Galeri B", videos = listOf(video("shared123"))),
        )
        val bookmarks = listOf(
            BookmarkedVideo("gallery-a", "shared123", 2000L),
            BookmarkedVideo("gallery-b", "shared123", 1000L),
        )

        val items = resolveBookmarks(bookmarks, shared)

        assertEquals(2, items.size)
        assertEquals(listOf("gallery-a", "gallery-b"), items.map { it.galleryId })
    }

    @Test
    fun `video index is resolved inside the source gallery`() {
        assertEquals(1, videoIndexInGallery(galleries, "gallery-a", "aaa222"))
        assertEquals(0, videoIndexInGallery(galleries, "gallery-b", "bbb111"))
        assertEquals(-1, videoIndexInGallery(galleries, "gallery-a", "bbb111"))
        assertEquals(-1, videoIndexInGallery(galleries, "missing", "aaa111"))
    }
}
