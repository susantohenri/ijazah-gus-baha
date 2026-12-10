package com.henrisusanto.creativeislandhub.ui.navigation

import android.net.Uri

object NavRoutes {
    const val GALLERY = "gallery"
    const val PLAYLIST = "playlist/{galleryId}"
    const val PLAYER = "player/{galleryId}/{videoIndex}"

    fun playlist(galleryId: String): String = "playlist/${Uri.encode(galleryId)}"

    fun player(galleryId: String, videoIndex: Int): String =
        "player/${Uri.encode(galleryId)}/$videoIndex"
}