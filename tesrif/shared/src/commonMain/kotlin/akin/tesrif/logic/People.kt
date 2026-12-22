package akin.tesrif.logic

import akin.tesrif.model.Event
import akin.tesrif.model.Guest
import akin.tesrif.model.Reply
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789" // karışan 0 O 1 l I yok
/** Tahmin edilemeyen kod: Uuid.random her platformda güvenli rastgelelik kullanır. */
@OptIn(ExperimentalUuidApi::class)
fun newCode(length: Int): String = buildString {
  while (length > this.length) Uuid.random().toByteArray().forEachIndexed { i, b -> val v = b.toInt() and 0xff; if (i != 6 && i != 8 && v < 224 && this.length < length) append(ALPHABET[v % 56]) }
}

/** Listedeki bir satır: davetli, varsa son yanıtı. Listede olmayıp yanıt verenlerin [guest] alanı boştur. */
data class Person(val guest: Guest?, val reply: Reply?) {
  val key get() = guest?.token ?: ("r" + reply!!.rid)
  val name get() = guest?.name ?: reply!!.name
  /** Davetlinin kendi yanıtı elle girilenin önündedir. */
  fun answer(ceremony: String): Boolean? = reply?.a?.get(ceremony) ?: guest?.manual?.get(ceremony)
  val answered get() = reply != null || !guest?.manual.isNullOrEmpty()
  val adults get() = reply?.n ?: guest?.adults ?: 0
  val kids get() = reply?.k ?: guest?.kids ?: 0
  val heads get() = adults + kids
  val comes get() = (reply?.a ?: guest?.manual ?: emptyMap()).values.any { it }
}

/** Yanıt, davetliye kişisel bağlantısından ya da elle eşleştirilen yanıt kimliğinden bağlanır. Aynı bağlantıdan birden çok yanıt gelirse (iki telefon) sonuncusu geçerlidir. */
fun people(e: Event): List<Person> {
  val sorted = e.replies.sortedBy { it.at }
  val byToken = sorted.filter { it.g != null }.associateBy { it.g }
  val byId = sorted.associateBy { it.rid }
  val tokens = e.guests.map { it.token }.toSet(); val rids = e.guests.mapNotNull { it.rid }.toSet()
  return e.guests.map { Person(it, byToken[it.token] ?: it.rid?.let(byId::get)) } + sorted.filter { (it.g == null || it.g !in tokens) && it.rid !in rids }.map { Person(null, it) }
}

data class Tally(val coming: Int, val adults: Int, val kids: Int, val declined: Int, val waiting: Int)
/** [coming] kişi sayısıdır (çocuklar dahil); [declined] ve [waiting] davetli sayısıdır. */
fun tally(people: List<Person>, ceremony: String): Tally {
  val yes = people.filter { it.answer(ceremony) == true }
  return Tally(yes.sumOf { it.heads }, yes.sumOf { it.adults }, yes.sumOf { it.kids }, people.count { it.answer(ceremony) == false }, people.count { it.answer(ceremony) == null })
}

/** wa.me için ülke kodlu numara; anlaşılmazsa null. */
fun waNumber(phone: String): String? {
  val d = phone.filter { it.isDigit() }
  val n = when {
    phone.trim().startsWith("+") -> d
    d.startsWith("00") -> d.drop(2)
    d.length == 11 && d.startsWith("05") -> "9$d"
    d.length == 10 && d.startsWith("5") -> "90$d"
    else -> d
  }
  return n.takeIf { it.length in 10..15 }
}

/** Yapıştırılan liste: her satırda bir davetli; ad ve telefon virgül, noktalı virgül, sekme ya da boşlukla ayrılabilir. */
fun parseGuests(text: String): List<Pair<String, String>> {
  val phone = Regex("""\+?\(?\d[\d\s().\-/]{7,}\d""")
  return text.lines().mapNotNull { raw ->
    val line = raw.trim().trimStart('-', '•', '*', ' ').replace(Regex("""^\d{1,3}[.)]\s+"""), "")
    val p = phone.find(line)?.value?.trim().orEmpty()
    val name = (if (p.isEmpty()) line else line.replace(p, " ")).replace(Regex("""[,;\t"|]+"""), " ").replace(Regex("""\s+"""), " ").trim().trim('-', ':').trim()
    if (name.isEmpty() || name.none { it.isLetter() }) null else name.take(80) to p
  }.distinct()
}

/** Excel'in Türkçe harfleri tanıması için başında BOM bulunur; formül sanılacak hücreler korunur. */
fun csv(rows: List<List<String>>): String = "\uFEFF" + rows.joinToString("\r\n") { r ->
  r.joinToString(";") { v -> val s = if (v.firstOrNull() in listOf('=', '+', '-', '@') && v.drop(1).any { !it.isDigit() && it != ' ' }) "'$v" else v; "\"" + s.replace("\"", "\"\"") + "\"" }
}

/** TR IBAN denetimi (mod 97); boşluklar önemsizdir. */
fun ibanValid(raw: String): Boolean {
  val s = raw.filter { !it.isWhitespace() }.uppercase()
  if (!Regex("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}").matches(s) || (s.startsWith("TR") && s.length != 26)) return false
  var m = 0
  for (ch in s.drop(4) + s.take(4)) { val v = if (ch.isDigit()) ch - '0' else ch - 'A' + 10; m = (if (v > 9) m * 100 + v else m * 10 + v) % 97 }
  return m == 1
}
