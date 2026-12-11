package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.i18n.tx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/** Beş vakit farz namaz (takip için). Güneş namaz değildir. iOS `FarzVakit` ile aynı sıra. */
enum class FarzVakit(val timeIndex: Int, val kaza: KazaStore.Vakit) {
  SABAH(0, KazaStore.Vakit.SABAH), OGLE(2, KazaStore.Vakit.OGLE), IKINDI(3, KazaStore.Vakit.IKINDI),
  AKSAM(4, KazaStore.Vakit.AKSAM), YATSI(5, KazaStore.Vakit.YATSI);

  val title: String get() = tx(kaza.tr, kaza.en)

  companion object {
    fun fromTimeIndex(i: Int): FarzVakit? = entries.firstOrNull { it.timeIndex == i }
  }
}

/** Tarih yardımcıları (yerel saat, "YYYY-MM-DD" anahtarları). */
object DayKey {
  fun of(cal: Calendar): String = String.format(Locale.ROOT, "%04d-%02d-%02d",
    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
  fun today(): String = of(Calendar.getInstance())
  fun addDays(key: String, n: Int): String = of(parse(key).apply { add(Calendar.DAY_OF_MONTH, n) })
  fun parse(key: String): Calendar = Calendar.getInstance().apply {
    clear()
    val p = key.split("-").map { it.toInt() }
    set(p[0], p[1] - 1, p[2])
  }
}

/**
 * "Kıldım" kayıtları (iOS `PrayerLog` ile aynı mantık). Uygulama ve widget aynı kaydı kullanır.
 * Biçim: prayer_log_v1 = {"YYYY-MM-DD":[0,2,3]} — o gün kılınan farz vakitlerin sırası (FarzVakit.ordinal).
 * Yalnız EKLEME: eski kayıtlara (kaza, zikir, hatim) dokunmaz.
 */
object PrayerLog {
  private const val FILE = "prayer_log"
  private const val KEY = "prayer_log_v1"
  private const val RECONCILED = "prayer_log_reconciled_until"
  const val AUTO_KAZA = "key_auto_kaza"

  /** Kayıt değişince artar; Compose ekranları bunu izleyerek yeniden çizilir. */
  private val _version = MutableStateFlow(0)
  val version: StateFlow<Int> get() = _version

  private fun prefs(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

  fun all(c: Context): Map<String, Set<Int>> {
    val raw = prefs(c).getString(KEY, null) ?: return emptyMap()
    return try {
      val o = JSONObject(raw)
      o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } }
    } catch (_: Exception) { emptyMap() }
  }

  private fun save(c: Context, m: Map<String, Set<Int>>) {
    val cutoff = DayKey.addDays(DayKey.today(), -400)
    val o = JSONObject()
    m.filter { it.key >= cutoff && it.value.isNotEmpty() }.forEach { (k, v) -> o.put(k, JSONArray(v.sorted())) }
    prefs(c).edit().putString(KEY, o.toString()).apply()
    _version.value++
  }

  fun prayed(c: Context, key: String): Set<FarzVakit> = (all(c)[key] ?: emptySet()).mapNotNull { FarzVakit.entries.getOrNull(it) }.toSet()
  fun isPrayed(c: Context, v: FarzVakit, key: String) = v in prayed(c, key)
  fun count(c: Context, key: String) = (all(c)[key] ?: emptySet()).size

  fun set(c: Context, v: FarzVakit, key: String, prayed: Boolean) {
    val m = all(c).toMutableMap()
    val s = (m[key] ?: emptySet()).toMutableSet()
    if (prayed) s.add(v.ordinal) else s.remove(v.ordinal)
    m[key] = s
    save(c, m)
  }

  fun toggle(c: Context, v: FarzVakit, key: String) = set(c, v, key, !isPrayed(c, v, key))

  private fun nowMinutes(now: Calendar) = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
  private fun timeList(t: PrayerTimes) = listOf(t.imsak, t.gunes, t.ogle, t.ikindi, t.aksam, t.yatsi)

