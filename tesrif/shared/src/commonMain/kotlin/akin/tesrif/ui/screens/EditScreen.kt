package akin.tesrif.ui.screens

import akin.tesrif.LocalApp
import akin.tesrif.Route
import akin.tesrif.Section
import akin.tesrif.Status
import akin.tesrif.Tab
import akin.tesrif.i18n.LocalStrings
import akin.tesrif.logic.*
import akin.tesrif.model.*
import akin.tesrif.ui.parts.*
import akin.tesrif.ui.theme.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

@Composable
fun EditScreen(e: Event, x: Section) {
  val app = LocalApp.current; val s = LocalStrings.current
  val title = when (x) { Section.NAMES -> s.names; Section.PLACE -> s.place; Section.REPLY -> s.reply; Section.GIFT -> s.gift; Section.ALBUM -> s.album; Section.CONTACT -> s.contact }
  Page(title, app::back, { TextAction(s.done, app::back, Modifier.testTag("done")) }) {
    when (x) { Section.NAMES -> Names(e); Section.PLACE -> Places(e); Section.REPLY -> ReplySettings(e); Section.GIFT -> Gift(e); Section.ALBUM -> Album(e); Section.CONTACT -> ContactForm(e) }
  }
}

/** Yurt dışındaki etkinlikler için sık kullanılan saat dilimleri. */
private val ZONES = listOf("Europe/Istanbul" to ("Türkiye" to "Türkiye"), "Europe/Berlin" to ("Almanya, Fransa, Hollanda" to "Germany, France, Netherlands"), "Europe/London" to ("Birleşik Krallık" to "United Kingdom"), "Asia/Baku" to ("Azerbaycan" to "Azerbaijan"), "America/New_York" to ("ABD (doğu)" to "USA (Eastern)"), "America/Los_Angeles" to ("ABD (batı)" to "USA (Pacific)"))

@Composable
private fun Names(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val i = e.invite; val t = eventType(i.type); val en = i.lang == "en"
  fun set(f: (Invite) -> Invite) = app.invite(e.code, f)
  val words = KeyboardCapitalization.Words
  Field(if (t.pair) s.name1 else s.nameOne, i.a, { v -> set { it.copy(a = v) } }, max = 60, caps = words, tag = "name_a")
  if (t.pair) Field(s.name2, i.b, { v -> set { it.copy(b = v) } }, max = 60, caps = words, tag = "name_b")
  Field(s.lead, i.lead, { v -> set { it.copy(lead = v) } }, max = 80)
  Field(s.messageText, i.msg, { v -> set { it.copy(msg = v) } }, max = 400, lines = 3, tag = "msg")
  var open by remember { mutableStateOf(false) }
  TextAction(s.readyTexts, { open = true }, Modifier.testTag("ready_texts"))
  if (t.pair || i.fam1.isNotEmpty() || i.type in listOf("kina", "sunnet")) {
    Field("${s.family1} (${s.optional})", i.fam1, { v -> set { it.copy(fam1 = v) } }, max = 60, hint = s.familyHint, caps = words)
    Field("${s.family2} (${s.optional})", i.fam2, { v -> set { it.copy(fam2 = v) } }, max = 60, caps = words)
  }
  Head(s.inviteLanguage)
  Choices { listOf("tr" to "Türkçe", "en" to "English").forEach { (l, n) -> Choice(n, i.lang == l, {
    // Hazır metin değiştirilmemişse öbür dildeki karşılığına geçer
    set { v -> val was = v.lang == "en"; val to = l == "en"; val m = t.messages(was).indexOf(v.msg)
      v.copy(lang = l, lead = if (v.lead == t.lead(was)) t.lead(to) else v.lead, msg = if (m >= 0) t.messages(to)[m] else v.msg, cers = v.cers.map { if (it.name == t.ceremony(was)) it.copy(name = t.ceremony(to)) else it }) }
  }, Modifier.testTag("lang_$l")) } }
  if (open) Sheet({ open = false }, s.readyTexts) {
    Group { t.messages(en).forEachIndexed { n, m -> if (n > 0) Line(); Text(m, Modifier.fillMaxWidth().clickable(role = Role.Button) { set { it.copy(msg = m) }; open = false }.padding(16.dp), style = LocalType.current.body, color = c.ink) } }
  }
}

