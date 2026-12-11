package com.henrisusanto.creativeislandhub.ui.bookmark

import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.repository.BookmarkedVideo

/** One playable Favorit entry, resolved against the current catalog. */
data class BookmarkItem(
    val galleryId: String,
    val galleryTitle: String,
    val video: Video,
    val addedAtMillis: Long,
)

/**
 * Resolves stored bookmarks against [galleries].
 *
 * Bookmarks whose gallery or video is no longer in the catalog are skipped, but
 * they stay in storage. Order is newest saved first.
 */
fun resolveBookmarks(
    bookmarks: List<BookmarkedVideo>,
    galleries: List<Gallery>,
): List<BookmarkItem> {
    val galleriesById = galleries.associateBy { it.id }
    return bookmarks
        .distinctBy { it.galleryId to it.videoId }
        .sortedByDescending { it.addedAtMillis }
        .mapNotNull { bookmark ->
            val gallery = galleriesById[bookmark.galleryId] ?: return@mapNotNull null
            val video = gallery.videos.firstOrNull { it.id == bookmark.videoId }
                ?: return@mapNotNull null
            BookmarkItem(
                galleryId = bookmark.galleryId,
                galleryTitle = gallery.title,
                video = video,
                addedAtMillis = bookmark.addedAtMillis,
            )
        }
}

/** Position of [videoId] inside its gallery, or `-1` when it is not there. */
fun videoIndexInGallery(
    galleries: List<Gallery>,
    galleryId: String,
    videoId: String,
): Int = galleries.firstOrNull { it.id == galleryId }
    ?.videos
    ?.indexOfFirst { it.id == videoId }
    ?: -1
