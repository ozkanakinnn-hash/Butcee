package com.example.data

import android.content.Context

/**
 * Vakit Yoldaşı: en çok işaretlenmeyen vakti bulur ve istenirse o vakit çıkmadan bir kez hatırlatır.
 * Yalnız "Kıldım" kayıtlarına bakar; hiç işaret konmamış gün takip edilmemiş sayılır, kaçırılmış sayılmaz. Her şey telefonda kalır.
 */
object VakitYoldasi {
  data class Suggestion(val vakit: FarzVakit, val missed: Int, val days: Int)

  private const val WINDOW = 14
  private const val MIN_DAYS = 5

  internal fun suggest(log: Map<String, Set<Int>>, enabled: Set<FarzVakit>, today: String): Suggestion? {
    val from = DayKey.addDays(today, -WINDOW)
    val days = log.filter { it.key >= from && it.key < today && it.value.isNotEmpty() }.values
    if (days.size < MIN_DAYS) return null
    return FarzVakit.entries.filter { it !in enabled }
      .map { v -> Suggestion(v, days.count { v.ordinal !in it }, days.size) }
      .filter { it.missed >= 3 && it.missed * 10 >= it.days * 4 }
      .maxByOrNull { it.missed }
  }

  /** Ana sayfada gösterilecek öneri; "Şimdi değil" denince iki hafta susar. */
  fun suggestion(c: Context, p: AppPreferences, today: String = DayKey.today()): Suggestion? =
    if (today < p.companionQuietUntil) null else suggest(PrayerLog.all(c), p.companionVakits, today)

  fun setEnabled(p: AppPreferences, v: FarzVakit, on: Boolean, today: String = DayKey.today()) {
    p.companionVakits = if (on) p.companionVakits + v else p.companionVakits - v
    if (on) p.setCompanionSince(v, today)
  }

  fun snooze(p: AppPreferences, today: String = DayKey.today()) { p.companionQuietUntil = DayKey.addDays(today, WINDOW) }

  /** Son 7 tamamlanmış günde kaç kez kılındı ve yoldaş açılmadan önceki 7 günde kaçtı (henüz bir hafta dolmadıysa null). */
  fun progress(c: Context, p: AppPreferences, v: FarzVakit, today: String = DayKey.today()): Pair<Int, Int?> {
    val log = PrayerLog.all(c)
    fun count(endExclusive: String) = (1..7).count { v.ordinal in (log[DayKey.addDays(endExclusive, -it)] ?: emptySet()) }
    val since = p.companionSince(v)
    return count(today) to since.takeIf { it.isNotEmpty() && DayKey.addDays(it, 7) <= today }?.let { count(it) }
  }
}
