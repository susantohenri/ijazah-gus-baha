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

/**
 * Persistent record of the last watched video so the home screen can prioritize
 * it, plus the resume position of every gallery.
 */
interface WatchedVideoStore {
    /** The last watched video across all galleries; used to sort the home screen. */
    fun read(): WatchedVideo?

    /** Resume position of [galleryId], independent of other galleries. */
    fun readForGallery(galleryId: String): WatchedVideo?

    /** Resume position of every gallery that was watched at least once. */
    fun readAllByGallery(): Map<String, WatchedVideo>

    /** Stores [video] as the global last watched video and as its gallery's resume position. */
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

    override fun readForGallery(galleryId: String): WatchedVideo? =
        readAllByGallery()[galleryId]

    override fun readAllByGallery(): Map<String, WatchedVideo> {
        val stored = preferences.getStringSet(KEY_WATCHED_BY_GALLERY, null)
            .orEmpty()
            .mapNotNull { entry ->
                val separatorIndex = entry.indexOf(ENTRY_SEPARATOR)
                if (separatorIndex <= 0) return@mapNotNull null
                val galleryId = entry.substring(0, separatorIndex)
                val videoId = entry.substring(separatorIndex + 1)
                if (videoId.isEmpty()) null else galleryId to WatchedVideo(galleryId, videoId)
            }
            .toMap()
        if (stored.isNotEmpty()) return stored
        // Migration: before per-gallery resume existed only one video was kept.
        val legacy = read() ?: return emptyMap()
        return mapOf(legacy.galleryId to legacy)
    }

    override fun write(video: WatchedVideo) {
        runCatching {
            preferences.edit()
                .putString(KEY_GALLERY_ID, video.galleryId)
                .putString(KEY_VIDEO_ID, video.videoId)
                .putStringSet(
                    KEY_WATCHED_BY_GALLERY,
                    (readAllByGallery() + (video.galleryId to video))
                        .values
                        .mapTo(mutableSetOf()) { entry ->
                            "${entry.galleryId}$ENTRY_SEPARATOR${entry.videoId}"
                        },
                )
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
        const val KEY_WATCHED_BY_GALLERY = "watched_by_gallery"
        const val COMPLETED_SEPARATOR = '\n'
        const val ENTRY_SEPARATOR = '\n'
    }
}
