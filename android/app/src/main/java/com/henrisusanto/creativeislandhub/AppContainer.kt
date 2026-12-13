package com.henrisusanto.creativeislandhub

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.henrisusanto.creativeislandhub.ads.AdManager
import com.henrisusanto.creativeislandhub.ads.AppOpenAdManager
import com.henrisusanto.creativeislandhub.data.model.AdsConfig
import com.henrisusanto.creativeislandhub.data.remote.AdsRemoteConfig
import com.henrisusanto.creativeislandhub.data.remote.ContentApi
import com.henrisusanto.creativeislandhub.data.repository.BookmarkStore
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.FileContentCache
import com.henrisusanto.creativeislandhub.data.repository.SharedPreferencesBookmarkStore
import com.henrisusanto.creativeislandhub.data.repository.SharedPreferencesThemePreferenceStore
import com.henrisusanto.creativeislandhub.data.repository.SharedPreferencesWatchedVideoStore
import com.henrisusanto.creativeislandhub.data.repository.ThemePreferenceStore
import com.henrisusanto.creativeislandhub.data.repository.WatchedVideoStore
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

/**
 * Manual dependency container.
 *
 * The HTTP cache uses ETag revalidation from GitHub Raw. A separate file cache
 * keeps the last successfully parsed payload so the app can start offline with
 * stale-but-usable content.
 */
class AppContainer(
    application: Application,
    val contentUrl: String,
) {

    private val appContext = application.applicationContext

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(appContext.cacheDir, "http_cache"), HTTP_CACHE_BYTES))
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(ScalarsConverterFactory.create())
        .build()

    val contentRepository = ContentRepository(
        api = retrofit.create(ContentApi::class.java),
        contentUrl = contentUrl,
        json = json,
        cache = FileContentCache(File(appContext.filesDir, "content-cache.json")),
        networkAvailable = ::isNetworkAvailable,
    )

    val watchedVideoStore: WatchedVideoStore = SharedPreferencesWatchedVideoStore(appContext)

    val bookmarkStore: BookmarkStore = SharedPreferencesBookmarkStore(appContext)

    val themePreferenceStore: ThemePreferenceStore =
        SharedPreferencesThemePreferenceStore(appContext)

    // Ads: consent, native/banner helpers and app open ads (TD-12).
    val adManager = AdManager(appContext)

    val adsRemoteConfig = AdsRemoteConfig(fallback = AdsConfig.active())

    private val _adsConfig = MutableStateFlow(AdsConfig.active())
    val adsConfig: StateFlow<AdsConfig> = _adsConfig.asStateFlow()

    val appOpenAdManager = AppOpenAdManager(application).apply {
        adUnitId = _adsConfig.value.appOpenAdUnitId
        isAdsEnabled = _adsConfig.value.isAdsEnabled
    }

    /** Fetches Remote Config; falls back to the local defaults on failure. */
    suspend fun refreshAdsConfig() {
        val config = adsRemoteConfig.fetch()
        _adsConfig.value = config
        appOpenAdManager.adUnitId = config.appOpenAdUnitId
        appOpenAdManager.isAdsEnabled = config.isAdsEnabled
    }

    /**
     * Distinguishes a real network load from a response served out of the HTTP cache
     * while the device is offline, so the UI can show the offline banner.
     */
    private fun isNetworkAvailable(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private companion object {
        const val BASE_URL = "https://raw.githubusercontent.com/"
        const val TIMEOUT_SECONDS = 15L
        const val HTTP_CACHE_BYTES = 5L * 1024 * 1024
    }
}
