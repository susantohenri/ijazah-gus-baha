package com.henrisusanto.creativeislandhub.data.model

import kotlinx.serialization.Serializable

/** Schema version this app can read. Bump only on a breaking change. */
const val SUPPORTED_SCHEMA_VERSION = 1

/** Root object of `data.json`. */
@Serializable
data class GalleryResponse(
    val version: Int = SUPPORTED_SCHEMA_VERSION,
    val updatedAt: String? = null,
    val galleries: List<Gallery> = emptyList(),
)
