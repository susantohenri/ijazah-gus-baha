package com.henrisusanto.creativeislandhub

import android.app.Application
import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CreativeIslandHubApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AnalyticsLogger.initialize(this)

        container = AppContainer(
            application = this,
            contentUrl = BuildConfig.CONTENT_URL,
        )

        container.adsRemoteConfig.configure()
        applicationScope.launch {
            container.refreshAdsConfig()
            // Consent is requested by MainActivity; ads load only after that.
            if (container.adManager.canRequestAds()) {
                container.adManager.initializeMobileAds {
                    container.appOpenAdManager.loadAd()
                }
            } else {
                container.appOpenAdManager.loadAd()
            }
        }
    }
}
