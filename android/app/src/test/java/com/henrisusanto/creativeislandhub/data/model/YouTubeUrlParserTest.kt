package com.henrisusanto.creativeislandhub.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeUrlParserTest {

    @Test
    fun `reads id from watch url`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://www.youtube.com/watch?v=25O9SeZcbJg"),
        )
    }

    @Test
    fun `reads id from watch url with extra parameters`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://www.youtube.com/watch?app=desktop&v=25O9SeZcbJg&t=10s"),
        )
    }

    @Test
    fun `reads id from short url`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://youtu.be/25O9SeZcbJg?si=abc"),
        )
    }

    @Test
    fun `reads id from embed url`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://www.youtube.com/embed/25O9SeZcbJg"),
        )
    }

    @Test
    fun `reads id from nocookie embed url`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://www.youtube-nocookie.com/embed/25O9SeZcbJg?rel=0"),
        )
    }

    @Test
    fun `reads id from shorts url`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://youtube.com/shorts/25O9SeZcbJg"),
        )
    }

    @Test
    fun `reads id from live url and mobile host`() {
        assertEquals(
            "25O9SeZcbJg",
            YouTubeUrlParser.parseId("https://m.youtube.com/live/25O9SeZcbJg"),
        )
    }

    @Test
    fun `accepts a bare id`() {
        assertEquals("25O9SeZcbJg", YouTubeUrlParser.parseId("25O9SeZcbJg"))
    }

    @Test
    fun `rejects an unknown host`() {
        assertNull(YouTubeUrlParser.parseId("https://example.com/watch?v=25O9SeZcbJg"))
    }

    @Test
    fun `rejects a short or malformed id`() {
        assertNull(YouTubeUrlParser.parseId("https://www.youtube.com/watch?v=short"))
        assertNull(YouTubeUrlParser.parseId("https://youtu.be/"))
    }

    @Test
    fun `rejects text that is not a url`() {
        assertNull(YouTubeUrlParser.parseId("not a url"))
        assertNull(YouTubeUrlParser.parseId(""))
        assertNull(YouTubeUrlParser.parseId("/embed/25O9SeZcbJg"))
    }

    @Test
    fun `validates id shape`() {
        assertFalse(YouTubeUrlParser.isValidId("25O9SeZcbJ"))
        assertFalse(YouTubeUrlParser.isValidId("25O9SeZcbJg!"))
    }

    @Test
    fun `video model resolves its youtube id`() {
        val video = Video(
            id = "placeholder",
            title = "Title",
            youtubeUrl = "https://youtu.be/25O9SeZcbJg",
        )
        assertEquals("25O9SeZcbJg", video.youtubeVideoId)
        assertEquals("https://i.ytimg.com/vi/25O9SeZcbJg/hqdefault.jpg", video.thumbnailUrl)
    }
}
