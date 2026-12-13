package com.henrisusanto.creativeislandhub.ui.gallery

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeAdSlotsTest {

    @Test
    fun noAdBelowSixGalleries() {
        assertEquals(emptySet<Int>(), nativeAdSlotIndexes(0))
        assertEquals(emptySet<Int>(), nativeAdSlotIndexes(5))
    }

    @Test
    fun oneAdAfterSecondGalleryFromSix() {
        assertEquals(setOf(2), nativeAdSlotIndexes(6))
        assertEquals(setOf(2), nativeAdSlotIndexes(7))
    }

    @Test
    fun adNeverFollowsLastGallery() {
        // 8 galleries: the second slot (index 8) would be after the last one.
        assertEquals(setOf(2), nativeAdSlotIndexes(8))
        assertEquals(setOf(2), nativeAdSlotIndexes(9))
    }

    @Test
    fun adRepeatsEverySixGalleries() {
        assertEquals(setOf(2, 8), nativeAdSlotIndexes(10))
        assertEquals(setOf(2, 8, 14), nativeAdSlotIndexes(16))
        assertEquals(setOf(2, 8, 14), nativeAdSlotIndexes(17))
    }
}
