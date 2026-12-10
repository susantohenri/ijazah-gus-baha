package com.henrisusanto.creativeislandhub.data.model

import kotlinx.serialization.Serializable

/**
 * One YouTube video inside a gallery.
 *
 * [id] is the YouTube video id (11 characters). If the URL holds a different id,
 * [ContentRepository] replaces [id] with the id from [youtubeUrl].
 */
@Serializable
data class Video(
    val id: String,
    val title: String,
    val youtubeUrl: String,
    val durationSeconds: Int? = null,
) {
    val thumbnailUrl: String
        get() = "https://i.ytimg.com/vi/${youtubeVideoId ?: id}/hqdefault.jpg"

    val youtubeVideoId: String?
        get() = YouTubeUrlParser.parseId(youtubeUrl)
            ?: id.trim().takeIf { YouTubeUrlParser.isValidId(it) }
}
