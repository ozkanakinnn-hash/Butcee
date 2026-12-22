package akin.tesrif.model

import kotlinx.serialization.Serializable

/** Davet sayfasına giden veri (web/public/app.js aynı alan adlarını okur). Alan adı değiştirme; yeni alana varsayılan değer ver. */
@Serializable data class Ceremony(val id: String, val name: String = "", val start: String, val end: String? = null, val venue: String = "", val addr: String = "", val map: String = "")
@Serializable data class Iban(val no: String = "", val name: String = "")
@Serializable data class Contact(val name: String = "", val tel: String = "")

@Serializable data class Invite(
  val v: Int = 1, val type: String = "diger", val a: String = "", val b: String = "", val lead: String = "", val fam1: String = "", val fam2: String = "", val msg: String = "",
  val design: String = "sade", val lang: String = "tr", val tz: String = "Europe/Istanbul",
  /** Saatler etkinliğin yerindeki saattir: 2027-06-12T19:30 */
  val cers: List<Ceremony> = emptyList(), val main: String = "",
  val rsvp: Boolean = true, val kids: Boolean = true, val deadline: String? = null,
  val iban: Iban? = null, val album: String = "", val contact: Contact? = null, val cover: Boolean = false,
) {
  val mainCeremony: Ceremony? get() = cers.find { it.id == main } ?: cers.firstOrNull()
  val sorted: List<Ceremony> get() = cers.sortedBy { it.start }
  val names: List<String> get() = listOf(a, b).map { it.trim() }.filter { it.isNotEmpty() }
}

/** [token] davetlinin kişisel bağlantısındaki anahtardır; yanıtı bununla eşleşir. */
@Serializable data class Guest(
  val token: String, val name: String, val phone: String = "", val group: String = "", val table: String? = null,
  /** Ev sahibinin elle girdiği yanıt (telefonda söyleyenler için); tören kimliği → geliyor mu */
  val manual: Map<String, Boolean> = emptyMap(), val adults: Int = 1, val kids: Int = 0, val sentAt: Long? = null,
  /** Genel bağlantıdan gelip listeye eklenen yanıtın kimliği */
  val rid: String? = null,
)

@Serializable data class Reply(val rid: String, val name: String, val a: Map<String, Boolean> = emptyMap(), val n: Int = 0, val k: Int = 0, val note: String = "", val g: String? = null, val at: Long = 0)
/** [before]: ana törenden kaç gün önce yapılmalı; tarih değişince son gün de kayar. */
@Serializable data class Todo(val id: String, val text: String, val done: Boolean = false, val before: Int? = null)
@Serializable data class Expense(val id: String, val name: String, val planned: Long = 0, val paid: Long = 0)
@Serializable data class Table(val id: String, val name: String, val seats: Int = 10)

@Serializable data class Event(
  val code: String, val invite: Invite, val guests: List<Guest> = emptyList(), val replies: List<Reply> = emptyList(),
  val todos: List<Todo> = emptyList(), val expenses: List<Expense> = emptyList(), val tables: List<Table> = emptyList(), val budget: Long = 0,
  /** Son yayımlanan davet verisi; boşsa hiç yayımlanmadı */
  val published: String? = null, val open: Boolean = false, val owner: String? = null, val coverRev: Int = 0, val coverSent: Int = 0,
  /** Sunucuya yazılmış kişisel bağlantılar: anahtar → ad */
  val links: Map<String, String> = emptyMap(),
  val seenAt: Long = 0, val fetchedAt: Long = 0, val changedAt: Long = 0,
  /** Hesaba en son kaydedilen [changedAt]; sıfırsa hiç eşitlenmedi */
  val syncedAt: Long = 0,
)

@Serializable data class Settings(val language: String? = null, val dark: Boolean? = null, val reduceMotion: Boolean = false, val currency: String = "₺")
@Serializable data class Session(val uid: String, val refresh: String, val email: String? = null)
@Serializable data class UserState(val settings: Settings = Settings(), val events: List<Event> = emptyList(), val session: Session? = null)

/** designs.json satırı; tools/build_designs.py üretir, web sayfası da aynı dosyayı kullanır. */
@Serializable data class Design(
  val id: String, val tr: String, val en: String, val types: List<String>, val ink: String, val sub: String, val btn: String, val btnInk: String, val bg: String,
  val font: String, val box: List<Float>, val slot: List<Float>? = null,
) { fun name(english: Boolean) = if (english) en else tr }
