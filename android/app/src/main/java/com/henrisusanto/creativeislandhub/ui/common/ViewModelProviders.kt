package com.henrisusanto.creativeislandhub.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.henrisusanto.creativeislandhub.CreativeIslandHubApplication
import com.henrisusanto.creativeislandhub.viewmodel.GalleryViewModel

@Composable
fun rememberGalleryViewModel(): GalleryViewModel {
    val context = LocalContext.current
    val app = context.applicationContext as CreativeIslandHubApplication
    return viewModel(
        factory = GalleryViewModel.factory(
            repository = app.container.contentRepository,
            watchedVideoStore = app.container.watchedVideoStore,
            bookmarkStore = app.container.bookmarkStore,
        ),
    )
}