package com.henrisusanto.creativeislandhub.data

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.Video
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Small JSON fixtures for data-layer tests. */
object ContentFixtures {

    const val YOUTUBE_ID = "25O9SeZcbJg"
    const val OTHER_YOUTUBE_ID = "y1qqtzV8oVk"

    private val json = Json { prettyPrint = true }

    fun video(
        id: String = YOUTUBE_ID,
        title: String = "Video $id",
        durationSeconds: Int? = 54,
    ) = Video(
        id = id,
        title = title,
        youtubeUrl = "https://www.youtube.com/watch?v=$id",
        durationSeconds = durationSeconds,
    )

    fun gallery(
        id: String = "rezeki-kerja-kehidupan",
        title: String = "Rezeki, Kerja & Kehidupan",
        thumbnail: String? = "https://i.ytimg.com/vi/$YOUTUBE_ID/hqdefault.jpg",
        videos: List<Video> = listOf(video(), video(id = OTHER_YOUTUBE_ID)),
    ) = Gallery(
        id = id,
        title = title,
        thumbnail = thumbnail,
        videos = videos,
    )

    fun response(galleries: List<Gallery> = listOf(gallery())) =
        GalleryResponse(version = 1, updatedAt = "2026-12-09", galleries = galleries)

    fun responseJson(response: GalleryResponse = response()): String =
        json.encodeToString(response)
}
