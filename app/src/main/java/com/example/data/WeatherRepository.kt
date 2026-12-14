package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Ana sayfa görseli için sade hava durumu. */
enum class WeatherKind { CLEAR, CLOUDY, RAIN, SNOW }

data class WeatherNow(val kind: WeatherKind, val tempC: Int, val symbol: String)

/**
 * Seçili konumun (il koordinatı veya GPS) hava durumu — MET Norway Locationforecast 2.0 (ücretsiz, CC BY 4.0;
 * atıf zorunlu: "MET Norway"). Koordinat 2 ondalığa yuvarlanır (~1 km); 30 dk önbellek. Hata olursa null.
 */
object WeatherRepository {
  private const val CACHE_MS = 30 * 60 * 1000L
  private const val PREFS = "weather_cache"

  fun kindOf(symbol: String): WeatherKind = when {
    symbol.contains("snow") || symbol.contains("sleet") -> WeatherKind.SNOW
    symbol.contains("rain") || symbol.contains("drizzle") || symbol.contains("thunder") -> WeatherKind.RAIN
    (symbol.startsWith("cloudy") || symbol.startsWith("fog")) -> WeatherKind.CLOUDY
    else -> WeatherKind.CLEAR
  }

  fun cached(ctx: Context): WeatherNow? {
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val sym = p.getString("symbol", null) ?: return null
    if (System.currentTimeMillis() - p.getLong("at", 0) > 3 * CACHE_MS) return null
    return WeatherNow(kindOf(sym), p.getInt("temp", 0), sym)
  }

  suspend fun current(ctx: Context, lat: Double, lon: Double): WeatherNow? = withContext(Dispatchers.IO) {
    val la = String.format(Locale.US, "%.2f", lat)
    val lo = String.format(Locale.US, "%.2f", lon)
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val key = "$la,$lo"
    if (p.getString("key", null) == key && System.currentTimeMillis() - p.getLong("at", 0) < CACHE_MS) {
      return@withContext cached(ctx)
    }
    try {
      val conn = (URL("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=$la&lon=$lo").openConnection() as HttpURLConnection).apply {
        connectTimeout = 6000; readTimeout = 6000
        setRequestProperty("User-Agent", "EzanVakit-Android/1.2 https://ozkanakinnn-hash.github.io")
      }
      if (conn.responseCode != 200) return@withContext cached(ctx)
      val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
      val data = json.getJSONObject("properties").getJSONArray("timeseries").getJSONObject(0).getJSONObject("data")
      val temp = data.getJSONObject("instant").getJSONObject("details").optDouble("air_temperature", 0.0)
      val sym = (data.optJSONObject("next_1_hours") ?: data.optJSONObject("next_6_hours"))
        ?.optJSONObject("summary")?.optString("symbol_code") ?: "clearsky_day"
      val t = Math.round(temp).toInt()
      p.edit().putString("key", key).putLong("at", System.currentTimeMillis()).putString("symbol", sym).putInt("temp", t).apply()
      WeatherNow(kindOf(sym), t, sym)
    } catch (_: Exception) { cached(ctx) }
  }
}
