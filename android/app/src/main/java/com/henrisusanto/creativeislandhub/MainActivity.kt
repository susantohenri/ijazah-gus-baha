package com.henrisusanto.creativeislandhub

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.ui.gallery.GalleryScreen
import com.henrisusanto.creativeislandhub.ui.navigation.NavRoutes
import com.henrisusanto.creativeislandhub.ui.player.PlayerScreen
import com.henrisusanto.creativeislandhub.ui.playlist.PlaylistScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IjazahGusBahaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val navController = rememberNavController()
                    val galleryViewModel = rememberGalleryViewModel()

                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.GALLERY,
                    ) {
                        composable(NavRoutes.GALLERY) {
                            GalleryScreen(
                                onGalleryClick = { galleryId ->
                                    navController.navigate(NavRoutes.playlist(galleryId))
                                },
                                onPlayVideo = { galleryId, videoIndex ->
                                    navController.navigate(
                                        NavRoutes.player(galleryId, videoIndex),
                                    )
                                },
                                viewModel = galleryViewModel,
                            )
                        }

                        composable(
                            route = NavRoutes.PLAYLIST,
                            arguments = listOf(
                                navArgument("galleryId") { type = NavType.StringType },
                            ),
                        ) { backStackEntry ->
                            val galleryId = Uri.decode(
                                backStackEntry.arguments?.getString("galleryId").orEmpty(),
                            )
                            PlaylistScreen(
                                galleryId = galleryId,
                                onBack = { navController.popBackStack() },
                                onVideoClick = { selectedGalleryId, videoIndex ->
                                    navController.navigate(
                                        NavRoutes.player(selectedGalleryId, videoIndex),
                                    )
                                },
                                viewModel = galleryViewModel,
                            )
                        }

                        composable(
                            route = NavRoutes.PLAYER,
                            arguments = listOf(
                                navArgument("galleryId") { type = NavType.StringType },
                                navArgument("videoIndex") { type = NavType.IntType },
                            ),
                        ) { backStackEntry ->
                            val galleryId = Uri.decode(
                                backStackEntry.arguments?.getString("galleryId").orEmpty(),
                            )
                            val videoIndex = backStackEntry.arguments?.getInt("videoIndex") ?: 0
                            PlayerScreen(
                                galleryId = galleryId,
                                videoIndex = videoIndex,
                                onBack = {
                                    // Back from the player always lands on the video
                                    // list (playlist), not the gallery list - even when
                                    // the player was opened directly from the gallery.
                                    if (!NavRoutes.navigateBackToPlaylist(
                                            navController,
                                            galleryId,
                                        )
                                    ) {
                                        navController.popBackStack()
                                    }
                                },
                                galleryViewModel = galleryViewModel,
                            )
                        }
                    }
                }
            }
        }
    }
}
