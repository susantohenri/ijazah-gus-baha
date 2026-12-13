package com.henrisusanto.creativeislandhub.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.ump.UserMessagingPlatform
import java.util.Date

/**
 * App open ads with a 2 hour frequency cap (TD-27) and a 4 hour ad expiry.
 *
 * [canShowAd] gates the impression to the screens allowed by TD-06, and ads are
 * never requested before consent (C6).
 */
class AppOpenAdManager(
    private val application: Application,
) : Application.ActivityLifecycleCallbacks {

    private var appOpenAd: AppOpenAd? = null
    private var isLoadingAd = false
    private var isShowingAd = false

    private var loadTime = 0L
    private var lastShowTime = 0L
    private var startedActivityCount = 0

    var adUnitId: String? = null
    var isAdsEnabled: Boolean = false

    /** Set by the UI layer: only Gallery and Favorit may show the ad. */
    var canShowAd: () -> Boolean = { false }

    init {
        application.registerActivityLifecycleCallbacks(this)
    }

    fun loadAd() {
        val unitId = adUnitId
        if (!isAdsEnabled || unitId.isNullOrBlank()) return
        if (isLoadingAd || isAdAvailable()) return
        if (!canRequestAds()) {
            Log.d(TAG, "App open not loaded: consent missing.")
            return
        }

        isLoadingAd = true
        try {
            AppOpenAd.load(
                application,
                unitId,
                AdRequest.Builder().build(),
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        appOpenAd = ad
                        isLoadingAd = false
                        loadTime = Date().time
                        ad.setOnPaidEventListener { value ->
                            Log.d(TAG, "App open paid: ${value.valueMicros} ${value.currencyCode}")
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.d(TAG, "App open failed: ${error.code} ${error.message}")
                        appOpenAd = null
                        isLoadingAd = false
                    }
                },
            )
        } catch (e: RuntimeException) {
            Log.w(TAG, "App open load threw: ${e.message}")
            isLoadingAd = false
        }
    }

    fun showAdIfAvailable(activity: Activity) {
        if (isShowingAd) return
        if (!isAdsEnabled || adUnitId.isNullOrBlank()) return
        if (!canShowAd()) {
            Log.d(TAG, "App open skipped: current screen does not allow ads.")
            return
        }
        if (!isFrequencyCapSatisfied()) return
        if (!isAdAvailable()) {
            loadAd()
            return
        }

        val ad = appOpenAd ?: return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingAd = false
                lastShowTime = Date().time
                loadAd()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "App open show failed: ${error.message}")
                appOpenAd = null
                isShowingAd = false
                loadAd()
            }

            override fun onAdShowedFullScreenContent() {
                isShowingAd = true
            }
        }

        isShowingAd = true
        try {
            ad.show(activity)
        } catch (e: RuntimeException) {
            Log.w(TAG, "App open show threw: ${e.message}")
            isShowingAd = false
        }
    }

    private fun canRequestAds(): Boolean = try {
        UserMessagingPlatform.getConsentInformation(application).canRequestAds()
    } catch (e: RuntimeException) {
        false
    }

    private fun isAdAvailable(): Boolean =
        appOpenAd != null && Date().time - loadTime < AD_TIMEOUT_MS

    private fun isFrequencyCapSatisfied(): Boolean {
        if (lastShowTime == 0L) return true
        val elapsed = Date().time - lastShowTime
        val satisfied = elapsed >= FREQUENCY_CAP_MS
        if (!satisfied) {
            Log.d(TAG, "App open capped: ${(FREQUENCY_CAP_MS - elapsed) / 1000}s left.")
        }
        return satisfied
    }

    override fun onActivityStarted(activity: Activity) {
        startedActivityCount++
        if (startedActivityCount == 1 && !activity.isChangingConfigurations) {
            showAdIfAvailable(activity)
        }
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivityCount--
    }

    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}

    private companion object {
        const val TAG = "AppOpenAdManager"
        const val FREQUENCY_CAP_MS = 2 * 60 * 60 * 1000L
        const val AD_TIMEOUT_MS = 4 * 60 * 60 * 1000L
    }
}
