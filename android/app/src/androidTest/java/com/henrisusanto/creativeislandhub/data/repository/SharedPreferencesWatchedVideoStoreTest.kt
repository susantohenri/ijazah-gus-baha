package com.henrisusanto.creativeislandhub.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Real SharedPreferences behaviour: per-gallery resume and legacy migration. */
class SharedPreferencesWatchedVideoStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPreferences() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun resumePositionIsKeptPerGallery() {
        val store = SharedPreferencesWatchedVideoStore(context)

        store.write(WatchedVideo("tauhid-sholat-ibadah", "a3"))
        store.write(WatchedVideo("rezeki-kerja-kehidupan", "b4"))

        // The global value (used for sorting) is the newest one.
        assertEquals(WatchedVideo("rezeki-kerja-kehidupan", "b4"), store.read())
        // A3 is not lost when B4 is watched.
        assertEquals(WatchedVideo("tauhid-sholat-ibadah", "a3"), store.readForGallery("tauhid-sholat-ibadah"))
        assertEquals(WatchedVideo("rezeki-kerja-kehidupan", "b4"), store.readForGallery("rezeki-kerja-kehidupan"))
        assertNull(store.readForGallery("gallery-never-watched"))
    }

    @Test
    fun perGalleryResumeSurvivesANewStoreInstance() {
        SharedPreferencesWatchedVideoStore(context).write(WatchedVideo("gallery-a", "a3"))

        val reopened = SharedPreferencesWatchedVideoStore(context)

        assertEquals(WatchedVideo("gallery-a", "a3"), reopened.readForGallery("gallery-a"))
    }

    @Test
    fun legacySingleVideoIsMigratedIntoThePerGalleryMap() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("gallery_id", "old-gallery")
            .putString("video_id", "old-video")
            .commit()

        val store = SharedPreferencesWatchedVideoStore(context)

        assertEquals(WatchedVideo("old-gallery", "old-video"), store.readForGallery("old-gallery"))
        assertEquals(
            mapOf("old-gallery" to WatchedVideo("old-gallery", "old-video")),
            store.readAllByGallery(),
        )
    }

    private companion object {
        const val PREFERENCES_NAME = "last_watched_video"
    }
}
