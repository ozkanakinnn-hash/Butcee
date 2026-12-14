package com.example.ui.components

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.util.AdsConsent
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Banner reklam. Uyarlanabilir (anchored adaptive) boyut kullanır; yüklenemezse
 * 30 sn, 60 sn, 2 dk, 4 dk aralıklarla en çok 4 kez yeniden dener. Alan, reklam gelene
 * kadar yer kaplamaz (boş kutu görünmez).
 */
@Composable
fun AdBannerComponent(
  modifier: Modifier = Modifier
) {
  // Reklam yalnızca kullanıcı onayı (UMP) alınıp SDK başlatıldıktan sonra yüklenir
  val canShowAds by AdsConsent.canShowAds.collectAsState()
  // Premium (reklamsız) üyelerde reklam gösterilmez
  val isPremium by com.example.billing.PremiumManager.isPremium.collectAsState()
  val flags by com.example.util.AdFlags.flags.collectAsState()
  if (!canShowAds || isPremium || !flags.banner) return

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .testTag("admob_banner_component"),
    contentAlignment = Alignment.Center
  ) {
    val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
    androidx.compose.runtime.key(flags.bannerUnit) { AndroidView(
      modifier = Modifier.fillMaxWidth(),
      factory = { context ->
        val handler = Handler(Looper.getMainLooper())
        AdView(context).apply {
          layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
          setAdSize(
            try { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp) }
            catch (_: Exception) { AdSize.BANNER }
          )
          adUnitId = flags.bannerUnit
          var attempt = 0
          val load = object : Runnable {
            override fun run() {
              try {
                AdsConsent.onAdRequested()
                loadAd(AdRequest.Builder().build())
              } catch (e: Exception) {
                AdsConsent.onAdFailed(-1, e.message ?: "istisna")
              }
            }
          }
          adListener = object : AdListener() {
            override fun onAdLoaded() { attempt = 0; AdsConsent.onAdLoaded() }
            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
              android.util.Log.w("AdMob", "Ad failed to load: ${loadAdError.code} ${loadAdError.message}")
              AdsConsent.onAdFailed(loadAdError.code, loadAdError.message)
              if (attempt < 4) {
                val delay = 30_000L shl attempt
                attempt++
                handler.postDelayed(load, delay)
              }
            }
          }
          tag = handler
          load.run()
        }
      },
      // Ekrandan çıkınca bekleyen denemeleri iptal et, görünümü serbest bırak
      onRelease = {
        (it.tag as? Handler)?.removeCallbacksAndMessages(null)
        it.destroy()
      }
    ) }
  }
}
