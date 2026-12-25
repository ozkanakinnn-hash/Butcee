package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.AppPreferences
import com.example.data.KissaStore
import com.example.data.PrayerLog
import com.example.data.PrayerTable
import com.example.data.UsageStats
import com.google.android.play.core.review.ReviewManagerFactory
import java.util.Calendar

/**
 * Google Play'in uygulama içi puan penceresi. Google'ın kuralları: önünde "beğendin mi / 5 yıldız ver" diye soru sorulmaz,
 * düğmeye bağlanmaz (kota dolunca pencere hiç açılmaz); pencerenin gösterilip gösterilmeyeceğine Google karar verir.
 * Bu yüzden yalnız iyi bir anın ardından, seyrek istenir. Ayarlar'daki "Bizi puanla" doğrudan mağaza sayfasını açar.
 */
object ReviewPrompt {
  private const val FILE = "review_prompt"
  private const val MIN_DAY = 3
  private const val GAP_MS = 60L * 86_400_000L
  private const val PRAYER_GUARD_MS = 10 * 60_000L

  internal fun shouldAsk(dayNumber: Int, runOfDays: Int, storiesRead: Int, prayerStreak: Int, sinceLastMs: Long, nearPrayer: Boolean): Boolean =
    dayNumber >= MIN_DAY && sinceLastMs >= GAP_MS && !nearPrayer && (runOfDays >= 3 || storiesRead >= 5 || prayerStreak >= 3)

  /** Bir vaktin 10 dakika öncesi ve sonrasında kullanıcı meşgul edilmez. */
  private fun nearPrayer(c: Context, now: Calendar = Calendar.getInstance()): Boolean {
    val times = runCatching { PrayerTable.day(c, AppPreferences(c), now) }.getOrNull()?.times ?: return false
    return times.any { t ->
      val (h, m) = t.split(":").map { it.toIntOrNull() ?: return@any false }
      val at = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0) }.timeInMillis
      kotlin.math.abs(now.timeInMillis - at) < PRAYER_GUARD_MS
    }
  }

  fun maybeAsk(activity: Activity) {
    val sp = activity.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    val now = System.currentTimeMillis()
    val last = sp.getLong("asked_at", 0L)
    if (!shouldAsk(UsageStats.dayNumber(activity), UsageStats.runOfDays(activity), KissaStore.readCount(activity), PrayerLog.streak(activity),
        if (last == 0L) Long.MAX_VALUE else now - last, nearPrayer(activity))) return
    runCatching {
      val manager = ReviewManagerFactory.create(activity)
      manager.requestReviewFlow().addOnSuccessListener { info ->
        if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
        sp.edit().putLong("asked_at", System.currentTimeMillis()).apply()
        runCatching { manager.launchReviewFlow(activity, info) }
      }
    }
  }

  fun openStorePage(c: Context) {
    fun go(u: String) = runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!go("market://details?id=${c.packageName}")) go(storeUrl(c))
  }

  fun storeUrl(c: Context) = "https://play.google.com/store/apps/details?id=${c.packageName}"
}
