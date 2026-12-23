package com.example.wear

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Saatin kendi vakit kaynağı (telefon bağlı değilken): saatin konumu + AlAdhan hesap servisi,
 * yöntem 13 = Diyanet İşleri Başkanlığı. Bir ayın vakitleri birden alınır ve günlük saklanır,
 * böylece internet olmadan da ay boyunca doğru gün gösterilir.
 * Telefon eşitlediyse telefondaki Diyanet ilçe vakitleri önceliklidir (WearStore).
 */
internal object WearPrayerSource {
  private val dayFmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)

  fun todayKey(cal: Calendar = Calendar.getInstance()): String = dayFmt.format(cal.time)

  fun hasLocationPermission(ctx: Context): Boolean =
    ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
      ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

  /** AlAdhan "HH:mm (+03)" → "HH:mm" */
  fun clean(v: String): String = v.trim().take(5)

  /** /v1/calendar yanıtını gün → [imsak, güneş, öğle, ikindi, akşam, yatsı] eşlemine çevirir. */
  fun parseCalendar(json: String): Map<String, List<String>> {
    val out = LinkedHashMap<String, List<String>>()
    val data = JSONObject(json).getJSONArray("data")
    for (i in 0 until data.length()) {
      val d = data.getJSONObject(i)
      val t = d.getJSONObject("timings")
      val g = d.getJSONObject("date").getJSONObject("gregorian").getString("date") // dd-MM-yyyy
      val (dd, mm, yyyy) = g.split("-")
      out["$yyyy-$mm-$dd"] = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha").map { clean(t.getString(it)) }
    }
    return out
  }

  private fun fetch(url: String): String? = try {
    (URL(url).openConnection() as HttpURLConnection).run {
      connectTimeout = 10_000; readTimeout = 15_000
      try { if (responseCode == 200) inputStream.bufferedReader().readText() else null } finally { disconnect() }
    }
  } catch (_: Exception) { null }

  suspend fun location(ctx: Context): Location? {
    if (!hasLocationPermission(ctx)) return null
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
      .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    if (last != null && System.currentTimeMillis() - last.time < 6 * 3600_000L) return last
    val provider = providers.firstOrNull() ?: return last
    val fresh = withTimeoutOrNull(15_000L) {
      suspendCancellableCoroutine<Location?> { cont ->
        try {
          val signal = CancellationSignal()
          cont.invokeOnCancellation { signal.cancel() }
          lm.getCurrentLocation(provider, signal, ctx.mainExecutor) { l -> if (cont.isActive) cont.resume(l) }
        } catch (_: Exception) { if (cont.isActive) cont.resume(null) }
      }
    }
    return fresh ?: last
  }

  /** Bu ay (ve ay sonuna yakınsa gelecek ay) vakitlerini indirip saklar. true = bugünün vakti hazır. */
  suspend fun refresh(ctx: Context, store: WearStore): Boolean {
    val loc = location(ctx) ?: store.lastLocation() ?: return store.ownTimes(todayKey()) != null
    store.saveLocation(loc.latitude, loc.longitude)
    val cal = Calendar.getInstance()
    val months = mutableListOf(cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH) + 1)
    if (cal.get(Calendar.DAY_OF_MONTH) >= 25) {
      val n = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
      months += n.get(Calendar.YEAR) to n.get(Calendar.MONTH) + 1
    }
    withContext(Dispatchers.IO) {
      for ((y, m) in months) {
        if (store.hasMonth(y, m, loc.latitude, loc.longitude)) continue
        val body = fetch(String.format(Locale.ROOT,
          "https://api.aladhan.com/v1/calendar/%d/%d?latitude=%.4f&longitude=%.4f&method=13", y, m, loc.latitude, loc.longitude)) ?: continue
        runCatching { store.saveMonth(y, m, loc.latitude, loc.longitude, parseCalendar(body)) }
      }
    }
    return store.ownTimes(todayKey()) != null
  }
}
