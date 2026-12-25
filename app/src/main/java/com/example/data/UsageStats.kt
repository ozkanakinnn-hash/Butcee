package com.example.data

import android.content.Context

/** Uygulamanın kaç gündür kullanıldığı (yalnız telefonda durur). İlk hafta kartları ve puan isteği buna bakar. */
object UsageStats {
  private const val FILE = "usage_stats"
  private fun sp(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

  /** Ana ekran her öne geldiğinde çağrılır. [existingUser]: bu sürümden önce de kullanan kişi, ilk hafta kartlarını görmez. */
  fun touch(c: Context, existingUser: Boolean, today: String = DayKey.today()) {
    val p = sp(c)
    val last = p.getString("last", null)
    if (last == today) return
    p.edit().apply {
      if (last == null) putString("first", if (existingUser) DayKey.addDays(today, -30) else today)
      putInt("run", if (last != null && DayKey.addDays(last, 1) == today) p.getInt("run", 1) + 1 else 1)
      putString("last", today)
    }.apply()
  }

  /** İlk gün 0. */
  fun dayNumber(c: Context, today: String = DayKey.today()): Int {
    val first = sp(c).getString("first", null) ?: return 0
    return Math.round((DayKey.parse(today).timeInMillis - DayKey.parse(first).timeInMillis) / 86_400_000.0).toInt().coerceAtLeast(0)
  }

  /** Üst üste kaç gündür açılıyor (bugün dahil). */
  fun runOfDays(c: Context): Int = sp(c).getInt("run", 0)

  fun isDismissed(c: Context, card: String) = sp(c).getBoolean("kart_$card", false)
  fun dismiss(c: Context, card: String) = sp(c).edit().putBoolean("kart_$card", true).apply()
}
