package com.henrisusanto.creativeislandhub.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsConfigTest {

    @Test
    fun mergeKeepsFallbackWhenRemoteConfigIsEmpty() {
        val fallback = AdsConfig.DEFAULT

        val result = AdsConfig.merge(emptyMap(), fallback)

        assertEquals(fallback, result)
    }

    @Test
    fun mergeAppliesRemoteValues() {
        val fallback = AdsConfig.TEST

        val result = AdsConfig.merge(
            mapOf(
                "isAdsEnabled" to "false",
                "nativeAdUnitId" to "remote-native",
                "bannerAdUnitId" to "  ",
            ),
            fallback,
        )

        assertFalse(result.isAdsEnabled)
        assertEquals("remote-native", result.nativeAdUnitId)
        assertEquals(fallback.bannerAdUnitId, result.bannerAdUnitId)
    }

    @Test
    fun mergeParsesBooleanText() {
        assertTrue(AdsConfig.merge(mapOf("isAdsEnabled" to "TRUE"), AdsConfig.TEST).isAdsEnabled)
        assertFalse(AdsConfig.merge(mapOf("isAdsEnabled" to "0"), AdsConfig.TEST).isAdsEnabled)
    }

    @Test
    fun testAndProductionIdsAreDifferent() {
        assertEquals(
            "ca-app-pub-3940256099942544/2247696110",
            AdsConfig.TEST.nativeAdUnitId,
        )
        assertEquals(
            "ca-app-pub-3360913653749022/2747444572",
            AdsConfig.DEFAULT.nativeAdUnitId,
        )
        // Unit tests run as a debug build, so the test IDs are active.
        assertEquals(AdsConfig.TEST.nativeAdUnitId, AdsConfig.active().nativeAdUnitId)
    }
}