  /** Vakti girmiş en son farz (Sabah: imsaktan itibaren). İmsaktan önce null (gece: dünkü yatsı). */
  fun currentVakit(t: PrayerTimes, now: Calendar = Calendar.getInstance()): FarzVakit? {
    val m = nowMinutes(now)
    val times = timeList(t)
    return FarzVakit.entries.lastOrNull { m >= PrayerTimeUtils.parseTimeToMinutes(times[it.timeIndex]) }
  }

  /** "Kıldım" denince işaretlenecek vakit ve gün; imsaktan önce dünün yatsısı. */
  fun markTarget(t: PrayerTimes, now: Calendar = Calendar.getInstance()): Pair<FarzVakit, String> {
    currentVakit(t, now)?.let { return it to DayKey.of(now) }
    return FarzVakit.YATSI to DayKey.addDays(DayKey.of(now), -1)
  }

  /** Vakti girmiş (işaretlenebilir) farz vakitler. */
  fun enteredVakits(t: PrayerTimes, now: Calendar = Calendar.getInstance()): List<FarzVakit> {
    val c = currentVakit(t, now) ?: return emptyList()
    return FarzVakit.entries.filter { it.ordinal <= c.ordinal }
  }

  /** Seri: 5/5 kılınan art arda gün; bugün tamamlanmadıysa dünden başlar. */
  fun streak(c: Context, today: String = DayKey.today()): Int {
    val m = all(c)
    var d = today
    if ((m[d]?.size ?: 0) < 5) d = DayKey.addDays(d, -1)
    var n = 0
    while ((m[d]?.size ?: 0) >= 5 && n <= 400) { n++; d = DayKey.addDays(d, -1) }
    return n
  }

  fun longestStreak(c: Context): Int {
    var best = 0; var run = 0; var prev: String? = null
    for (k in all(c).filter { it.value.size >= 5 }.keys.sorted()) {
      run = if (prev != null && DayKey.addDays(prev, 1) == k) run + 1 else 1
      best = maxOf(best, run); prev = k
    }
    return best
  }

  class Stats { var prayed = 0; var total = 0; val perVakit = FarzVakit.entries.associateWith { intArrayOf(0, 0) } }

  /** [from, to] (dahil): kılınan / toplam; bugün yalnız vakti girenler sayılır. */
  fun stats(c: Context, from: String, to: String, todayTimes: PrayerTimes? = null, now: Calendar = Calendar.getInstance()): Stats {
    val m = all(c); val st = Stats(); val todayKey = DayKey.of(now)
    var d = from
    while (d <= to && d <= todayKey) {
      val set = m[d] ?: emptySet()
      val counted = if (d == todayKey) (todayTimes?.let { enteredVakits(it, now) } ?: FarzVakit.entries) else FarzVakit.entries
      counted.forEach { v ->
        val ok = v.ordinal in set
        st.total++; if (ok) st.prayed++
        st.perVakit.getValue(v).let { it[1]++; if (ok) it[0]++ }
      }
      d = DayKey.addDays(d, 1)
    }
    return st
  }

  /**
   * Otomatik kaza: dünden geriye (en çok 30 gün), işlenmemiş ve EN AZ BİR vakit işaretlenmiş günlerde
   * işaretlenmeyen vakitler kaza borcuna eklenir. Hiç işaret yoksa gün takip edilmemiş sayılır.
   * [includeYesterday] false: imsak girmediyse dünün yatsısı hâlâ kılınabilir.
   */
  fun reconcileMissed(c: Context, today: String = DayKey.today(), includeYesterday: Boolean = true): Map<FarzVakit, Int> {
    val p = prefs(c)
    val yesterday = DayKey.addDays(today, if (includeYesterday) -1 else -2)
    val floor = DayKey.addDays(today, -30)
    val last = p.getString(RECONCILED, "") ?: ""
    p.edit().putString(RECONCILED, yesterday).apply()
    if (!p.getBoolean(AUTO_KAZA, true)) return emptyMap()
    val out = mutableMapOf<FarzVakit, Int>()
    for ((k, s) in all(c)) {
      if (k > last && k > floor && k <= yesterday && s.isNotEmpty()) {
        FarzVakit.entries.filter { it.ordinal !in s }.forEach { out[it] = (out[it] ?: 0) + 1 }
      }
    }
    return out
  }

