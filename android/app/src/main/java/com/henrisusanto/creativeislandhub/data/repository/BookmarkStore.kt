package com.henrisusanto.creativeislandhub.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * A video the user marked as favorite (Favorit).
 *
 * Only the reference is stored: [galleryId] plus the sanitized YouTube video id.
 * Title, thumbnail and duration always come from the latest catalog.
 */
@Serializable
data class BookmarkedVideo(
    val galleryId: String,
    val videoId: String,
    val addedAtMillis: Long = 0L,
)

/** Persistent list of favorite videos, newest first. */
interface BookmarkStore {
    val bookmarks: StateFlow<List<BookmarkedVideo>>

    fun isBookmarked(galleryId: String, videoId: String): Boolean

    /** Adds [video] when it is not stored yet, removes it otherwise. */
    fun toggle(video: BookmarkedVideo)
}

/**
 * JSON codec for the stored bookmark list.
 *
 * Kept free of Android types so it can be unit tested without a device.
 */
object BookmarkCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun encode(bookmarks: List<BookmarkedVideo>): String = json.encodeToString(bookmarks)

    /** Decodes [raw]; corrupt or unreadable data becomes an empty list. */
    fun decode(raw: String?): List<BookmarkedVideo> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<BookmarkedVideo>>(raw)
        }.getOrDefault(emptyList())
            .filter { it.galleryId.isNotBlank() && it.videoId.isNotBlank() }
            .distinctBy { it.galleryId to it.videoId }
            .sortedByDescending { it.addedAtMillis }
    }
}

/**
 * Stores bookmarks in app-private [android.content.SharedPreferences].
 *
 * Writes are best-effort and must never break the UI.
 */
class SharedPreferencesBookmarkStore(context: Context) : BookmarkStore {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    private val _bookmarks = MutableStateFlow(BookmarkCodec.decode(readRaw()))
    override val bookmarks: StateFlow<List<BookmarkedVideo>> = _bookmarks.asStateFlow()

    override fun isBookmarked(galleryId: String, videoId: String): Boolean =
        _bookmarks.value.any { it.galleryId == galleryId && it.videoId == videoId }

    override fun toggle(video: BookmarkedVideo) {
        if (video.galleryId.isBlank() || video.videoId.isBlank()) return
        val current = _bookmarks.value
        val existing = current.firstOrNull {
            it.galleryId == video.galleryId && it.videoId == video.videoId
        }
        val updated = if (existing != null) {
            current - existing
        } else {
            (listOf(video) + current).sortedByDescending { it.addedAtMillis }
        }
        _bookmarks.value = updated
        write(updated)
    }

    private fun readRaw(): String? = runCatching {
        preferences.getString(KEY_BOOKMARKS, null)
    }.getOrNull()

    private fun write(bookmarks: List<BookmarkedVideo>) {
        runCatching {
            preferences.edit()
                .putString(KEY_BOOKMARKS, BookmarkCodec.encode(bookmarks))
                .apply()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "bookmarked_videos"
        const val KEY_BOOKMARKS = "bookmarks"
    }
}
