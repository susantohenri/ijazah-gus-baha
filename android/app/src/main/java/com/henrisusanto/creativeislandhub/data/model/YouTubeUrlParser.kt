package com.henrisusanto.creativeislandhub.data.model

import java.net.URI

/**
 * Reads a YouTube video id from common URL forms:
 * `watch?v=`, `youtu.be/`, `embed/`, `shorts/`, `live/`, `v/`, and a bare id.
 */
object YouTubeUrlParser {

    private val ID_PATTERN = Regex("^[A-Za-z0-9_-]{11}$")
    private val PATH_PREFIXES = setOf("embed", "shorts", "live", "v")

    fun isValidId(candidate: String): Boolean = ID_PATTERN.matches(candidate)

    fun parseId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (isValidId(trimmed)) return trimmed

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }

        val candidate = when (host) {
            "youtu.be" -> segments.firstOrNull()
            "youtube.com", "youtube-nocookie.com" -> queryParameter(uri, "v")
                ?: segments.zipWithNext().firstOrNull { it.first in PATH_PREFIXES }?.second
                ?: segments.firstOrNull()
            else -> null
        }

        return candidate?.takeIf { isValidId(it) }
    }

    private fun queryParameter(uri: URI, name: String): String? =
        uri.rawQuery
            ?.split('&')
            ?.map { it.split('=', limit = 2) }
            ?.firstOrNull { it.size == 2 && it[0] == name }
            ?.get(1)
            ?.takeIf { it.isNotBlank() }
}
