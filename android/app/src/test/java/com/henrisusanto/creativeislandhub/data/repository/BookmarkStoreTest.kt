package com.henrisusanto.creativeislandhub.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkStoreTest {

    @Test
    fun `encode and decode keep order and timestamps`() {
        val bookmarks = listOf(
            BookmarkedVideo("gallery-b", "video-2", 2000L),
            BookmarkedVideo("gallery-a", "video-1", 1000L),
        )

        val decoded = BookmarkCodec.decode(BookmarkCodec.encode(bookmarks))

        assertEquals(bookmarks, decoded)
    }

    @Test
    fun `decode sorts newest saved first`() {
        val bookmarks = listOf(
            BookmarkedVideo("gallery-a", "video-1", 1000L),
            BookmarkedVideo("gallery-b", "video-2", 3000L),
            BookmarkedVideo("gallery-c", "video-3", 2000L),
        )

        val decoded = BookmarkCodec.decode(BookmarkCodec.encode(bookmarks))

        assertEquals(
            listOf("video-2", "video-3", "video-1"),
            decoded.map { it.videoId },
        )
    }

    @Test
    fun `decode drops duplicate composite keys`() {
        val bookmarks = listOf(
            BookmarkedVideo("gallery-a", "video-1", 2000L),
            BookmarkedVideo("gallery-a", "video-1", 1000L),
            BookmarkedVideo("gallery-b", "video-1", 1000L),
        )

        val decoded = BookmarkCodec.decode(BookmarkCodec.encode(bookmarks))

        assertEquals(2, decoded.size)
        assertEquals(listOf("gallery-a", "gallery-b"), decoded.map { it.galleryId })
    }

    @Test
    fun `corrupt or missing data decodes to an empty list`() {
        assertTrue(BookmarkCodec.decode(null).isEmpty())
        assertTrue(BookmarkCodec.decode("").isEmpty())
        assertTrue(BookmarkCodec.decode("not json").isEmpty())
        assertTrue(BookmarkCodec.decode("""{"galleryId":"a"}""").isEmpty())
    }

    @Test
    fun `entries without a gallery or video id are dropped`() {
        val raw = """[{"galleryId":"","videoId":"video-1","addedAtMillis":1},
            {"galleryId":"gallery-a","videoId":"","addedAtMillis":2},
            {"galleryId":"gallery-b","videoId":"video-2","addedAtMillis":3}]"""

        val decoded = BookmarkCodec.decode(raw)

        assertEquals(listOf("video-2"), decoded.map { it.videoId })
    }
}
