package com.henrisusanto.creativeislandhub.data.model

import kotlinx.serialization.Serializable

/**
 * A named collection of videos.
 *
 * [id] is a stable slug. It must not change when the title changes.
 */
@Serializable
data class Gallery(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
    val videos: List<Video> = emptyList(),
) {
    val videoCount: Int
        get() = videos.size

    /** Falls back to the first video thumbnail when [thumbnail] is missing. */
    val effectiveThumbnail: String?
        get() = thumbnail?.takeIf { it.isNotBlank() }
            ?: videos.firstOrNull()?.thumbnailUrl
}
