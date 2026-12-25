package com.example.data

import android.content.Context
import com.example.i18n.AppLanguage
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

data class KissaText(val title: String, val hook: String, val body: String, val lesson: String, val source: String)
data class Kissa(val id: String, val tr: KissaText, val en: KissaText) {
  val text: KissaText get() = if (AppLanguage.isEnglish) en else tr
}

/**
 * Günün Kıssası. Havuz iki yerden gelir: uygulamayla gelen assets/kissalar.json (internetsiz çalışır) ve internetteki
 * aynı biçimli dosya (yeni kıssa ya da düzeltme için uygulama güncellemesi gerekmez).
 *
 * Her gün bir kıssa seçilir ve o gün boyunca değişmez. Sıra kişiye özeldir: uygulamaya girilmeyen gün kıssa harcanmaz
 * (yalnız bildirimle gösterilen gün sayılır). Hiç gösterilmemiş olanlar önce gelir; hepsi bitince en uzun süre önce gösterilenden başa döner.
 */
object KissaStore {
  const val REMOTE_URL = "https://ozkanakinnn-hash.github.io/Butcee/ezan-vakit/kissalar.json"
  /** Yedeğe giren kayıt dosyası (BackupManager.FILES). */
  const val PREFS = "kissa_durumu"
  private const val SHOWN = "gosterilen"      // {"kimlik":"YYYY-MM-DD"} son gösterildiği gün
  private const val READ = "okunan"           // sonuna kadar açılan kıssalar
  private const val CHECKED = "kontrol"
  private const val REFRESH_MS = 20 * 3600_000L
  private const val MAX_BYTES = 2_000_000
  private val idRe = Regex("^[a-z0-9-]{2,40}$")

  @Volatile private var cache: List<Kissa>? = null

  private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
  private fun file(c: Context) = File(c.applicationContext.filesDir, "kissalar.json")

  /** Eksik ya da bozuk kayıtları atlar; dosyanın kendisi bozuksa boş liste. */
  internal fun parse(json: String): List<Kissa> = runCatching {
    val a = JSONObject(json).getJSONArray("kissalar")
    (0 until a.length()).mapNotNull { i ->
      runCatching {
        val o = a.getJSONObject(i)
        fun text(lang: String): KissaText {
          val t = o.getJSONObject(lang)
          fun f(k: String) = t.getString(k).trim().also { require(it.isNotEmpty()) }
          return KissaText(f("baslik"), f("merak"), f("metin"), f("ders"), f("kaynak"))
        }
        Kissa(o.getString("id").also { require(idRe.matches(it)) }, text("tr"), text("en"))
      }.getOrNull()
    }.distinctBy { it.id }
  }.getOrDefault(emptyList())

  /** Uygulamadaki sıra korunur; internetteki aynı kimlik metni düzeltir, yeni kimlikler sona eklenir. */
  internal fun merge(bundled: List<Kissa>, remote: List<Kissa>): List<Kissa> {
    val r = remote.associateBy { it.id }
    val known = bundled.map { it.id }.toSet()
    return bundled.map { r[it.id] ?: it } + remote.filter { it.id !in known }
  }

  @Synchronized
  fun all(c: Context): List<Kissa> = cache ?: run {
    val bundled = runCatching { c.assets.open("kissalar.json").bufferedReader().use { it.readText() } }.getOrNull()?.let(::parse).orEmpty()
    val remote = runCatching { file(c).takeIf { it.exists() }?.readText() }.getOrNull()?.let(::parse).orEmpty()
    merge(bundled, remote).also { cache = it }
  }

  fun byId(c: Context, id: String): Kissa? = all(c).firstOrNull { it.id == id }

  private fun shown(c: Context): Map<String, String> = runCatching {
    val o = JSONObject(sp(c).getString(SHOWN, "{}") ?: "{}")
    o.keys().asSequence().associateWith { o.getString(it) }
  }.getOrDefault(emptyMap())

  /** O günün kıssası: önce o gün zaten seçilmiş olan, sonra hiç gösterilmemiş ilk kıssa, sonra en eski gösterilen. */
  internal fun pick(ids: List<String>, shown: Map<String, String>, day: String): String? =
    ids.firstOrNull { shown[it] == day } ?: ids.firstOrNull { it !in shown } ?: ids.minByOrNull { shown.getValue(it) }

  @Synchronized
  fun today(c: Context, day: String = DayKey.today()): Kissa? {
    val list = all(c); val s = shown(c)
    val id = pick(list.map { it.id }, s, day) ?: return null
    if (s[id] != day) sp(c).edit().putString(SHOWN, JSONObject(s + (id to day)).toString()).apply()
    return list.first { it.id == id }
  }

  /** Daha önce gösterilenler, yeniden eskiye (bugünkü hariç). */
  fun previous(c: Context, day: String = DayKey.today()): List<Kissa> {
    val s = shown(c)
    return all(c).filter { it.id in s && s[it.id] != day }.sortedByDescending { s.getValue(it.id) }
  }

  fun isRead(c: Context, id: String) = id in (sp(c).getStringSet(READ, emptySet()) ?: emptySet())
  fun readCount(c: Context) = sp(c).getStringSet(READ, emptySet())?.size ?: 0
  fun markRead(c: Context, id: String) {
    val old = sp(c).getStringSet(READ, emptySet()) ?: emptySet()
    if (id !in old) sp(c).edit().putStringSet(READ, old + id).apply()
  }

  /** Günlük hatırlatma salı, perşembe ve pazar kıssa olur; öteki günler kısa soru. */
  fun isStoryDay(day: Calendar): Boolean =
    day.get(Calendar.DAY_OF_WEEK) in setOf(Calendar.TUESDAY, Calendar.THURSDAY, Calendar.SUNDAY)

  fun refreshDue(c: Context): Boolean = System.currentTimeMillis() - sp(c).getLong(CHECKED, 0L) !in 0 until REFRESH_MS

  /** AĞ: arka planda çağır. Günde bir kez yeni havuza bakar; sorun olursa eldeki havuz aynen kalır. */
  fun refresh(c: Context): Boolean {
    if (!refreshDue(c)) return false
    sp(c).edit().putLong(CHECKED, System.currentTimeMillis()).apply()
    return runCatching {
      val con = (URL(REMOTE_URL).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 15_000 }
      val text = try {
        if (con.responseCode != 200) return@runCatching false
        val out = java.io.ByteArrayOutputStream()
        con.inputStream.use { input ->
          val buf = ByteArray(16_384)
          while (true) {
            val n = input.read(buf); if (n < 0) break
            out.write(buf, 0, n); if (out.size() > MAX_BYTES) return@runCatching false
          }
        }
        out.toString("UTF-8")
      } finally { con.disconnect() }
      if (parse(text).isEmpty()) return@runCatching false
      synchronized(this) {
        val tmp = File(file(c).path + ".tmp").apply { writeText(text) }
        if (!tmp.renameTo(file(c))) { tmp.delete(); return@runCatching false }
        cache = null
      }
      true
    }.getOrDefault(false)
  }
}
