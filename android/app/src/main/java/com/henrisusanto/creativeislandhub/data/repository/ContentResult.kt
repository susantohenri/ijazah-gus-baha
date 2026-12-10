package com.henrisusanto.creativeislandhub.data.repository

import com.henrisusanto.creativeislandhub.data.model.GalleryResponse

/** Errors the data layer reports to the UI. */
sealed interface ContentError {
    /** The request failed or the server returned an error code. */
    data class Network(val cause: Throwable) : ContentError

    /** The body is not valid catalog JSON. */
    data class Parse(val cause: Throwable) : ContentError

    /** The catalog parsed, but no usable gallery remains. */
    data object Empty : ContentError

    /** The file is newer than this app supports. */
    data class UnsupportedVersion(val version: Int) : ContentError
}

sealed interface ContentResult {
    /**
     * @property isFromCache true when the network failed and the last saved payload was used.
     */
    data class Success(
        val content: GalleryResponse,
        val isFromCache: Boolean = false,
    ) : ContentResult

    data class Failure(val error: ContentError) : ContentResult
}
