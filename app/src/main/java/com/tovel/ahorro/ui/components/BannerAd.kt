package com.tovel.ahorro.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/** Banner adaptativo anclado. Solo se muestra en Inicio y solo sin Pro. */
@Composable
fun AdaptiveBanner(adUnitId: String, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return
    BoxWithConstraints(modifier.fillMaxWidth().testTag("banner_ad")) {
        val context = LocalContext.current
        val width = maxWidth.value.toInt().coerceAtLeast(320)
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
        val adView = remember(adUnitId, width) {
            AdView(context).apply {
                setAdSize(size)
                setAdUnitId(adUnitId)
                loadAd(AdRequest.Builder().build())
            }
        }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth().height(size.height.dp))
    }
}
