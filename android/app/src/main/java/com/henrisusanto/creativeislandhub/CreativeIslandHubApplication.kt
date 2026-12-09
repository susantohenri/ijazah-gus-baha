package com.henrisusanto.creativeislandhub

import android.app.Application

class CreativeIslandHubApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(contentUrl = BuildConfig.CONTENT_URL)
    }
}
