package com.example.util

import com.google.firebase.remoteconfig.FirebaseRemoteConfig

/**
 * Kur'an dinleme listesi ve Kâbe canlı yayını — yeni sürüm yüklemeden Firebase konsolu → Remote Config'ten değiştirilebilir:
 *
 *  quran_playlist_id   (metin) YouTube oynatma listesi kimliği (list=… kısmı) ya da tam linki
 *  kabe_live_video_id  (metin) Canlı yayının video kimliği (youtube.com/live/… kısmı) ya da tam linki
 *  video_in_app        (boolean) true: uygulama içi oynatıcı; false: kapak kartı + YouTube uygulaması.
 *                      Oynatıcı bir cihaz/YouTube değişikliğinde bozulursa güncelleme beklemeden false yapılır.
 *
 * Boş ya da geçersiz değerde aşağıdaki varsayılanlar kullanılır. Değerler AdFlags.init() ile aynı fetch'te gelir.
 */
object VideoLinks {
  const val DEFAULT_PLAYLIST = "PL20NShNnMarP3AyR_GF8xuLYemBJyxSEP"
  const val DEFAULT_KABE = "IsJTAdC3-Jw"

  private val playlistRe = Regex("^[A-Za-z0-9_-]{13,64}$")
  private val videoRe = Regex("^[A-Za-z0-9_-]{11}$")

  /** Linkten ya da düz kimlikten oynatma listesi kimliğini çıkarır. */
  fun parsePlaylist(v: String?): String? {
    val s = v?.trim().orEmpty()
    val id = Regex("[?&]list=([A-Za-z0-9_-]+)").find(s)?.groupValues?.get(1) ?: s
    return id.takeIf { playlistRe.matches(it) }
  }

  /** watch?v=, youtu.be/, /live/, /embed/ linklerinden ya da düz kimlikten video kimliğini çıkarır. */
  fun parseVideo(v: String?): String? {
    val s = v?.trim().orEmpty()
    val id = Regex("(?:[?&]v=|youtu\\.be/|/live/|/embed/|/shorts/)([A-Za-z0-9_-]{11})").find(s)?.groupValues?.get(1) ?: s
    return id.takeIf { videoRe.matches(it) }
  }

  private fun rc(key: String): String? = try { FirebaseRemoteConfig.getInstance().getString(key) } catch (_: Exception) { null }

  val playlistId: String get() = parsePlaylist(rc("quran_playlist_id")) ?: DEFAULT_PLAYLIST

  /** Yayın kapanırsa sırayla denenecek kimlikler; uzaktan "kimlik1, kimlik2" biçiminde verilebilir. En az bir tane döner. */
  val kabeVideoIds: List<String> get() = parseVideos(rc("kabe_live_video_id"))
  internal fun parseVideos(v: String?): List<String> = (v.orEmpty().split(',', ' ', '\n').mapNotNull { parseVideo(it) } + DEFAULT_KABE).distinct()

  /** Uzaktan anahtar; değer henüz yoksa (STATIC) uygulama içi oynatıcı. */
  val inAppPlayer: Boolean get() = try {
    val v = FirebaseRemoteConfig.getInstance().getValue("video_in_app")
    if (v.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) true else v.asBoolean()
  } catch (_: Exception) { true }
}