@Composable
private fun Places(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val i = e.invite; val today = dateOf(nowMillis())
  var pick by remember { mutableStateOf<Pair<String, String>?>(null) }
  i.cers.forEach { x ->
    fun set(f: (Ceremony) -> Ceremony) = app.ceremony(e.code, x.id, f)
    val at = parseLocal(x.start); val end = parseLocal(x.end)
    Field(s.ceremonyName, x.name, { v -> set { it.copy(name = v) } }, max = 40)
    PickField(s.date, at?.let { dateText(it.date, s.en) }, s.chooseDate, { pick = x.id to "date" }, Modifier.testTag("pick_date"))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      PickField(s.startTime, at?.let { timeText(it.time, s.en) }, s.chooseTime, { pick = x.id to "start" }, Modifier.weight(1f).testTag("pick_start"), null)
      PickField(s.endTime, end?.let { timeText(it.time, s.en) }, s.optional, { pick = x.id to if (at == null) "date" else "end" }, Modifier.weight(1f), null)
    }
    Field(s.venue, x.venue, { v -> set { it.copy(venue = v) } }, tag = "venue")
    Field(s.address, x.addr, { v -> set { it.copy(addr = v) } }, max = 200, lines = 2)
    Field("${s.mapLink} (${s.optional})", x.map, { v -> set { it.copy(map = v.trim()) } }, max = 500, keyboard = KeyboardType.Uri, help = s.mapHint, error = if (x.map.isNotEmpty() && !app.isHttps(x.map)) s.badLink else null)
    if (i.cers.size > 1) {
      Toggle(s.mainCeremony, i.mainCeremony?.id == x.id, { on -> if (on) app.invite(e.code) { it.copy(main = x.id) } })
      TextAction(s.removeCeremony, { app.invite(e.code) { v -> v.copy(cers = v.cers.filter { it.id != x.id }) } }, icon = Icons.trash)
    }
    Line()
  }
  if (i.cers.size < 6) QuietButton(s.addCeremony, { app.invite(e.code) { it.copy(cers = it.cers + Ceremony(newCode(6), "", ""), main = it.mainCeremony?.id.orEmpty()) } }, Modifier.fillMaxWidth().testTag("add_ceremony"), Icons.plus)
  Help(s.ceremoniesText)
  Head(s.timeZone)
  Choices { ZONES.forEach { (z, n) -> Choice(if (s.en) n.second else n.first, i.tz == z, { app.invite(e.code) { it.copy(tz = z) } }) } }

  pick?.let { (id, what) ->
    val x = i.cers.find { it.id == id } ?: return@let; val at = parseLocal(x.start); val close = { pick = null }
    fun set(f: (Ceremony) -> Ceremony) = app.ceremony(e.code, id, f)
    when (what) {
      "date" -> DateSheet(s.date, at?.date, today, { d -> if (d != null) set { v -> val old = parseLocal(v.start); val end = parseLocal(v.end)
        v.copy(start = stamp(d, old?.time ?: LocalTime(eventType(i.type).hour, 0)), end = end?.let { endStamp(d, old?.time, it.time) }) } }, close)
      "start" -> TimeSheet(s.startTime, at?.time ?: LocalTime(eventType(i.type).hour, 0), { t -> if (t != null) set { v -> val d = at?.date ?: dueDate(today, -30); v.copy(start = stamp(d, t), end = parseLocal(v.end)?.let { endStamp(d, t, it.time) }) } }, close)
      "end" -> TimeSheet(s.endTime, parseLocal(x.end)?.time ?: at?.time?.let { LocalTime((it.hour + 4) % 24, it.minute) }, { t -> set { v -> v.copy(end = t?.let { endStamp(at!!.date, at.time, it) }) } }, close, s.noEnd)
    }
  }
}
/** Bitiş başlangıçtan erkense ertesi gündür (düğün 19.00–01.00). */
fun endStamp(d: LocalDate, start: LocalTime?, end: LocalTime): String = stamp(if (start != null && end <= start) dueDate(d, -1) else d, end)

