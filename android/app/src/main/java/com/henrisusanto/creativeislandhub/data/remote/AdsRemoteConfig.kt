package com.henrisusanto.creativeislandhub.data.remote

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.henrisusanto.creativeislandhub.BuildConfig
import com.henrisusanto.creativeislandhub.data.model.AdsConfig
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Fetches the ad configuration from Firebase Remote Config (TD-01).
 *
 * Any failure returns the local default ([AdsConfig.active]) so the app keeps
 * working without a network or without a published Remote Config template.
 */
class AdsRemoteConfig(
    private val remoteConfig: FirebaseRemoteConfig = FirebaseRemoteConfig.getInstance(),
    private val fallback: AdsConfig = AdsConfig.active(),
) {

    fun configure() {
        try {
            val settings = FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(
                    if (BuildConfig.DEBUG) 0L else FETCH_INTERVAL_SECONDS,
                )
                .build()
            remoteConfig.setConfigSettingsAsync(settings)
            remoteConfig.setDefaultsAsync(KEY_LIST.associateWith { "" })
        } catch (e: RuntimeException) {
            Log.w(TAG, "Remote Config settings failed: ${e.message}")
        }
    }

    /** Last fetched values, or the fallback when nothing was fetched yet. */
    fun cached(): AdsConfig = readValues()

    /** Fetches and activates new values. Never throws. */
    suspend fun fetch(): AdsConfig = withContext(Dispatchers.IO) {
        try {
            remoteConfig.fetchAndActivate().awaitResult()
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config fetch failed, using defaults: ${e.message}")
        }
        readValues()
    }

    private fun readValues(): AdsConfig {
        val values = try {
            KEY_LIST.associateWith { key -> remoteConfig.getString(key) }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Remote Config read failed: ${e.message}")
            return fallback
        }
        return AdsConfig.merge(values, fallback)
    }

    private companion object {
        const val TAG = "AdsRemoteConfig"
        const val FETCH_INTERVAL_SECONDS = 3600L
        val KEY_LIST = listOf(
            "isAdsEnabled",
            "appOpenAdUnitId",
            "bannerAdUnitId",
            "interstitialAdUnitId",
            "rewardedAdUnitId",
            "nativeAdUnitId",
        )
    }
}

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (task.isSuccessful) {
                continuation.resume(
                    task.result ?: throw IllegalStateException("Remote Config returned no result"),
                )
            } else {
                continuation.resumeWithException(
                    task.exception ?: IllegalStateException("Remote Config task failed"),
                )
            }
        }
        continuation.invokeOnCancellation { /* Task cannot be cancelled. */ }
    }
