package com.henrisusanto.creativeislandhub.data.repository

import android.content.Context

/**
 * The video the user last watched.
 *
 * [videoId] is the sanitized YouTube video id as stored in [com.henrisusanto.creativeislandhub.data.model.Video.id].
 */
data class WatchedVideo(
    val galleryId: String,
    val videoId: String,
)

/** A video that was played to the end at least once. */
data class CompletedVideo(
    val galleryId: String,
    val videoId: String,
)

/** Persistent record of the last watched video so the home screen can prioritize it. */
interface WatchedVideoStore {
    fun read(): WatchedVideo?

    fun write(video: WatchedVideo)

    /** Ids of galleries the user has opened at least once. */
    fun readOpenedGalleryIds(): Set<String>

    fun markGalleryOpened(galleryId: String)

    /** Videos that the user finished watching, across all galleries. */
    fun readCompletedVideos(): Set<CompletedVideo>

    fun markVideoCompleted(video: CompletedVideo)
}

/**
 * Stores the last watched video in app-private [android.content.SharedPreferences].
 *
 * Writes are best-effort and must never break playback.
 */
class SharedPreferencesWatchedVideoStore(context: Context) : WatchedVideoStore {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    override fun read(): WatchedVideo? {
        val galleryId = preferences.getString(KEY_GALLERY_ID, null)?.takeIf { it.isNotBlank() }
            ?: return null
        val videoId = preferences.getString(KEY_VIDEO_ID, null)?.takeIf { it.isNotBlank() }
            ?: return null
        return WatchedVideo(galleryId = galleryId, videoId = videoId)
    }

    override fun write(video: WatchedVideo) {
        runCatching {
            preferences.edit()
                .putString(KEY_GALLERY_ID, video.galleryId)
                .putString(KEY_VIDEO_ID, video.videoId)
                .apply()
        }
    }

    override fun readOpenedGalleryIds(): Set<String> {
        val stored = preferences.getStringSet(KEY_OPENED_GALLERY_IDS, null)
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
        // Migration: users who watched a video before opened-gallery tracking
        // existed have already opened the gallery holding that video.
        val lastWatchedGalleryId = read()?.galleryId
        return if (lastWatchedGalleryId != null) {
            stored + lastWatchedGalleryId
        } else {
            stored
        }
    }

    override fun markGalleryOpened(galleryId: String) {
        if (galleryId.isBlank()) return
        runCatching {
            val opened = (preferences.getStringSet(KEY_OPENED_GALLERY_IDS, null) ?: emptySet())
                .toMutableSet()
            if (!opened.add(galleryId)) return
            preferences.edit()
                .putStringSet(KEY_OPENED_GALLERY_IDS, opened)
                .apply()
        }
    }

    override fun readCompletedVideos(): Set<CompletedVideo> =
        preferences.getStringSet(KEY_COMPLETED_VIDEOS, null)
            .orEmpty()
            .mapNotNull { entry ->
                val separatorIndex = entry.indexOf(COMPLETED_SEPARATOR)
                if (separatorIndex <= 0) return@mapNotNull null
                val galleryId = entry.substring(0, separatorIndex)
                val videoId = entry.substring(separatorIndex + 1)
                if (videoId.isEmpty()) null else CompletedVideo(galleryId, videoId)
            }
            .toSet()

    override fun markVideoCompleted(video: CompletedVideo) {
        if (video.galleryId.isBlank() || video.videoId.isBlank()) return
        runCatching {
            val completed = (preferences.getStringSet(KEY_COMPLETED_VIDEOS, null) ?: emptySet())
                .toMutableSet()
            if (!completed.add("${video.galleryId}$COMPLETED_SEPARATOR${video.videoId}")) return
            preferences.edit()
                .putStringSet(KEY_COMPLETED_VIDEOS, completed)
                .apply()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "last_watched_video"
        const val KEY_GALLERY_ID = "gallery_id"
        const val KEY_VIDEO_ID = "video_id"
        const val KEY_OPENED_GALLERY_IDS = "opened_gallery_ids"
        const val KEY_COMPLETED_VIDEOS = "completed_videos"
        const val COMPLETED_SEPARATOR = '\n'
    }
}
