package com.example.data

import android.content.Context
import com.example.util.PrayerCalc
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Bir günün vakitleri için TEK kaynak: ekran, bildirimler ve widget'lar aynı yerden okur; böylece
 * ekranda görünen saat ile bildirimin geldiği saat ayrılamaz.
 * Sıra: resmî ilçe tablosu → aylık takvim (koordinat / diğer yöntemler) → koordinata göre hesap (yaklaşık).
 */
object PrayerTable {
  enum class Source { OFFICIAL, CALENDAR, ESTIMATE }
  /** [times]: imsak, güneş, öğle, ikindi, akşam, yatsı ("HH:mm"). */
  data class DayTimes(val times: List<String>, val source: Source)

  private const val DAYS_AHEAD = 7
  private const val RETRY_MS = 3 * 60 * 60_000L

  fun dateText(day: Calendar): String = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(day.time)

  private fun usesOfficial(p: AppPreferences) = p.calcMethod == PrayerRepository.DIYANET_METHOD && !p.useCoordinates

  /** Ağ kullanmaz. Konum seçilmemişse ya da hiçbir kaynak yoksa null. */
  fun day(context: Context, p: AppPreferences, day: Calendar): DayTimes? {
    if (p.province.isBlank()) return null
    val ds = dateText(day)
    if (usesOfficial(p)) DiyanetSource.cachedDay(context, p.country, p.province, p.district, ds)?.let {
      return DayTimes(listOf(it.imsak, it.gunes, it.ogle, it.ikindi, it.aksam, it.yatsi), Source.OFFICIAL)
    }
    AladhanSource.cachedDay(context, p, ds)?.takeIf { it.size == 6 }?.let { return DayTimes(it, Source.CALENDAR) }
    // Yerel hesap yalnız Diyanet açılarını bilir; başka yöntem seçiliyse yanlış saat göstermektense null
    if (p.calcMethod != PrayerRepository.DIYANET_METHOD) return null
    val c = AladhanSource.coordinates(p) ?: return null
    val turkey = DiyanetSource.norm(p.country) in setOf("turkiye", "turkey")
    return DayTimes(PrayerCalc.times(c.first, c.second, day, if (turkey) 3.0 else null), Source.ESTIMATE)
  }

  /** Önümüzdeki hafta kesin tabloyla kapsanmıyorsa yenileme gerekir. */
  fun needsRefresh(context: Context, p: AppPreferences): Boolean {
    if (p.province.isBlank()) return false
    val last = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, DAYS_AHEAD) }
    return listOf(Calendar.getInstance(), last).any { d ->
      if (usesOfficial(p)) DiyanetSource.cachedDay(context, p.country, p.province, p.district, dateText(d)) == null
      else AladhanSource.cachedDay(context, p, dateText(d)) == null
    }
  }

  private fun placeKey(p: AppPreferences) = "${p.calcMethod}|${p.useCoordinates}|${p.country}|${p.province}|${p.district}"

  /**
   * Gerekiyorsa tabloyu indirir. AĞ: arka planda çağır. Aynı yer için başarısız deneme en çok 3 saatte bir
   * yinelenir ([force]: kullanıcı uygulamayı açtı, hemen dene).
   */
  @Synchronized
  fun refreshIfNeeded(context: Context, p: AppPreferences, force: Boolean = false): Boolean {
    if (!needsRefresh(context, p)) return false
    val sp = context.getSharedPreferences("prayer_table_state", Context.MODE_PRIVATE)
    val k = placeKey(p); val now = System.currentTimeMillis()
    if (!force && sp.getString("place", null) == k && now - sp.getLong("at", 0L) in 0 until RETRY_MS) return false
    sp.edit().putString("place", k).putLong("at", now).apply()
    val official = usesOfficial(p) && runCatching { DiyanetSource.refresh(context, p.country, p.province, p.district) }.getOrDefault(false)
    // Resmî listede olmayan yer ya da servise ulaşılamadı: aylık takvim
    val calendar = if (official && !needsRefresh(context, p)) false
      else if (AladhanSource.cachedDay(context, p, dateText(Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 2) })) != null && usesOfficial(p)) false
      else runCatching { AladhanSource.refresh(context, p) }.getOrDefault(false)
    return official || calendar
  }
}
