package com.example.util

import android.app.Activity
import android.content.Context
import com.example.billing.PremiumManager
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Geçiş (interstitial) ve uygulama açılışı (app open) reklamları.
 * Kurallar (kullanıcıyı rahatsız etmemek ve AdMob politikasına uymak için):
 *  - Remote Config ile kapalıysa hiç yüklenmez (varsayılan kapalı).
 *  - Premium üyelerde gösterilmez; onay (UMP) yoksa yüklenmez.
 *  - Geçiş reklamı yalnızca bir alt ekrandan ÇIKARKEN, oturumun ilk 2 dakikasından sonra ve
 *    en az `interstitialIntervalSec` arayla gösterilir. Bir işlemin ortasında (sayım, okuma) asla.
 *  - Açılış reklamı soğuk açılışta gösterilmez; uygulama en az 30 sn arka planda kaldıktan
 *    sonra dönüşte ve en az `appOpenIntervalSec` arayla gösterilir. 4 saatten eski reklam atılır.
 *  - Uygulamayı yeni yükleyen, ilk 3 gün tam ekran reklam görmez (alt bant reklamlar sürer).
 *  - Aynı anda yalnızca bir tam ekran reklam.
 */
object FullScreenAds {
  private val sessionStart = System.currentTimeMillis()
  private var showing = false

  private var interstitial: InterstitialAd? = null
  private var interstitialLoading = false
  private var lastInterstitialAt = 0L

  private var appOpen: AppOpenAd? = null
  private var appOpenLoadedAt = 0L
  private var appOpenLoading = false
  private var lastAppOpenAt = 0L
  private var backgroundAt = 0L

  private fun allowed(): Boolean =
    AdsConsent.canShowAds.value && !PremiumManager.isPremium.value

  internal fun newcomer(dayNumber: Int) = dayNumber < 3
  private fun newcomer(c: Context) = newcomer(com.example.data.UsageStats.dayNumber(c))

  // ---------- Geçiş reklamı ----------
  fun preloadInterstitial(context: Context) {
    val f = AdFlags.current
    if (!f.interstitial || !allowed() || interstitial != null || interstitialLoading || newcomer(context)) return
    interstitialLoading = true
    AdsConsent.onAdRequested()
    InterstitialAd.load(context.applicationContext, f.interstitialUnit, AdRequest.Builder().build(),
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad; interstitialLoading = false; AdsConsent.onAdLoaded() }
        override fun onAdFailedToLoad(e: LoadAdError) { interstitialLoading = false; AdsConsent.onAdFailed(e.code, "geçiş: ${e.message}") }
      })
  }

  /** Alt ekrandan ana ekrana dönüşte çağrılır; koşullar uygunsa gösterir. */
  fun onLeftSubScreen(activity: Activity) {
    val f = AdFlags.current
    if (!f.interstitial || !allowed() || showing || newcomer(activity)) return
    val now = System.currentTimeMillis()
    if (now - sessionStart < 120_000L) { preloadInterstitial(activity); return }
    if (now - lastInterstitialAt < f.interstitialIntervalSec * 1000L) return
    val ad = interstitial ?: run { preloadInterstitial(activity); return }
    interstitial = null
    ad.fullScreenContentCallback = callback(activity) { lastInterstitialAt = System.currentTimeMillis(); preloadInterstitial(activity) }
    showing = true
    try { ad.show(activity) } catch (_: Exception) { showing = false }
  }

  // ---------- Uygulama açılışı ----------
  private fun preloadAppOpen(context: Context) {
    val f = AdFlags.current
    if (!f.appOpen || !allowed() || appOpenLoading || newcomer(context)) return
    if (appOpen != null && System.currentTimeMillis() - appOpenLoadedAt < 4 * 3600_000L) return
    appOpenLoading = true
    AdsConsent.onAdRequested()
    AppOpenAd.load(context.applicationContext, f.appOpenUnit, AdRequest.Builder().build(),
      object : AppOpenAd.AppOpenAdLoadCallback() {
        override fun onAdLoaded(ad: AppOpenAd) { appOpen = ad; appOpenLoadedAt = System.currentTimeMillis(); appOpenLoading = false; AdsConsent.onAdLoaded() }
        override fun onAdFailedToLoad(e: LoadAdError) { appOpenLoading = false; AdsConsent.onAdFailed(e.code, "açılış: ${e.message}") }
      })
  }

  fun onActivityStop() { if (!showing) backgroundAt = System.currentTimeMillis() }

  fun onActivityStart(activity: Activity) {
    val f = AdFlags.current
    val bg = backgroundAt
    backgroundAt = 0L
    if (!f.appOpen || !allowed() || showing || newcomer(activity)) return
    val now = System.currentTimeMillis()
    val ad = appOpen
    val fresh = ad != null && now - appOpenLoadedAt < 4 * 3600_000L
    if (bg > 0 && now - bg >= 30_000L && now - lastAppOpenAt >= f.appOpenIntervalSec * 1000L && fresh) {
      appOpen = null
      ad!!.fullScreenContentCallback = callback(activity) { lastAppOpenAt = System.currentTimeMillis(); preloadAppOpen(activity) }
      showing = true
      try { ad.show(activity) } catch (_: Exception) { showing = false }
    } else {
      preloadAppOpen(activity)
    }
  }

  private fun callback(activity: Activity, onDone: () -> Unit) = object : FullScreenContentCallback() {
    override fun onAdDismissedFullScreenContent() { showing = false; onDone() }
    override fun onAdFailedToShowFullScreenContent(e: AdError) { showing = false; AdsConsent.onAdFailed(e.code, "gösterim: ${e.message}"); onDone() }
  }
}
