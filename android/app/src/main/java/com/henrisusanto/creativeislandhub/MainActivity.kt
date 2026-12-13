package com.henrisusanto.creativeislandhub

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.henrisusanto.creativeislandhub.ads.AdManager
import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import com.henrisusanto.creativeislandhub.data.model.AdsConfig
import com.henrisusanto.creativeislandhub.data.repository.ThemeMode
import com.henrisusanto.creativeislandhub.ui.bookmark.BookmarkScreen
import com.henrisusanto.creativeislandhub.ui.common.rememberGalleryViewModel
import com.henrisusanto.creativeislandhub.ui.gallery.GalleryScreen
import com.henrisusanto.creativeislandhub.ui.navigation.NavRoutes
import com.henrisusanto.creativeislandhub.ui.player.PlayerScreen
import com.henrisusanto.creativeislandhub.ui.playlist.PlaylistScreen
import com.henrisusanto.creativeislandhub.ui.settings.SettingsScreen
import com.henrisusanto.creativeislandhub.ui.theme.IjazahGusBahaTheme
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as CreativeIslandHubApplication).container
        val themePreferenceStore = container.themePreferenceStore

        // UMP consent must finish before any ad request (C4).
        container.adManager.requestConsentAndInit(this) {
            container.adManager.initializeMobileAds()
            container.appOpenAdManager.loadAd()
        }

        setContent {
            val themeMode by themePreferenceStore.themeMode.collectAsStateWithLifecycle()
            val adsConfig by container.adsConfig.collectAsStateWithLifecycle()
            val showPrivacyOptions = container.adManager.privacyOptionsRequired()
            IjazahGusBahaTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavigation(
                        galleryViewModel = rememberGalleryViewModel(),
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themePreferenceStore.setThemeMode(mode)
                            AnalyticsLogger.logThemeChange(mode.name.lowercase())
                        },
                        adsConfig = adsConfig,
                        adManager = container.adManager,
                        showPrivacyOptions = showPrivacyOptions,
                        onShowPrivacyOptions = {
                            container.adManager.showPrivacyOptionsForm(this@MainActivity)
                        },
                        onScreenChanged = { route ->
                            // TD-06: app open ads only on Galeri and Favorit.
                            container.appOpenAdManager.canShowAd = {
                                route == NavRoutes.GALLERY || route == NavRoutes.BOOKMARKS
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    galleryViewModel: GalleryViewModel,
    playerContent: (@Composable (Modifier) -> Unit)? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    adsConfig: AdsConfig = AdsConfig.TEST.copy(isAdsEnabled = false),
    adManager: AdManager? = null,
    showPrivacyOptions: Boolean = false,
    onShowPrivacyOptions: () -> Unit = {},
    onScreenChanged: (String?) -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == NavRoutes.GALLERY ||
        currentRoute == NavRoutes.BOOKMARKS

    val screenName = when (currentRoute) {
        NavRoutes.GALLERY -> "gallery"
        NavRoutes.BOOKMARKS -> "bookmarks"
        NavRoutes.SETTINGS -> "settings"
        NavRoutes.PLAYLIST -> "playlist"
        NavRoutes.PLAYER -> "player"
        else -> currentRoute.orEmpty()
    }
    LaunchedEffect(screenName) {
        AnalyticsLogger.logScreenView(screenName)
        onScreenChanged(currentRoute)
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                RootNavigationBar(
                    isGallerySelected = currentRoute == NavRoutes.GALLERY,
                    onTabClick = { route -> navController.openTab(route) },
                )
            }
        },
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.GALLERY,
            modifier = Modifier.padding(paddingValues),
        ) {
            composable(NavRoutes.GALLERY) {
                GalleryScreen(
                    onGalleryClick = { galleryId ->
                        AnalyticsLogger.logSelectGallery(galleryId)
                        navController.navigate(NavRoutes.playlist(galleryId))
                    },
                    onPlayVideo = { galleryId, videoIndex ->
                        val videoId = galleryViewModel.videoIdAt(galleryId, videoIndex)
                        AnalyticsLogger.logSelectVideo(
                            galleryId = galleryId,
                            videoId = videoId.orEmpty(),
                            source = NavRoutes.SOURCE_GALLERY,
                        )
                        navController.navigate(
                            NavRoutes.player(galleryId, videoIndex),
                        )
                    },
                    viewModel = galleryViewModel,
                    onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
                    isAdsEnabled = adsConfig.isAdsEnabled,
                    nativeAdUnitId = adsConfig.nativeAdUnitId,
                    adManager = adManager,
                )
            }

            composable(NavRoutes.BOOKMARKS) {
                BookmarkScreen(
                    onVideoClick = { galleryId, videoIndex ->
                        AnalyticsLogger.logSelectVideo(
                            galleryId = galleryId,
                            videoId = galleryViewModel.videoIdAt(galleryId, videoIndex).orEmpty(),
                            source = NavRoutes.SOURCE_BOOKMARKS,
                        )
                        navController.navigate(
                            NavRoutes.player(
                                galleryId = galleryId,
                                videoIndex = videoIndex,
                                source = NavRoutes.SOURCE_BOOKMARKS,
                            ),
                        )
                    },
                    viewModel = galleryViewModel,
                    onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
                    isAdsEnabled = adsConfig.isAdsEnabled,
                    bannerAdUnitId = adsConfig.bannerAdUnitId,
                )
            }

            composable(NavRoutes.SETTINGS) {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onBack = { navController.popBackStack() },
                    showPrivacyOptions = showPrivacyOptions,
                    onShowPrivacyOptions = onShowPrivacyOptions,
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
                        AnalyticsLogger.logSelectVideo(
                            galleryId = selectedGalleryId,
                            videoId = galleryViewModel.videoIdAt(selectedGalleryId, videoIndex)
                                .orEmpty(),
                            source = "playlist",
                        )
                        navController.navigate(
                            NavRoutes.player(selectedGalleryId, videoIndex),
                        )
                    },
                    viewModel = galleryViewModel,
                    isAdsEnabled = adsConfig.isAdsEnabled,
                    bannerAdUnitId = adsConfig.bannerAdUnitId,
                )
            }

            composable(
                route = NavRoutes.PLAYER,
                arguments = listOf(
                    navArgument("galleryId") { type = NavType.StringType },
                    navArgument("videoIndex") { type = NavType.IntType },
                    navArgument(NavRoutes.ARG_SOURCE) {
                        type = NavType.StringType
                        defaultValue = NavRoutes.SOURCE_GALLERY
                    },
                ),
            ) { backStackEntry ->
                val galleryId = Uri.decode(
                    backStackEntry.arguments?.getString("galleryId").orEmpty(),
                )
                val videoIndex = backStackEntry.arguments?.getInt("videoIndex") ?: 0
                val source = backStackEntry.arguments
                    ?.getString(NavRoutes.ARG_SOURCE)
                    ?: NavRoutes.SOURCE_GALLERY
                PlayerScreen(
                    galleryId = galleryId,
                    videoIndex = videoIndex,
                    fromBookmarks = source == NavRoutes.SOURCE_BOOKMARKS,
                    onBack = {
                        // Back from Favorit returns to Favorit. Back from the
                        // playlist returns to that playlist. A player opened
                        // directly from the gallery always lands on the video
                        // list of that gallery first.
                        if (source == NavRoutes.SOURCE_BOOKMARKS) {
                            navController.popBackStack()
                        } else if (
                            !NavRoutes.navigateBackToPlaylist(navController, galleryId)
                        ) {
                            navController.popBackStack()
                        }
                    },
                    galleryViewModel = galleryViewModel,
                    playerContent = playerContent,
                )
            }
        }
    }
}

