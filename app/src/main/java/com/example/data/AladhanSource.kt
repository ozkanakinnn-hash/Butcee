package com.example.data

import android.content.Context
import android.util.Log
import com.example.util.PrayerCalc
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Resmî ilçe tablosunun olmadığı yerler (GPS koordinatı, yurt dışı) ve Diyanet dışı hesap yöntemleri için
 * aylık takvim (Aladhan). Ay topluca saklanır: ekran ve bildirimler aynı tabloyu okur, sonraki günler
 * "bugünün saati" kopyalanarak kaydırılmaz.
 */
object AladhanSource {
  private const val PREFS = "aladhan_months_v1"
  private const val DAYS_KEPT = 70

  private fun sp(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  /** Aynı yer + yöntem için tek anahtar. Koordinat ~1 km'ye yuvarlanır. */
  fun key(p: AppPreferences): String {
    val place = coordinates(p)?.let { String.format(Locale.ROOT, "%.2f,%.2f", it.first, it.second) }
      ?: "${DiyanetSource.norm(p.province)}|${DiyanetSource.norm(p.country)}"
    return "${p.calcMethod}|${school(p)}|$place"
  }

  private fun school(p: AppPreferences) = if (p.calcMethod == PrayerRepository.DIYANET_METHOD) 0 else p.asrSchool

  /** Hesap için koordinat: GPS modunda kayıtlı konum, değilse bilinen il merkezi. */
  fun coordinates(p: AppPreferences): Pair<Double, Double>? =
    if (p.useCoordinates && (p.latitude != 0.0 || p.longitude != 0.0)) p.latitude to p.longitude
    else com.example.qibla.QiblaPlaces.coordinates(p.province, p.district) ?: PrayerCalc.provinceCoords[p.province]

  fun cachedDay(context: Context, p: AppPreferences, dateStr: String): List<String>? = try {
    JSONObject(sp(context).getString(key(p), null) ?: "{}").optJSONArray(dateStr)?.let { a -> List(a.length()) { a.getString(it) } }
  } catch (_: Exception) { null }

  /** Bu ayı (ay sonuna 10 günden az kaldıysa gelecek ayı da) indirir. AĞ: arka planda çağır. */
  fun refresh(context: Context, p: AppPreferences): Boolean {
    val k = key(p)
    val merged = LinkedHashMap<String, List<String>>()
    val now = Calendar.getInstance()
    val months = mutableListOf(now.get(Calendar.YEAR) to now.get(Calendar.MONTH) + 1)
    if (now.getActualMaximum(Calendar.DAY_OF_MONTH) - now.get(Calendar.DAY_OF_MONTH) < 10) {
      val n = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, 1) }
      months += n.get(Calendar.YEAR) to n.get(Calendar.MONTH) + 1
    }
    for ((y, m) in months) get(url(p, y, m))?.let { merged.putAll(parseMonth(it, p.calcMethod == PrayerRepository.DIYANET_METHOD)) }
    if (merged.isEmpty()) return false
    val old = try { JSONObject(sp(context).getString(k, null) ?: "{}") } catch (_: Exception) { JSONObject() }
    val all = LinkedHashMap<String, JSONArray>()
    old.keys().forEach { d -> old.optJSONArray(d)?.let { all[d] = it } }
    merged.forEach { (d, t) -> all.remove(d); all[d] = JSONArray(t) }
    val out = JSONObject()
    all.entries.toList().takeLast(DAYS_KEPT).forEach { out.put(it.key, it.value) }
    // Tek yer saklanır (yolculukta eski yerler birikmesin)
    sp(context).edit().clear().putString(k, out.toString()).apply()
    return true
  }

  private fun url(p: AppPreferences, y: Int, m: Int): String {
    val tail = "method=${p.calcMethod}&school=${school(p)}"
    val c = coordinates(p)
    // Adres modunda servis sahte koordinat döndürebiliyor; biliniyorsa her zaman koordinat gönderilir
    return if (c != null) "https://api.aladhan.com/v1/calendar/$y/$m?latitude=${c.first}&longitude=${c.second}&$tail"
    else "https://api.aladhan.com/v1/calendarByAddress/$y/$m?address=${java.net.URLEncoder.encode("${p.province}, ${p.country}", "UTF-8")}&$tail"
  }

  /** "dd.MM.yyyy" → [imsak, güneş, öğle, ikindi, akşam, yatsı]. */
  internal fun parseMonth(json: String, diyanet: Boolean): Map<String, List<String>> = try {
    val data = JSONObject(json).getJSONArray("data")
    (0 until data.length()).associate { i ->
      val o = data.getJSONObject(i)
      val t = o.getJSONObject("timings"); val meta = o.getJSONObject("meta")
      val (d, m, y) = o.getJSONObject("date").getJSONObject("gregorian").getString("date").split("-").map { it.toInt() }
      fun g(k: String) = PrayerTimeUtils.cleanTimeString(t.getString(k))
      var maghrib = g("Maghrib")
      val la = meta.optDouble("latitude"); val lo = meta.optDouble("longitude")
      // Servisin "adres bulunamadı" koordinatı (8.8888888, 7.7777777) ile düzeltme yapılmaz
      if (diyanet && !(la in 8.88..8.89 && lo in 7.77..7.78)) runCatching {
        val tz = TimeZone.getTimeZone(meta.optString("timezone", "Europe/Istanbul"))
        val noon = Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, 12, 0) }
        maghrib = PrayerCalc.diyanetMaghrib(maghrib, la, lo, y, m, d, tz.getOffset(noon.timeInMillis) / 3_600_000.0)
      }
      // Diyanet "İmsak" = Aladhan "Fajr" (Aladhan'ın "Imsak" alanı 10 dk önceki ihtiyat vaktidir)
      String.format(Locale.ROOT, "%02d.%02d.%04d", d, m, y) to
        listOf(g("Fajr"), g("Sunrise"), g("Dhuhr"), g("Asr"), maghrib, g("Isha"))
    }
  } catch (_: Exception) { emptyMap() }

  private fun get(url: String): String? = try {
    val c = (URL(url).openConnection() as HttpURLConnection).apply {
      connectTimeout = 6000; readTimeout = 8000
      setRequestProperty("User-Agent", "RamazanRehberiApp/1.0")
    }
    if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
  } catch (e: Exception) { Log.w("AladhanSource", "istek başarısız: ${e.message}"); null }
}
