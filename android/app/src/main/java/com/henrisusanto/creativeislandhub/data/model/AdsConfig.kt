package com.henrisusanto.creativeislandhub.data.model

import com.henrisusanto.creativeislandhub.BuildConfig

/**
 * Ad configuration coming from Firebase Remote Config.
 *
 * [DEFAULT] holds the production AdMob unit IDs. [TEST] holds Google's sample
 * unit IDs and is used for every debug build (TD-03, TD-22).
 */
data class AdsConfig(
    val appOpenAdUnitId: String? = null,
    val bannerAdUnitId: String? = null,
    val interstitialAdUnitId: String? = null,
    val rewardedAdUnitId: String? = null,
    val nativeAdUnitId: String? = null,
    val isAdsEnabled: Boolean = false,
) {

    companion object {

        val DEFAULT = AdsConfig(
            appOpenAdUnitId = "ca-app-pub-3360913653749022/7252831641",
            bannerAdUnitId = "ca-app-pub-3360913653749022/1199307619",
            interstitialAdUnitId = "ca-app-pub-3360913653749022/8071089297",
            rewardedAdUnitId = "ca-app-pub-3360913653749022/3278549739",
            nativeAdUnitId = "ca-app-pub-3360913653749022/2747444572",
            isAdsEnabled = true,
        )

        val TEST = AdsConfig(
            appOpenAdUnitId = "ca-app-pub-3940256099942544/9257395921",
            bannerAdUnitId = "ca-app-pub-3940256099942544/6300978111",
            interstitialAdUnitId = null,
            rewardedAdUnitId = null,
            nativeAdUnitId = "ca-app-pub-3940256099942544/2247696110",
            isAdsEnabled = true,
        )

        /** The only place that decides between test and production IDs. */
        fun active(): AdsConfig = if (BuildConfig.DEBUG) TEST else DEFAULT

        /**
         * Applies Remote Config values on top of [fallback]. Missing or blank
         * entries keep the fallback value, so a failed fetch never disables ads
         * or sends an empty unit ID.
         */
        fun merge(values: Map<String, String?>, fallback: AdsConfig): AdsConfig {
            fun pick(key: String, current: String?): String? =
                values[key]?.trim()?.takeIf { it.isNotEmpty() } ?: current

            val enabled = values["isAdsEnabled"]
                ?.trim()
                ?.let { it.equals("true", ignoreCase = true) || it == "1" }
                ?: fallback.isAdsEnabled

            return AdsConfig(
                appOpenAdUnitId = pick("appOpenAdUnitId", fallback.appOpenAdUnitId),
                bannerAdUnitId = pick("bannerAdUnitId", fallback.bannerAdUnitId),
                interstitialAdUnitId = pick("interstitialAdUnitId", fallback.interstitialAdUnitId),
                rewardedAdUnitId = pick("rewardedAdUnitId", fallback.rewardedAdUnitId),
                nativeAdUnitId = pick("nativeAdUnitId", fallback.nativeAdUnitId),
                isAdsEnabled = enabled,
            )
        }
    }
}
