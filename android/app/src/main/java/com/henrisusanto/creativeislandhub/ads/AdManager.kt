package com.henrisusanto.creativeislandhub.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentForm
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.henrisusanto.creativeislandhub.BuildConfig

/**
 * Consent (UMP) and ad loading helpers (TD-13).
 *
 * Only the features used by this release are implemented: native ads, banner
 * ads (own composable) and app open ads (own manager). Rewarded and
 * interstitial code is intentionally absent (TD-05).
 */
class AdManager(context: Context) {

    private val appContext = context.applicationContext
    private var initStarted = false
    private var mobileAdsInitialized = false
    private val pendingInitCallbacks = mutableListOf<() -> Unit>()

    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(appContext)

    fun canRequestAds(): Boolean = try {
        consentInformation.canRequestAds()
    } catch (e: RuntimeException) {
        Log.w(TAG, "canRequestAds failed: ${e.message}")
        false
    }

    /**
     * Requests consent info, shows the UMP form when required and initializes
     * the Mobile Ads SDK only when ads may be requested (C4).
     *
     * [onReady] always runs, also on error, so the UI never waits forever.
     */
    fun requestConsentAndInit(activity: Activity, onReady: () -> Unit) {
        val params = try {
            ConsentRequestParameters.Builder()
                .apply {
                    if (BuildConfig.DEBUG) {
                        // Google's sample debug geography: EEA, so the form shows in tests.
                        setConsentDebugSettings(
                            ConsentDebugSettings.Builder(activity)
                                .setDebugGeography(
                                    ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA,
                                )
                                .build(),
                        )
                    }
                }
                .build()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Consent params failed: ${e.message}")
            onReady()
            return
        }

        try {
            consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                        if (error != null) {
                            Log.w(TAG, "Consent form error: ${error.errorCode} ${error.message}")
                        }
                        if (consentInformation.canRequestAds()) initializeMobileAds()
                        onReady()
                    }
                },
                { error ->
                    Log.w(TAG, "Consent request error: ${error.errorCode} ${error.message}")
                    if (consentInformation.canRequestAds()) initializeMobileAds()
                    onReady()
                },
            )
        } catch (e: RuntimeException) {
            Log.w(TAG, "Consent request threw: ${e.message}")
            if (consentInformation.canRequestAds()) initializeMobileAds()
            onReady()
        }

        // Consent may already be stored from an earlier run.
        if (consentInformation.canRequestAds()) initializeMobileAds()
    }

    /**
     * Initializes the SDK once. [onReady] runs after initialization completes,
     * so ad loads never race the SDK start-up (avoids "Internal error" 0).
     */
    fun initializeMobileAds(onReady: (() -> Unit)? = null) {
        if (mobileAdsInitialized) {
            onReady?.invoke()
            return
        }
        onReady?.let { pendingInitCallbacks += it }
        if (initStarted) return
        initStarted = true
        try {
            MobileAds.initialize(appContext) { status ->
                Log.d(TAG, "Mobile Ads initialized: ${status.adapterStatusMap.size} adapters")
                mobileAdsInitialized = true
                val callbacks = pendingInitCallbacks.toList()
                pendingInitCallbacks.clear()
                callbacks.forEach { it() }
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Mobile Ads init failed: ${e.message}")
            pendingInitCallbacks.clear()
        }
    }

    /** True when UMP requires a way to change consent (TD-14). */
    fun privacyOptionsRequired(): Boolean = try {
        consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    } catch (e: RuntimeException) {
        Log.w(TAG, "privacyOptionsRequired failed: ${e.message}")
        false
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                if (formError != null) {
                    Log.w(TAG, "Privacy options form error: ${formError.message}")
                }
                onDismissed()
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Privacy options form threw: ${e.message}")
            onDismissed()
        }
    }

    fun loadNativeAd(
        adUnitId: String,
        onLoaded: (NativeAd) -> Unit,
        onFailed: ((LoadAdError) -> Unit)? = null,
    ) {
        if (adUnitId.isBlank() || !canRequestAds()) return
        initializeMobileAds {
            loadNativeAdNow(adUnitId, onLoaded, onFailed)
        }
    }

    private fun loadNativeAdNow(
        adUnitId: String,
        onLoaded: (NativeAd) -> Unit,
        onFailed: ((LoadAdError) -> Unit)?,
    ) {
        try {
            AdLoader.Builder(appContext, adUnitId)
                .forNativeAd { ad ->
                    // Revenue is reported by AdMob auto-collection (TD-08);
                    // this listener only helps local debugging.
                    ad.setOnPaidEventListener { value ->
                        Log.d(TAG, "Native paid: ${value.valueMicros} ${value.currencyCode}")
                    }
                    onLoaded(ad)
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.d(TAG, "Native failed: ${error.code} ${error.message}")
                        onFailed?.invoke(error)
                    }
                })
                .build()
                .loadAd(AdRequest.Builder().build())
        } catch (e: RuntimeException) {
            Log.w(TAG, "Native load threw: ${e.message}")
        }
    }

    private companion object {
        const val TAG = "AdManager"
    }
}
