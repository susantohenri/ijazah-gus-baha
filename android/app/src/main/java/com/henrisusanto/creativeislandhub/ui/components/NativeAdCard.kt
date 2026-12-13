package com.henrisusanto.creativeislandhub.ui.components

import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.ads.AdManager

/**
 * Native ad card shown between gallery cards (TD-24, TD-25).
 *
 * Nothing is rendered until an ad is loaded, so a failed load leaves no hole in
 * the list. The ad is destroyed when the item leaves the composition.
 */
@Composable
fun NativeAdCard(
    adUnitId: String,
    adManager: AdManager,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }

    LaunchedEffect(adUnitId) {
        adManager.loadNativeAd(
            adUnitId = adUnitId,
            onLoaded = { ad -> nativeAd = ad },
            onFailed = { nativeAd = null },
        )
    }

    DisposableEffect(Unit) {
        onDispose { nativeAd?.destroy() }
    }

    val ad = nativeAd ?: return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_ad_card")
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                val view = LayoutInflater.from(ctx)
                    .inflate(R.layout.item_native_ad, null)
                val nativeAdView = view as NativeAdView
                nativeAdView.headlineView = view.findViewById(R.id.ad_headline)
                nativeAdView.bodyView = view.findViewById(R.id.ad_body)
                nativeAdView.callToActionView = view.findViewById(R.id.ad_call_to_action)
                nativeAdView.mediaView = view.findViewById<MediaView>(R.id.ad_media)
                nativeAdView.iconView = view.findViewById(R.id.ad_app_icon)
                nativeAdView.advertiserView = view.findViewById(R.id.ad_advertiser)
                bind(nativeAdView, ad)
                nativeAdView
            },
            update = { nativeAdView -> bind(nativeAdView, ad) },
        )
    }
}

private fun bind(nativeAdView: NativeAdView, nativeAd: NativeAd) {
    (nativeAdView.headlineView as? TextView)?.text = nativeAd.headline

    nativeAdView.bodyView?.visibility = if (nativeAd.body == null) {
        View.GONE
    } else {
        (nativeAdView.bodyView as? TextView)?.text = nativeAd.body
        View.VISIBLE
    }

    nativeAdView.callToActionView?.visibility = if (nativeAd.callToAction == null) {
        View.GONE
    } else {
        (nativeAdView.callToActionView as? Button)?.text = nativeAd.callToAction
        View.VISIBLE
    }

    if (nativeAd.icon == null) {
        nativeAdView.iconView?.visibility = View.GONE
    } else {
        (nativeAdView.iconView as? ImageView)?.setImageDrawable(nativeAd.icon?.drawable)
        nativeAdView.iconView?.visibility = View.VISIBLE
    }

    nativeAdView.mediaView?.visibility =
        if (nativeAd.mediaContent != null) View.VISIBLE else View.GONE

    if (nativeAd.advertiser == null) {
        nativeAdView.advertiserView?.visibility = View.GONE
    } else {
        (nativeAdView.advertiserView as? TextView)?.text = nativeAd.advertiser
        nativeAdView.advertiserView?.visibility = View.VISIBLE
    }

    nativeAdView.setNativeAd(nativeAd)
}
