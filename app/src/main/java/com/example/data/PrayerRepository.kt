package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

class PrayerRepository(private val context: Context) {

  companion object {
    const val DIYANET_METHOD = 13
    /** Ayarlarda sunulan yöntemler: Aladhan kodu → ad. */
    val METHODS = listOf(
      13 to "Diyanet İşleri (Türkiye)",
      3 to "Muslim World League",
      2 to "ISNA (Kuzey Amerika)",
      4 to "Ümmü'l-Kurâ (Mekke)",
      5 to "Mısır Genel Araştırma",
      12 to "UOIF (Fransa)",
    )
  }

  /**
   * Bugünün vakitleri. Ekran ve bildirimler [PrayerTable] üzerinden aynı tabloyu okur.
   * Resmî tabloya o an ulaşılamadıysa yaklaşık değer döner ([PrayerTimes.approximate]) ama KAYDEDİLMEZ;
   * bir sonraki açılışta yeniden denenir (eskiden yaklaşık değer bütün gün kalıyordu).
   */
  suspend fun today(): PrayerTimes = withContext(Dispatchers.IO) {
    val p = AppPreferences(context)
    PrayerTable.refreshIfNeeded(context, p, force = true)
    cachedToday(p)
  }

  /** Ağ kullanmadan bugünün vakitleri (uygulama açılırken anında göstermek için). */
  fun cachedToday(p: AppPreferences = AppPreferences(context)): PrayerTimes {
    val now = Calendar.getInstance()
    val d = PrayerTable.day(context, p, now)
    val t = d?.times ?: listOf(p.lastImsak, p.lastGunes, p.lastOgle, p.lastIkindi, p.lastAksam, p.lastYatsi)
    return PrayerTimes(t[0], t[1], t[2], t[3], t[4], t[5], PrayerTable.dateText(now), p.province, p.district,
      approximate = d == null || d.source == PrayerTable.Source.ESTIMATE)
  }
}
