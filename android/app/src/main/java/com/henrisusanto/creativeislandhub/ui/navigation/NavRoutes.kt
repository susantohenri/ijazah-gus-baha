package com.henrisusanto.creativeislandhub.ui.navigation

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

object NavRoutes {
    const val GALLERY = "gallery"
    const val PLAYLIST = "playlist/{galleryId}"
    const val PLAYER = "player/{galleryId}/{videoIndex}"

    fun playlist(galleryId: String): String = "playlist/${Uri.encode(galleryId)}"

    fun player(galleryId: String, videoIndex: Int): String =
        "player/${Uri.encode(galleryId)}/$videoIndex"

    /**
     * Navigates from the player back to the video list (playlist) of [galleryId].
     *
     * If the playlist of this gallery is already on the back stack (the usual
     * gallery -> playlist -> player flow) it pops back to that instance. If the
     * player was reached directly from the gallery screen (first open / last
     * watched), it replaces the player with a fresh playlist entry so the back
     * stack becomes gallery -> playlist. Returns `false` when there is nothing
     * sensible to pop to - callers should then fall back to a plain pop.
     */
    fun navigateBackToPlaylist(navController: NavController, galleryId: String): Boolean {
        val playlistRoute = playlist(galleryId)
        val hasPlaylistInStack = navController.currentBackStack.value.any { entry ->
            val route = entry.destination.route ?: return@any false
            route == PLAYLIST &&
                Uri.decode(entry.arguments?.getString("galleryId").orEmpty()) == galleryId
        }
        if (hasPlaylistInStack) {
            return navController.popBackStack(playlistRoute, inclusive = false)
        }
        val startDestination = navController.graph.findStartDestination().route
        if (startDestination != null &&
            navController.currentBackStack.value.size > 1
        ) {
            navController.navigate(playlistRoute) {
                popUpTo(startDestination) { inclusive = false }
                launchSingleTop = true
            }
            return true
        }
        return false
    }
}