  /** Eksik vakitleri kaza borcuna yazar; eklenen toplamı döndürür. */
  fun applyAutoKaza(c: Context, times: PrayerTimes?, now: Calendar = Calendar.getInstance()): Int {
    val beforeImsak = times != null && currentVakit(times, now) == null
    val missed = reconcileMissed(c, DayKey.of(now), includeYesterday = !beforeImsak)
    if (missed.isEmpty()) return 0
    val k = KazaStore(c)
    missed.forEach { (v, n) -> k.add(v.kaza, n) }
    return missed.values.sum()
  }

  fun autoKazaEnabled(c: Context): Boolean = prefs(c).getBoolean(AUTO_KAZA, true)
  fun setAutoKaza(c: Context, on: Boolean) { prefs(c).edit().putBoolean(AUTO_KAZA, on).apply() }

  /** Ekran görüntüleri / testler için örnek veri (yalnız debug çağrılır). */
  fun seedSample(c: Context, today: String = DayKey.today()) {
    val pattern = listOf(5, 5, 4, 5, 5, 3, 5, 5, 5, 5, 4, 2, 5, 5, 5, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 4, 5, 3)
    val m = mutableMapOf<String, Set<Int>>()
    pattern.forEachIndexed { i, n ->
      m[DayKey.addDays(today, -(i + 1))] = when (n) { 5 -> setOf(0, 1, 2, 3, 4); 4 -> setOf(1, 2, 3, 4); 3 -> setOf(1, 2, 3); else -> setOf(2, 3) }
    }
    m[today] = setOf(0, 1, 2)
    save(c, m)
    prefs(c).edit().putString(RECONCILED, DayKey.addDays(today, -1)).apply()
  }
}

/** Günlük ibadet kayıtları: okunan Kur'an sayfaları ve günlük zikir sayısı (iOS `DailyLog`). */
object DailyLog {
  private const val FILE = "daily_log"
  private const val QURAN = "daily_quran_pages_v1"
  private const val ZIKIR = "daily_zikir_v1"
  private const val QURAN_GOAL = "goal_quran_pages"
  private const val ZIKIR_GOAL = "goal_zikir"
  private val _version = MutableStateFlow(0)
  val version: StateFlow<Int> get() = _version