@Composable
private fun RootNavigationBar(
    isGallerySelected: Boolean,
    onTabClick: (route: String) -> Unit,
) {
    NavigationBar {
        NavigationBarItem(
            selected = isGallerySelected,
            onClick = { onTabClick(NavRoutes.GALLERY) },
            icon = {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                )
            },
            label = { Text(text = stringResource(R.string.galleries_title)) },
            modifier = Modifier.testTag("nav_tab_gallery"),
        )
        NavigationBarItem(
            selected = !isGallerySelected,
            onClick = { onTabClick(NavRoutes.BOOKMARKS) },
            icon = {
                Icon(
                    imageVector = if (isGallerySelected) {
                        Icons.Outlined.BookmarkBorder
                    } else {
                        Icons.Filled.Bookmark
                    },
                    contentDescription = null,
                )
            },
            label = { Text(text = stringResource(R.string.bookmarks_title)) },
            modifier = Modifier.testTag("nav_tab_bookmarks"),
        )
    }
}

/**
 * Opens [route] as a tab root: the detail pages of the current tab are removed
 * from the back stack, so Back never continues an earlier tab's stack.
 */
private fun NavController.openTab(route: String) {
    navigate(route) {
        popUpTo(NavRoutes.GALLERY) { inclusive = false }
        launchSingleTop = true
    }
}
