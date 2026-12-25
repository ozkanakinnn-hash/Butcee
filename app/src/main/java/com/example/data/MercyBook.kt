package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** Vefat etmiş bir yakın. [died]: "YYYY-MM-DD" ya da bilinmiyorsa boş. */
data class MercyPerson(val id: String, val name: String, val died: String = "", val fatiha: Int = 0, val yasin: Int = 0, val ihlas: Int = 0)

enum class MercyDeed { FATIHA, YASIN, IHLAS }

/** Bugün neden anılıyor. [people]: yıl dönümü olanlar ya da herkes. */
data class MercyEvent(val kind: Kind, val people: List<MercyPerson>, val title: String = "") {
  enum class Kind { ANNIVERSARY, HOLY, THURSDAY }
}

/** Rahmet Defteri: yakınların adı, vefat günü ve onlar için okunanlar. Yalnız telefonda ve kullanıcının kendi yedeğinde durur. */
object MercyBook {
  /** Yedeğe giren kayıt dosyası (BackupManager.FILES). */
  const val PREFS = "rahmet_defteri"
  private const val KEY = "kisiler_v1"
  const val MAX_NAME = 40

  private val _version = MutableStateFlow(0)
  val version: StateFlow<Int> get() = _version

  private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  fun all(c: Context): List<MercyPerson> = runCatching {
    val a = JSONArray(sp(c).getString(KEY, "[]") ?: "[]")
    (0 until a.length()).map { a.getJSONObject(it) }.map {
      MercyPerson(it.getString("id"), it.getString("ad"), it.optString("vefat", ""), it.optInt("fatiha"), it.optInt("yasin"), it.optInt("ihlas"))
    }
  }.getOrDefault(emptyList())

  private fun save(c: Context, list: List<MercyPerson>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("id", it.id).put("ad", it.name).put("vefat", it.died).put("fatiha", it.fatiha).put("yasin", it.yasin).put("ihlas", it.ihlas)) }
    sp(c).edit().putString(KEY, a.toString()).apply()
    _version.value++
  }

  /** [id] null: yeni kişi. Okunanların sayısı düzenlemede korunur. */
  @Synchronized
  fun put(c: Context, id: String?, name: String, died: String) {
    val n = name.trim().take(MAX_NAME)
    if (n.isEmpty()) return
    val list = all(c)
    save(c, if (id == null) list + MercyPerson(java.util.UUID.randomUUID().toString(), n, died)
    else list.map { if (it.id == id) it.copy(name = n, died = died) else it })
  }

  @Synchronized
  fun remove(c: Context, id: String) = save(c, all(c).filter { it.id != id })

  /** [ids] null: herkes için. [n] -1: geri al. */
  @Synchronized
  fun record(c: Context, ids: Set<String>?, deed: MercyDeed, n: Int = 1) = save(c, all(c).map {
    if (ids != null && it.id !in ids) it
    else when (deed) {
      MercyDeed.FATIHA -> it.copy(fatiha = (it.fatiha + n).coerceAtLeast(0))
      MercyDeed.YASIN -> it.copy(yasin = (it.yasin + n).coerceAtLeast(0))
      MercyDeed.IHLAS -> it.copy(ihlas = (it.ihlas + n).coerceAtLeast(0))
    }
  })

  /** Vefatının kaçıncı yıl dönümü; o gün yıl dönümü değilse null. 29 Şubat, artık olmayan yıllarda 28 Şubat'ta anılır. */
  fun anniversary(p: MercyPerson, day: Calendar): Int? {
    if (p.died.length != 10) return null
    val d = runCatching { DayKey.parse(p.died) }.getOrNull() ?: return null
    val years = day.get(Calendar.YEAR) - d.get(Calendar.YEAR)
    if (years < 1 || day.get(Calendar.MONTH) != d.get(Calendar.MONTH)) return null
    val dom = minOf(d.get(Calendar.DAY_OF_MONTH), day.getActualMaximum(Calendar.DAY_OF_MONTH))
    return years.takeIf { day.get(Calendar.DAY_OF_MONTH) == dom }
  }

  internal fun event(people: List<MercyPerson>, day: Calendar, holyTitle: String?, thursday: Boolean): MercyEvent? {
    if (people.isEmpty()) return null
    people.filter { anniversary(it, day) != null }.takeIf { it.isNotEmpty() }?.let { return MercyEvent(MercyEvent.Kind.ANNIVERSARY, it) }
    if (holyTitle != null) return MercyEvent(MercyEvent.Kind.HOLY, people, holyTitle)
    if (thursday && day.get(Calendar.DAY_OF_WEEK) == Calendar.THURSDAY) return MercyEvent(MercyEvent.Kind.THURSDAY, people)
    return null
  }

  /** O günün anma sebebi: önce yıl dönümü, sonra kandil/arefe, sonra perşembe akşamı. */
  fun eventFor(c: Context, day: Calendar, thursday: Boolean): MercyEvent? {
    val people = all(c)
    if (people.isEmpty()) return null
    val holy = IslamicDays.forYear(day.get(Calendar.YEAR))[DayKey.of(day)]?.title?.split(" • ")
      ?.firstOrNull { it.endsWith("Kandili") || it == "Kadir Gecesi" || it.endsWith("Arefesi") }
    return event(people, day, holy, thursday)
  }

  /** "Babam, Ayşe teyzem ve 2 kişi" */
  fun names(people: List<MercyPerson>): String {
    val head = people.take(2).joinToString(", ") { it.name }
    val rest = people.size - 2
    return if (rest > 0) head + com.example.i18n.tx(" ve $rest kişi", " and $rest more") else head
  }

  /** Bildirimde ve ana sayfa kartında aynı metin: başlık, açıklama. */
  fun text(e: MercyEvent, day: Calendar): Pair<String, String> = when (e.kind) {
    MercyEvent.Kind.ANNIVERSARY -> {
      val one = e.people.singleOrNull()
      if (one != null) one.name to anniversary(one, day)!!.let { n ->
        com.example.i18n.tx("Vefatının $n. yıl dönümü. Bugün bir Fâtiha okumak ister misin?", "$n ${if (n == 1) "year" else "years"} since their passing. Would you like to recite a Fatiha today?") }
      else names(e.people) to com.example.i18n.tx("Bugün vefatlarının yıl dönümü. Bir Fâtiha okumak ister misin?", "Today marks the anniversary of their passing. Would you like to recite a Fatiha?")
    }
    MercyEvent.Kind.HOLY -> com.example.i18n.tx(e.title, "A blessed day") to
      com.example.i18n.tx("${names(e.people)} için bir Fâtiha okumak ister misin?", "Would you like to recite a Fatiha for ${names(e.people)}?")
    MercyEvent.Kind.THURSDAY -> com.example.i18n.tx("Cuma gecesi", "Friday eve") to
      com.example.i18n.tx("${names(e.people)} için bir Fâtiha okumak ister misin?", "Would you like to recite a Fatiha for ${names(e.people)}?")
  }
}
