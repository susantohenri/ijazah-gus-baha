package com.henrisusanto.creativeislandhub.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.henrisusanto.creativeislandhub.BuildConfig

/**
 * Single entry point for Firebase Analytics and Crashlytics (TD-11).
 *
 * Every call is guarded: analytics must never crash the app. Ad revenue is
 * reported by AdMob auto-collection, so no ad events are logged here (TD-08).
 */
object AnalyticsLogger {

    private const val TAG = "AnalyticsLogger"

    private var analytics: FirebaseAnalytics? = null
    private var crashlytics: FirebaseCrashlytics? = null

    @Volatile
    private var lastScreen: String? = null

    fun initialize(context: Context) {
        try {
            val appContext = context.applicationContext
            val instance = FirebaseAnalytics.getInstance(appContext)
            instance.setAnalyticsCollectionEnabled(true)
            instance.setDefaultEventParameters(
                Bundle().apply { putString(PARAM_APP_VERSION, BuildConfig.VERSION_NAME) },
            )
            analytics = instance

            val crash = FirebaseCrashlytics.getInstance()
            crash.setCrashlyticsCollectionEnabled(true)
            crash.setCustomKey(KEY_APP_VERSION, BuildConfig.VERSION_NAME)
            crashlytics = crash
        } catch (e: Exception) {
            Log.w(TAG, "Analytics initialization failed: ${e.message}")
        }
    }

    /** Logs `screen_view` once per screen change (TD-09). */
    fun logScreenView(screenName: String) {
        if (screenName.isBlank() || screenName == lastScreen) return
        try {
            analytics?.logEvent(
                FirebaseAnalytics.Event.SCREEN_VIEW,
                Bundle().apply {
                    putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
                    putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
                },
            )
            lastScreen = screenName
            crashlytics?.setCustomKey(KEY_LAST_SCREEN, screenName)
        } catch (e: Exception) {
            Log.w(TAG, "screen_view failed: ${e.message}")
        }
    }

    fun logSelectGallery(galleryId: String) {
        logEvent("select_gallery") {
            Bundle().apply { putString("gallery_id", galleryId) }
        }
    }

    fun logSelectVideo(galleryId: String, videoId: String, source: String) {
        logEvent("select_video") {
            Bundle().apply {
                putString("gallery_id", galleryId)
                putString("video_id", videoId)
                putString("source", source)
            }
        }
    }

    fun logVideoState(event: String, galleryId: String, videoId: String) {
        logEvent(event) {
            Bundle().apply {
                putString("gallery_id", galleryId)
                putString("video_id", videoId)
            }
        }
    }

    fun logVideoError(galleryId: String, videoId: String, errorCode: Int) {
        logEvent("video_error") {
            Bundle().apply {
                putString("gallery_id", galleryId)
                putString("video_id", videoId)
                putInt("error_code", errorCode)
            }
        }
    }

    fun logBookmark(action: String, galleryId: String, videoId: String) {
        logEvent(action) {
            Bundle().apply {
                putString("gallery_id", galleryId)
                putString("video_id", videoId)
            }
        }
    }

    /** Only the query length is logged, never the text (TD-10). */
    fun logSearch(queryLength: Int) {
        logEvent("search") {
            Bundle().apply { putInt("query_length", queryLength) }
        }
    }

    fun logThemeChange(mode: String) {
        try {
            analytics?.setUserProperty("theme_mode", mode)
        } catch (e: Exception) {
            Log.w(TAG, "theme_mode property failed: ${e.message}")
        }
        logEvent("theme_change") {
            Bundle().apply { putString("mode", mode) }
        }
    }

    /** Crashlytics non-fatal with a sanitized message (TD-18). */
    fun recordNonFatal(kind: String, message: String?) {
        try {
            crashlytics?.recordException(
                IllegalStateException("$kind: ${message?.take(200)}"),
            )
        } catch (e: Exception) {
            Log.w(TAG, "recordNonFatal failed: ${e.message}")
        }
    }

    /**
     * Builds the parameters inside the guard, so a platform stub (unit tests)
     * cannot throw before the try block.
     */
    private inline fun logEvent(name: String, params: () -> Bundle) {
        try {
            analytics?.logEvent(name, params())
        } catch (e: Exception) {
            Log.w(TAG, "$name failed: ${e.message}")
        }
    }

    private const val PARAM_APP_VERSION = "app_version"
    private const val KEY_APP_VERSION = "app_version"
    private const val KEY_LAST_SCREEN = "last_screen"
}
