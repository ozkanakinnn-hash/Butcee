package com.example.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Zekât hesabı için altın, gümüş, dolar ve euronun TL karşılığı. Kaynak: fawazahmed0/currency-api (ücretsiz, anahtarsız, her gün yenilenir);
 * bir ons altının (XAU) bütün para birimlerindeki değeri tek dosyada gelir. Telefondan hiçbir kullanıcı bilgisi gönderilmez.
 * Son fiyat telefonda saklanır; internet yoksa tarihiyle birlikte o kullanılır.
 */
object GoldRates {
  data class Rates(val date: String, val goldGram: Double, val silverGram: Double, val usd: Double, val eur: Double)

  const val OUNCE_GRAMS = 31.1034768
  private const val FILE = "altin_fiyati"
  private const val REFRESH_MS = 6 * 3600_000L
  private val URLS = listOf(
    "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/xau.min.json",
    "https://latest.currency-api.pages.dev/v1/currencies/xau.min.json"
  )

  /** Eksik, sıfır ya da akla uymayan değer varsa null: yanlış fiyatla zekât hesaplanmaz. */
  internal fun parse(json: String): Rates? = runCatching {
    val o = JSONObject(json); val x = o.getJSONObject("xau")
    fun v(k: String) = x.getDouble(k).also { require(it.isFinite() && it > 0) }
    val tl = v("try")
    val r = Rates(o.getString("date"), tl / OUNCE_GRAMS, tl / v("xag") / OUNCE_GRAMS, tl / v("usd"), tl / v("eur"))
    require(Regex("""\d{4}-\d{2}-\d{2}""").matches(r.date))
    require(r.goldGram / r.usd in 20.0..2000.0 && r.silverGram < r.goldGram) // bir gram altın 20–2000 dolar arası
    r
  }.getOrNull()

  private fun sp(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
  fun cached(c: Context): Rates? = sp(c).getString("json", null)?.let(::parse)

  internal fun save(c: Context, json: String, now: Long = System.currentTimeMillis()): Rates? =
    parse(json)?.also { sp(c).edit().putString("json", json).putLong("at", now).apply() }

  fun isFresh(c: Context): Boolean = cached(c) != null && System.currentTimeMillis() - sp(c).getLong("at", 0L) in 0 until REFRESH_MS

  /** AĞ: arka planda çağır. Alınamazsa eldeki son fiyat döner; hiç yoksa null. */
  fun load(c: Context): Rates? {
    if (isFresh(c)) return cached(c)
    for (u in URLS) runCatching {
      val con = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 8_000; readTimeout = 10_000 }
      try {
        if (con.responseCode == 200) con.inputStream.bufferedReader().use { it.readText() } else null
      } finally { con.disconnect() }
    }.getOrNull()?.let { save(c, it) }?.let { return it }
    return cached(c)
  }
}
