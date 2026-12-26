package com.arsh.keepby.ads

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.View
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.arsh.keepby.ui.components.screenEdges
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

/** Cap for inline list banners so a tall creative can't swamp the feed. */
private const val INLINE_MAX_HEIGHT_DP = 120


@Composable
fun AdaptiveBannerSlot(
    adUnitId: String,
    placement: String,
    canRequestAds: Boolean,
    controlClearance: Dp,
    modifier: Modifier = Modifier,
) {
    if (!canRequestAds || LocalInspectionMode.current) return
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val width = maxWidth.value.toInt()
        if (width < 300) return@BoxWithConstraints
        val edges = screenEdges()
        val top = with(LocalDensity.current) { edges.calculateTopPadding().toPx() }
        val bottom = with(LocalDensity.current) { (edges.calculateBottomPadding() + controlClearance).toPx() }
        val context = LocalContext.current
        val view = remember(context, adUnitId, width, placement) { AdView(context) }
        // Keep one view while scrolling. Its reserved space never shifts under a finger.
        var readyToLoad by remember(view) { mutableStateOf(false) }
        var failed by remember(view) { mutableStateOf(false) }
        DisposableEffect(view) {
            onDispose { view.destroy() }
        }
        LaunchedEffect(view, readyToLoad) {
            if (!readyToLoad) return@LaunchedEffect
            try {
                val size = AdSize.getInlineAdaptiveBannerAdSize(width, INLINE_MAX_HEIGHT_DP)
                view.loadAd(
                    BannerAdRequest.Builder(adUnitId, size).build(),
                    object : AdLoadCallback<BannerAd> {
                        override fun onAdLoaded(ad: BannerAd) {
                            ad.adEventCallback = object : BannerAdEventCallback {
                                override fun onAdImpression() = PlacementReport.impression(context, placement)
                                override fun onAdPaid(value: AdValue) = PlacementReport.paid(context, placement, value)
                            }
                            failed = false
                        }
                        override fun onAdFailedToLoad(adError: LoadAdError) { failed = true }
                    },
                )
            } catch (_: IllegalStateException) {
                failed = true
            }
        }
        if (!failed) {
            androidx.compose.runtime.key(view) {
                AndroidView(
                    factory = { view.apply { visibility = View.INVISIBLE } },
                    modifier = Modifier.padding(vertical = 16.dp)
                        .height(INLINE_MAX_HEIGHT_DP.dp)
                        .onGloballyPositioned { coords ->
                            val y = coords.positionInRoot().y
                            val clear = bannerFits(y, coords.size.height, coords.findRootCoordinates().size.height, top, bottom)
                            view.visibility = if (clear) View.VISIBLE else View.INVISIBLE
                            if (clear) readyToLoad = true
                        }.wrapContentSize(),
                )
            }
        }
    }
}

internal fun bannerFits(y: Float, height: Int, viewport: Int, top: Float, bottom: Float): Boolean =
    y >= top && y + height <= viewport - bottom
