package com.example.util

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reklam onayı (Google UMP — GDPR/KVKK) ve AdMob başlatma.
 * - Onay formu gerekiyorsa gösterilir; reklam ancak izin alınabildiğinde yüklenir.
 * - MobileAds ana iş parçacığını bloklamasın diye arka planda başlatılır.
 * - Dini içerikli uygulama: reklam içerik sınırı "PG" (alkol/kumar gibi yetişkin içerikleri sınırlar;
 *   ayrıca AdMob panelinden hassas kategoriler engellenmelidir).
 */
object AdsConsent {
  private val started = AtomicBoolean(false)
  private val _canShowAds = MutableStateFlow(false)
  val canShowAds: StateFlow<Boolean> = _canShowAds

  /** Ayarlar > "Reklam durumu" için tanı bilgisi (yalnızca cihazda, hiçbir yere gönderilmez). */
  data class Diag(
    val consentStatus: String = "bilinmiyor",
    val consentError: String? = null,
    val canRequest: Boolean = false,
    val sdkStarted: Boolean = false,
    val requests: Int = 0,
    val loaded: Int = 0,
    val lastError: String? = null,
    val lastEventAt: Long = 0L
  )
  private val _diag = MutableStateFlow(Diag())
  val diag: StateFlow<Diag> = _diag
  private fun upd(f: (Diag) -> Diag) { _diag.value = f(_diag.value).copy(lastEventAt = System.currentTimeMillis()) }

  fun onAdRequested() = upd { it.copy(requests = it.requests + 1) }
  fun onAdLoaded() = upd { it.copy(loaded = it.loaded + 1, lastError = null) }
  fun onAdFailed(code: Int, message: String) = upd { it.copy(lastError = "$code: $message") }

  private fun statusName(ci: ConsentInformation): String = when (ci.consentStatus) {
    ConsentInformation.ConsentStatus.NOT_REQUIRED -> "gerekli değil"
    ConsentInformation.ConsentStatus.OBTAINED -> "alındı"
    ConsentInformation.ConsentStatus.REQUIRED -> "gerekli (bekliyor)"
    else -> "bilinmiyor"
  }
  private fun refresh(ci: ConsentInformation, error: String? = _diag.value.consentError) =
    upd { it.copy(consentStatus = statusName(ci), canRequest = ci.canRequestAds(), consentError = error) }

  private fun info(context: Context): ConsentInformation = UserMessagingPlatform.getConsentInformation(context)

  const val START_DELAY_MS = 5000L
  /** İlk kurulum oturumunda (tanıtım henüz bitmemiş) reklam sistemi başlatılmaz. */
  fun startsThisSession(onboardedBefore: Boolean): Boolean = onboardedBefore

  /** Sıralı: önce onay, sonra AdMob (ikisi aynı anda WebView başlatmasın). Çevrimdışıysa önceki oturumun izni geçerlidir. */
  fun gather(activity: Activity) {
    if (!WebViewSafety.supported(activity)) { upd { it.copy(lastError = "WebView eski: reklam başlatılmadı") }; return }
    val params = ConsentRequestParameters.Builder().build()
    val ci = info(activity)
    try {
      ci.requestConsentInfoUpdate(
        activity, params,
        {
          refresh(ci, null)
          UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
            refresh(ci, formError?.let { "form ${it.errorCode}: ${it.message}" })
            if (ci.canRequestAds()) startAds(activity)
          }
        },
        { e ->
          refresh(ci, "${e.errorCode}: ${e.message}")
          if (ci.canRequestAds()) startAds(activity)
        }
      )
    } catch (e: Exception) { refresh(ci, e.message) }
    refresh(ci)
  }

  private fun startAds(context: Context) {
    if (!started.compareAndSet(false, true)) return
    val app = context.applicationContext
    Thread {
      try {
        MobileAds.setRequestConfiguration(
          RequestConfiguration.Builder()
            .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
            .build()
        )
        MobileAds.initialize(app) {
          upd { d -> d.copy(sdkStarted = true) }
          _canShowAds.value = true
        }
      } catch (e: Exception) { upd { it.copy(lastError = "başlatma: ${e.message}") } }
    }.start()
  }

  /** Ayarlar'daki "Reklam gizlilik seçenekleri" düğmesi gerekli mi? */
  fun privacyOptionsRequired(context: Context): Boolean =
    try {
      WebViewSafety.supported(context) && info(context).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    } catch (_: Exception) { false }

  fun showPrivacyOptions(activity: Activity) {
    try { UserMessagingPlatform.showPrivacyOptionsForm(activity) { } } catch (_: Exception) { }
  }

  val bannerUnitId: String get() = AdFlags.current.bannerUnit

  /** Test kimliği mi (Google örnek yayıncısı)? */
  val isTestUnit: Boolean get() = bannerUnitId.startsWith("ca-app-pub-3940256099942544")

  /** Kullanıcıya gösterilecek metin; kimliğin yalnız son kısmı görünür. */
  fun diagText(): String {
    val d = _diag.value
    fun yn(b: Boolean) = if (b) "evet" else "hayır"
    val time = if (d.lastEventAt == 0L) "-" else java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(d.lastEventAt))
    return buildString {
      appendLine("Sürüm: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
      appendLine("Reklam birimi: …${bannerUnitId.takeLast(10)}${if (isTestUnit) " (TEST)" else ""}")
      appendLine("Onay durumu: ${d.consentStatus}")
      d.consentError?.let { appendLine("Onay hatası: $it") }
      appendLine("Reklam istenebilir: ${yn(d.canRequest)}")
      appendLine("SDK başlatıldı: ${yn(d.sdkStarted)}")
      appendLine("Premium: ${yn(com.example.billing.PremiumManager.isPremium.value)}")
      val f = AdFlags.current
      appendLine("Açık türler: " + listOfNotNull("banner".takeIf { f.banner }, "geçiş".takeIf { f.interstitial }, "yerel".takeIf { f.native }, "açılış".takeIf { f.appOpen }).joinToString().ifEmpty { "-" } + if (f.fromRemote) " (uzaktan)" else " (varsayılan)")
      appendLine("İstek / yüklenen: ${d.requests} / ${d.loaded}")
      appendLine("Son hata: ${d.lastError ?: "-"}")
      append("Son olay: $time")
    }
  }
}
