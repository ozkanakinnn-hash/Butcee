package com.example.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Diyanet İşleri Başkanlığı'nın ilçe bazlı resmi namaz vakitleri (aylık tablo).
 *
 * Kaynak: ezanvakti.emushaf.net — Diyanet'in yayımladığı vakitleri birebir aktaran açık servis
 * (namazvakitleri.diyanet.gov.tr ile aynı değerler; ör. Saruhanlı 07.11.2026:
 * 06:12 07:36 12:58 15:46 18:11 19:30, Kıble Saati 10:46).
 *
 * Neden: Astronomik hesap (Aladhan / yerel) Diyanet'le her gün dakikası dakikasına tutmaz;
 * Diyanet'in kendi modeli saniye düzeyinde farklıdır (Saruhanlı'da −40…+66 sn) ve bazı günler
 * vakit 1 dk erken çıkar. Bu yüzden Türkiye (ve Diyanet'in listelediği yurt dışı şehirler)
 * için vakitler doğrudan Diyanet tablosundan alınır. Aylık ve yıllık tablo saklanır: internet olmadan aylarca doğru çalışır.
 */
object DiyanetSource {
  private const val BASE = "https://ezanvakti.emushaf.net"
  /** Resmî sayfa: ilçe numarası servistekiyle aynıdır; içinde yıllık tablo bulunur. */
  private const val OFFICIAL = "https://namazvakitleri.diyanet.gov.tr/tr-TR"
  private const val PREFS = "diyanet_source_v1"

  data class Day(
    val date: String, // dd.MM.yyyy
    val imsak: String, val gunes: String, val ogle: String,
    val ikindi: String, val aksam: String, val yatsi: String,
    val kibleSaati: String?,
  )

  /** "Şehzadeler" → "sehzadeler": Türkçe harf ve büyük/küçük farkını yok sayar. */
  fun norm(s: String): String = s.trim().lowercase(Locale.forLanguageTag("tr"))
    .replace('ç', 'c').replace('ğ', 'g').replace('ı', 'i').replace('ö', 'o')
    .replace('ş', 's').replace('ü', 'u').replace('â', 'a').replace('î', 'i').replace('û', 'u')
    .filter { it.isLetterOrDigit() }

  private fun sp(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
  private fun placeKey(country: String, province: String, district: String) = "id|${norm(country)}|${norm(province)}|${norm(district)}"
  private fun dateText(c: Calendar) = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(c.time)

  /** Çözülmüş tablo bellekte tutulur (alarm kurarken onlarca kez okunuyor). */
  private class Memo(val month: String?, val year: String?, val days: Map<String, Day>)
  @Volatile private var memo: Memo? = null

  /** Yıllık + aylık tablo birlikte; aynı gün ikisinde de varsa aylık (Kıble Saati'ni de içerir) kazanır. */
  private fun table(context: Context, id: String): Map<String, Day> {
    val month = sp(context).getString("month|$id", null)
    val year = sp(context).getString("year|$id", null)
    memo?.let { if (it.month === month && it.year === year) return it.days }
    val days = LinkedHashMap<String, Day>()
    parseAll(year).forEach { days[it.date] = it }
    parseAll(month).forEach { days[it.date] = it }
    memo = Memo(month, year, days)
    return days
  }

  /** Belirtilen yerin bugünkü resmî vakitleri; önbellekte yoksa tablo indirilir. Bulunamazsa null. */
  fun today(context: Context, country: String, province: String, district: String, dateStr: String): Day? {
    cachedDay(context, country, province, district, dateStr)?.let { return it }
    refresh(context, country, province, district)
    return cachedDay(context, country, province, district, dateStr)
  }

  /**
   * Resmî tabloyu yeniler (AĞ; ana iş parçacığında çağırma): aylık tablo + yıl boyu yeten resmî yıllık tablo.
   * @return en az bir tablo güncellendiyse true.
   */
  fun refresh(context: Context, country: String, province: String, district: String): Boolean {
    val sp = sp(context)
    val key = placeKey(country, province, district)
    val id = sp.getString(key, null)
      ?: (resolveIlceId(country, province, district) ?: return false).also { sp.edit().putString(key, it).apply() }
    var ok = false
    get("$BASE/vakitler/$id")?.takeIf { parseAll(it).isNotEmpty() }?.let { sp.edit().putString("month|$id", it).apply(); ok = true }
    // Yıllık tablo ~380 KB'lık sayfadan okunur: yalnızca elimizdeki 60 günden az ileriyi kapsıyorsa indirilir
    val far = dateText(Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 60) })
    if (findDay(sp.getString("year|$id", null), far) == null) {
      val fresh = get("$OFFICIAL/$id")?.let { parseYearTable(it) }.orEmpty()
      if (fresh.size >= 300) {
        // Sayfa Aralık'ta yeni yıla geçiyor: içinde bulunduğumuz yılın kalan günleri silinmesin
        val merged = LinkedHashMap<String, Day>()
        parseAll(sp.getString("year|$id", null)).takeLast(40).forEach { merged[it.date] = it }
        fresh.forEach { merged[it.date] = it }
        sp.edit().putString("year|$id", toJson(merged.values)).apply(); ok = true
      }
    }
    return ok
  }

  /** Tablonun istenen günü (yalnızca önbellekten; ağ yok). Alarm kurarken sonraki günlerin vakti için. */
  fun cachedDay(context: Context, country: String, province: String, district: String, dateStr: String): Day? {
    val id = sp(context).getString(placeKey(country, province, district), null) ?: return null
    return table(context, id)[dateStr]
  }

  /** Önbellekteki tablo (imsakiye için), bugünden itibaren en çok 31 gün; yoksa boş. */
  fun cachedMonth(context: Context, country: String, province: String, district: String, fromDateStr: String? = null): List<Day> {
    val sp = sp(context)
    val id = sp.getString(placeKey(country, province, district), null) ?: return emptyList()
    if (fromDateStr == null) return parseAll(sp.getString("month|$id", null))
    val days = table(context, id)
    val c = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).parse(fromDateStr) }.getOrNull()
      ?.let { d -> Calendar.getInstance().apply { time = d } } ?: return emptyList()
    val out = ArrayList<Day>()
    while (out.size < 31) { out += days[dateText(c)] ?: break; c.add(Calendar.DAY_OF_MONTH, 1) }
    return out.ifEmpty { parseAll(sp.getString("month|$id", null)) }
  }

  private val MONTHS = listOf("ocak", "subat", "mart", "nisan", "mayis", "haziran", "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik")
  private val YEAR_ROW = Regex(
    "<td>\\s*(\\d{1,2})\\s+([^\\s<]+)\\s+(\\d{4})[^<]*</td>\\s*<td>[^<]*</td>" + "\\s*<td>\\s*(\\d{2}:\\d{2})\\s*</td>".repeat(6))

  /** Resmî sitedeki "Yıllık Namaz Vakti" tablosu (ilçenin bütün yılı). */
  internal fun parseYearTable(html: String): List<Day> {
    val start = html.indexOf("id=\"table-caption-yearly\"").takeIf { it >= 0 } ?: return emptyList()
    val end = html.indexOf("</table>", start).takeIf { it >= 0 } ?: html.length
    return YEAR_ROW.findAll(html.substring(start, end)).mapNotNull { m ->
      val g = m.groupValues
      val month = MONTHS.indexOf(norm(decodeEntities(g[2]))) + 1
      if (month == 0) null
      else Day(String.format(Locale.ROOT, "%02d.%02d.%s", g[1].toInt(), month, g[3]), g[4], g[5], g[6], g[7], g[8], g[9], null)
    }.toList()
  }

  private fun decodeEntities(s: String) = Regex("&#(x?)([0-9a-fA-F]+);").replace(s) {
    it.groupValues[2].toInt(if (it.groupValues[1].isEmpty()) 10 else 16).toChar().toString()
  }

  private fun toJson(days: Collection<Day>): String = JSONArray().apply {
    days.forEach { d ->
      put(JSONObject().put("MiladiTarihKisa", d.date).put("Imsak", d.imsak).put("Gunes", d.gunes).put("Ogle", d.ogle)
        .put("Ikindi", d.ikindi).put("Aksam", d.aksam).put("Yatsi", d.yatsi))
    }
  }.toString()

  internal fun parseAll(json: String?): List<Day> = try {
    val arr = JSONArray(json ?: "[]")
    (0 until arr.length()).mapNotNull { parse(arr.getJSONObject(it)) }
  } catch (_: Exception) { emptyList() }

  internal fun findDay(json: String?, dateStr: String): Day? {
    if (json.isNullOrBlank()) return null
    return try {
      val arr = JSONArray(json)
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        if (o.optString("MiladiTarihKisa") == dateStr) return parse(o)
      }
      null
    } catch (_: Exception) { null }
  }

  private val HHMM = Regex("^\\d{2}:\\d{2}$")

  private fun parse(o: JSONObject): Day? {
    val keys = listOf("Imsak", "Gunes", "Ogle", "Ikindi", "Aksam", "Yatsi")
    val v = keys.map { o.optString(it) }
    if (v.any { !HHMM.matches(it) }) return null
    return Day(o.optString("MiladiTarihKisa"), v[0], v[1], v[2], v[3], v[4], v[5],
      o.optString("KibleSaati").takeIf { HHMM.matches(it) })
  }

  private fun resolveIlceId(country: String, province: String, district: String): String? {
    val countries = getArray("$BASE/ulkeler") ?: return null
    val c = norm(country).let { if (it == "turkey") "turkiye" else it }
    val ulke = pick(countries, "UlkeAdi", "UlkeAdiEn", c) ?: return null
    val cities = getArray("$BASE/sehirler/${ulke.getString("UlkeID")}") ?: return null
    val sehir = pick(cities, "SehirAdi", "SehirAdiEn", norm(province)) ?: return null
    val districts = getArray("$BASE/ilceler/${sehir.getString("SehirID")}") ?: return null
    // Merkez ilçeler (ör. Yunusemre, Şehzadeler) Diyanet'te il adıyla geçer
    val ilce = pick(districts, "IlceAdi", "IlceAdiEn", norm(district))
      ?: pick(districts, "IlceAdi", "IlceAdiEn", norm(province))
      ?: if (districts.length() == 1) districts.getJSONObject(0) else null
    return ilce?.getString("IlceID")
  }

  private fun pick(arr: JSONArray, k1: String, k2: String, target: String): JSONObject? {
    for (i in 0 until arr.length()) {
      val o = arr.getJSONObject(i)
      if (norm(o.optString(k1)) == target || norm(o.optString(k2)) == target) return o
    }
    return null
  }

  private fun getArray(url: String): JSONArray? = get(url)?.let { runCatching { JSONArray(it) }.getOrNull() }

  /** Servis anlık reddedebilir: bir kez daha dene. */
  private fun get(url: String): String? = getOnce(url) ?: run { Thread.sleep(700); getOnce(url) }

  private fun getOnce(url: String): String? = try {
    val c = (URL(url).openConnection() as HttpURLConnection).apply {
      connectTimeout = 6000; readTimeout = 8000; requestMethod = "GET"
      setRequestProperty("User-Agent", "RamazanRehberiApp/1.0")
    }
    if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
  } catch (e: Exception) {
    Log.w("DiyanetSource", "istek başarısız: ${e.message}"); null
  }
}