  private fun p(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
  private fun obj(c: Context, k: String) = try { JSONObject(p(c).getString(k, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

  fun quranGoal(c: Context) = p(c).getInt(QURAN_GOAL, 10).takeIf { it > 0 } ?: 10
  fun zikirGoal(c: Context) = p(c).getInt(ZIKIR_GOAL, 99).takeIf { it > 0 } ?: 99
  fun setGoals(c: Context, quran: Int, zikir: Int) { p(c).edit().putInt(QURAN_GOAL, quran).putInt(ZIKIR_GOAL, zikir).apply(); _version.value++ }

  fun pages(c: Context, key: String): Int = obj(c, QURAN).optJSONArray(key)?.length() ?: 0
  fun zikir(c: Context, key: String): Int = obj(c, ZIKIR).optInt(key, 0)

  fun recordPage(c: Context, page: Int, key: String = DayKey.today()) {
    if (page <= 0) return
    val o = obj(c, QURAN)
    val a = o.optJSONArray(key) ?: JSONArray()
    if ((0 until a.length()).any { a.getInt(it) == page }) return
    a.put(page); o.put(key, a)
    p(c).edit().putString(QURAN, prune(o).toString()).apply(); _version.value++
  }

  fun addZikir(c: Context, n: Int = 1, key: String = DayKey.today()) {
    val o = obj(c, ZIKIR)
    o.put(key, o.optInt(key, 0) + n)
    p(c).edit().putString(ZIKIR, prune(o).toString()).apply(); _version.value++
  }

  private fun prune(o: JSONObject): JSONObject {
    if (o.length() <= 400) return o
    val cutoff = DayKey.addDays(DayKey.today(), -400)
    o.keys().asSequence().toList().filter { it < cutoff }.forEach { o.remove(it) }
    return o
  }
}

/** Kişisel manevi hedefler (teravih, dua, sadaka, iyilik + kullanıcının ekledikleri). iOS `SpiritualGoals`. */
data class SpiritualGoal(val id: String, val title: String, val emoji: String, val target: Int = 1, val active: Boolean = true)

object SpiritualGoals {
  private const val FILE = "spiritual_goals"
  private const val GOALS = "spiritual_goals_v1"
  private const val PROGRESS = "spiritual_goal_progress_v1"
  private const val NOTES = "ramadan_day_notes_v1"
  private val _version = MutableStateFlow(0)
  val version: StateFlow<Int> get() = _version
  private fun p(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

  fun presets() = listOf(
    SpiritualGoal("teravih", tx("Teravih namazı", "Tarawih prayer"), "🕌"),
    SpiritualGoal("dua", tx("Dua et", "Make a dua"), "🤲"),
    SpiritualGoal("sadaka", tx("Sadaka ver", "Give charity"), "💝"),
    SpiritualGoal("iyilik", tx("Bir iyilik yap", "Do a good deed"), "🌱"),
  )

  fun all(c: Context): List<SpiritualGoal> {
    val raw = p(c).getString(GOALS, null) ?: return presets()
    return try {
      val a = JSONArray(raw)
      (0 until a.length()).map { a.getJSONObject(it) }.map {
        SpiritualGoal(it.getString("id"), it.getString("title"), it.optString("emoji", "⭐"), it.optInt("target", 1), it.optBoolean("active", true))
      }
    } catch (_: Exception) { presets() }
  }

  fun active(c: Context) = all(c).filter { it.active }

  fun save(c: Context, list: List<SpiritualGoal>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("emoji", it.emoji).put("target", it.target).put("active", it.active)) }
    p(c).edit().putString(GOALS, a.toString()).apply(); _version.value++
  }

  private fun progressObj(c: Context) = try { JSONObject(p(c).getString(PROGRESS, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
  fun progress(c: Context, id: String, key: String): Int = progressObj(c).optJSONObject(key)?.optInt(id, 0) ?: 0

  fun step(c: Context, g: SpiritualGoal, key: String) {
    val o = progressObj(c)
    val day = o.optJSONObject(key) ?: JSONObject()
    val v = day.optInt(g.id, 0)
    if (v >= g.target) day.remove(g.id) else day.put(g.id, v + 1)
    if (day.length() == 0) o.remove(key) else o.put(key, day)
    p(c).edit().putString(PROGRESS, o.toString()).apply(); _version.value++
  }

  fun completed(c: Context, key: String): Pair<Int, Int> {
    val list = active(c)
    return list.count { progress(c, it.id, key) >= it.target } to list.size
  }

  fun note(c: Context, key: String): String = try { JSONObject(p(c).getString(NOTES, "{}") ?: "{}").optString(key, "") } catch (_: Exception) { "" }
  fun setNote(c: Context, key: String, text: String) {
    val o = try { JSONObject(p(c).getString(NOTES, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
    if (text.isBlank()) o.remove(key) else o.put(key, text.trim())
    p(c).edit().putString(NOTES, o.toString()).apply()
  }
}

/** Bir günün Ramazan özeti (gerçek kayıtlardan). */
class RamadanDayScore(c: Context, key: String) {
  val namaz = PrayerLog.count(c, key)
  val pages = DailyLog.pages(c, key)
  val zikir = DailyLog.zikir(c, key)
  val goalsDone: Int
  val goalsTotal: Int
  private val quranGoal = DailyLog.quranGoal(c)
  private val zikirGoal = DailyLog.zikirGoal(c)
  init { SpiritualGoals.completed(c, key).let { goalsDone = it.first; goalsTotal = it.second } }

  val fraction: Float get() {
    val parts = mutableListOf(namaz / 5f, minOf(1f, pages / quranGoal.toFloat()), minOf(1f, zikir / zikirGoal.toFloat()))
    if (goalsTotal > 0) parts.add(goalsDone / goalsTotal.toFloat())
    return parts.sum() / parts.size
  }
  val isEmpty get() = namaz == 0 && pages == 0 && zikir == 0 && goalsDone == 0
}