@Composable
private fun ReplySettings(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val i = e.invite; var pick by remember { mutableStateOf(false) }
  Toggle(s.takeReplies, i.rsvp, { v -> app.invite(e.code) { it.copy(rsvp = v) } }, Modifier.testTag("rsvp"), s.takeRepliesText)
  if (i.rsvp) {
    Toggle(s.askKids, i.kids, { v -> app.invite(e.code) { it.copy(kids = v) } })
    PickField(s.deadline, i.deadline?.let { dateText(LocalDate.parse(it), s.en) }, s.noDeadline, { pick = true }, Modifier.testTag("deadline"))
  }
  if (pick) DateSheet(s.deadline, i.deadline?.let(LocalDate::parse) ?: parseLocal(i.mainCeremony?.start)?.let { dueDate(it.date, 14) }, dateOf(nowMillis()), { d -> app.invite(e.code) { it.copy(deadline = d?.toString()) } }, { pick = false }, s.clear)
}

@Composable
private fun Gift(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val g = e.invite.iban ?: Iban()
  Help(s.giftText)
  Field(s.ibanNo, g.no, { v -> app.invite(e.code) { it.copy(iban = g.copy(no = v.uppercase())) } }, max = 42, keyboard = KeyboardType.Ascii, hint = "TR00 0000 0000 0000 0000 0000 00", error = if (g.no.filter { !it.isWhitespace() }.length >= 15 && !ibanValid(g.no)) s.badIban else null, tag = "iban")
  Field(s.ibanHolder, g.name, { v -> app.invite(e.code) { it.copy(iban = g.copy(name = v)) } }, caps = KeyboardCapitalization.Words)
  if (g.no.isNotEmpty() || g.name.isNotEmpty()) TextAction(s.clear, { app.invite(e.code) { it.copy(iban = null) } }, icon = Icons.trash)
}

@Composable
private fun Album(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val a = e.invite.album
  Help(s.albumText)
  Field(s.albumLink, a, { v -> app.invite(e.code) { it.copy(album = v.trim()) } }, max = 500, keyboard = KeyboardType.Uri, hint = "https://photos.app.goo.gl/…", error = if (a.isNotEmpty() && !app.isHttps(a)) s.badLink else null, tag = "album")
  QuietButton(s.openGooglePhotos, { app.platform.openUrl("https://photos.google.com/albums") }, Modifier.fillMaxWidth())
  if (app.isHttps(a)) {
    QrCode(a, Modifier.align2().size(200.dp))
    QuietButton(s.albumQr, { app.platform.shareFile("album-qr.png", "image/png", app.platform.encode(qrImage(a), false)) }, Modifier.fillMaxWidth(), Icons.share)
  }
}
private fun Modifier.align2() = this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally)

@Composable
private fun ContactForm(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val k = e.invite.contact ?: Contact()
  Help(s.contactText)
  Field(s.name, k.name, { v -> app.invite(e.code) { it.copy(contact = k.copy(name = v)) } }, caps = KeyboardCapitalization.Words)
  Field(s.phone, k.tel, { v -> app.invite(e.code) { it.copy(contact = k.copy(tel = v)) } }, max = 24, keyboard = KeyboardType.Phone, hint = "0532 000 00 00", error = if (k.tel.length > 8 && waNumber(k.tel) == null) s.badPhone else null, tag = "contact_tel")
  if (k.name.isNotEmpty() || k.tel.isNotEmpty()) TextAction(s.clear, { app.invite(e.code) { it.copy(contact = null) } }, icon = Icons.trash)
}
