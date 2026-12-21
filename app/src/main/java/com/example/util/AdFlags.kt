package com.example.util

import com.example.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Reklam türlerini yeni sürüm yüklemeden açıp kapatmak için Firebase Remote Config anahtarları.
 * Firebase konsolu → Remote Config'te aynı adlı parametreler eklenirse uygulama bir sonraki
 * açılışta (en geç 1 saat içinde) yeni değeri alır. Parametre yoksa aşağıdaki varsayılanlar geçerlidir.
 *
 *  ads_banner_enabled              (bool, varsayılan true)
 *  ads_interstitial_enabled        (bool, varsayılan false)
 *  ads_native_enabled              (bool, varsayılan false)
 *  ads_app_open_enabled            (bool, varsayılan false)
 *  ads_interstitial_interval_sec   (sayı, varsayılan 240)  iki geçiş reklamı arasındaki en kısa süre
 *  ads_app_open_interval_sec       (sayı, varsayılan 3600) iki açılış reklamı arasındaki en kısa süre
 *  ads_banner_unit / ads_interstitial_unit / ads_native_unit / ads_app_open_unit
 *                                  (metin, boş) reklam birimi kimliğini sürüm yüklemeden değiştirmek için
 */
object AdFlags {
  data class Flags(
    val banner: Boolean = true,
    val interstitial: Boolean = false,
    val native: Boolean = false,
    val appOpen: Boolean = false,
    val interstitialIntervalSec: Long = 240,
    val appOpenIntervalSec: Long = 3600,
    val bannerUnit: String = BuildConfig.ADMOB_BANNER_ID,
    val interstitialUnit: String = BuildConfig.ADMOB_INTERSTITIAL_ID,
    val nativeUnit: String = BuildConfig.ADMOB_NATIVE_ID,
    val appOpenUnit: String = BuildConfig.ADMOB_APP_OPEN_ID,
    val fromRemote: Boolean = false
  )

  private val _flags = MutableStateFlow(Flags())
  val flags: StateFlow<Flags> = _flags
  val current: Flags get() = _flags.value

  private val defaults = mapOf<String, Any>(
    "ads_banner_enabled" to true,
    "ads_interstitial_enabled" to false,
    "ads_native_enabled" to false,
    "ads_app_open_enabled" to false,
    "ads_interstitial_interval_sec" to 240L,
    "ads_app_open_interval_sec" to 3600L,
    "ads_banner_unit" to "",
    "ads_interstitial_unit" to "",
    "ads_native_unit" to "",
    "ads_app_open_unit" to "",
    // Kur'an Dinle / Kâbe Canlı: true = uygulama içi oynatıcı, false = kapak kartı + YouTube uygulaması (uzaktan anahtar)
    "video_in_app" to true
  )

  /** Yalnız bu yayıncının ya da Google test yayıncısının kimlikleri kabul edilir. */
  private fun unit(v: String, fallback: String): String {
    val s = v.trim()
    val pub = fallback.substringBefore('/').substringBefore('~')
    return if (s.startsWith("$pub/") && s.length in 30..60) s else fallback
  }

  fun init() {
    try {
      val rc = FirebaseRemoteConfig.getInstance()
      rc.setConfigSettingsAsync(remoteConfigSettings { minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 60 else 3600 })
      rc.setDefaultsAsync(defaults)
      apply(rc, false)
      rc.fetchAndActivate().addOnCompleteListener { task -> apply(rc, task.isSuccessful) }
    } catch (_: Exception) { }
  }

  private fun apply(rc: FirebaseRemoteConfig, remote: Boolean) {
    try {
      _flags.value = Flags(
        banner = rc.getBoolean("ads_banner_enabled"),
        interstitial = rc.getBoolean("ads_interstitial_enabled"),
        native = rc.getBoolean("ads_native_enabled"),
        appOpen = rc.getBoolean("ads_app_open_enabled"),
        interstitialIntervalSec = rc.getLong("ads_interstitial_interval_sec").coerceAtLeast(60),
        appOpenIntervalSec = rc.getLong("ads_app_open_interval_sec").coerceAtLeast(600),
        bannerUnit = unit(rc.getString("ads_banner_unit"), BuildConfig.ADMOB_BANNER_ID),
        interstitialUnit = unit(rc.getString("ads_interstitial_unit"), BuildConfig.ADMOB_INTERSTITIAL_ID),
        nativeUnit = unit(rc.getString("ads_native_unit"), BuildConfig.ADMOB_NATIVE_ID),
        appOpenUnit = unit(rc.getString("ads_app_open_unit"), BuildConfig.ADMOB_APP_OPEN_ID),
        fromRemote = remote || _flags.value.fromRemote
      )
    } catch (_: Exception) { }
  }
}
