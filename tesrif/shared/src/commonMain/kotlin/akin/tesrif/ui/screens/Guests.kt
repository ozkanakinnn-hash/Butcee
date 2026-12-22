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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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

private enum class Show { ALL, YES, NO, WAIT, UNSENT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestsTab(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  val cers = e.invite.sorted; val all = remember(e.guests, e.replies) { people(e) }
  var cer by rememberSaveable { mutableStateOf(e.invite.mainCeremony?.id.orEmpty()) }; if (cers.none { it.id == cer }) cer = cers.firstOrNull()?.id.orEmpty()
  var show by rememberSaveable { mutableStateOf(Show.ALL) }; var group by rememberSaveable { mutableStateOf("") }; var find by rememberSaveable { mutableStateOf("") }
  var adding by remember { mutableStateOf(false) }
  // Yeni yanıtlar bu açılışta işaretli kalır, sekmeden çıkınca okunmuş sayılır
  val since = remember { e.seenAt }
  DisposableEffect(e.code) { onDispose { app.seen(e.code) } }
  val list = all.filter { p ->
    (when (show) { Show.ALL -> true; Show.YES -> p.answer(cer) == true; Show.NO -> p.answer(cer) == false; Show.WAIT -> p.answer(cer) == null; Show.UNSENT -> p.guest != null && p.guest.sentAt == null && !p.answered }) &&
      (group.isEmpty() || p.guest?.group == group) && (find.isBlank() || p.name.contains(find.trim(), ignoreCase = true))
  }.sortedWith(compareByDescending<Person> { (it.reply?.at ?: 0) > since }.thenBy { sortKey(it.name) })
  val t = tally(all, cer)
  Column(Modifier.fillMaxSize()) {
    PullToRefreshBox(app.refreshing, { app.refresh(e.code) }, Modifier.weight(1f)) {
      LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
          Column(Modifier.padding(horizontal = Gutter), Arrangement.spacedBy(12.dp)) {
            if (cers.size > 1) Choices { cers.forEach { Choice(it.name.ifBlank { s.noName }, it.id == cer, { cer = it.id }) } }
            if (all.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
              Column(Modifier.weight(1.3f).semantics(mergeDescendants = true) {}) {
                Text(t.coming.toString(), Modifier.testTag("coming"), style = type.hero.copy(fontSize = type.hero.fontSize * 1.5f, lineHeight = type.hero.lineHeight * 1.4f), color = c.teal)
                Text(s.comingPeople, style = type.strong, color = c.ink)
                if (t.kids > 0) Help(s.split(t.adults, t.kids))
              }
              Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) { listOf(t.waiting to s.waitingFor, t.declined to s.declined).forEach { (n, l) -> Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) { Text("$n", style = type.strong, color = c.ink); Text(l, style = type.body, color = c.muted) } } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Help(if (e.published == null) s.afterPublish else s.updated(if (e.fetchedAt == 0L) "–" else timeText(dateTimeOf(e.fetchedAt).time, s.en)), Modifier.weight(1f))
              if (e.published != null) IconAction(Icons.refresh, s.refresh, { app.refresh(e.code) }, Modifier.testTag("refresh"), c.narText, !app.refreshing)
            }
            if (all.size > 7) Field(s.search, find, { find = it }, trailing = { Icon(Icons.search, null, Modifier.size(20.dp), c.muted) }, caps = KeyboardCapitalization.Words)
          }
        }
        if (all.isEmpty()) item { Empty(s.guestsEmpty, s.guestsEmptyText) }
        else item {
          Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gutter, vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
            listOf(Show.ALL to s.filterAll, Show.YES to s.coming, Show.WAIT to s.waiting, Show.NO to s.notComing, Show.UNSENT to s.unsent).forEach { (k, l) -> Choice(l, show == k, { show = k }, Modifier.testTag("show_${k.name.lowercase()}")) }
            e.guests.map { it.group }.filter { it.isNotEmpty() }.distinct().sorted().forEach { g -> Choice(g, group == g, { group = if (group == g) "" else g }) }
          }
        }
        if (all.isNotEmpty() && list.isEmpty()) item { Help(s.noMatch, Modifier.padding(horizontal = Gutter, vertical = 16.dp)) }
        items(list, key = { it.key }) { PersonRow(e, it, cer, (it.reply?.at ?: 0) > since) }
      }
    }
    PrimaryButton(s.addGuests, { adding = true }, Modifier.padding(horizontal = Gutter, vertical = 10.dp).fillMaxWidth().testTag("add_guests"), Icons.plus)
  }
  if (adding) Sheet({ adding = false }, s.addGuests) {
    Group {
      LinkRow(Icons.people, s.fromContacts, null, { adding = false; app.platform.pickContacts { app.message = app.s.added(app.addGuests(e.code, it)) } }, Modifier.testTag("contacts")); Line()
      LinkRow(Icons.text, s.pasteList, null, { adding = false; app.open(Route.Paste(e.code)) }, Modifier.testTag("paste")); Line()
      LinkRow(Icons.person, s.addOne, null, { adding = false; app.open(Route.GuestPage(e.code, null)) }, Modifier.testTag("add_one"))
    }
  }
}
/** Türkçe alfabe sırası (ç, ğ, ı, ö, ş, ü yerinde). */
fun sortKey(n: String): String = n.lowercase().map { ch -> when (ch) { 'ç' -> "c~"; 'ğ' -> "g~"; 'ı' -> "h~"; 'ö' -> "o~"; 'ş' -> "s~"; 'ü' -> "u~"; else -> ch.toString() } }.joinToString("")

@Composable
private fun PersonRow(e: Event, p: Person, cer: String, isNew: Boolean) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current; val a = p.answer(cer)
  Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button) { app.open(Route.GuestPage(e.code, p.key)) }.padding(start = Gutter, end = 8.dp, top = 8.dp, bottom = 8.dp).testTag("person"), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) { if (isNew) Box(Modifier.padding(end = 7.dp).size(9.dp).clip(Shape.pill).background(c.nar)); Text(p.name, style = type.strong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
      val more = listOfNotNull(if (p.guest == null) s.fromLink else null, p.guest?.group?.ifEmpty { null }, e.tables.find { it.id == p.guest?.table }?.name, if (a == null && p.guest != null) (if (p.guest.sentAt != null) s.sent else s.unsent) else null, p.reply?.note?.ifEmpty { null }).joinToString(" · ")
      if (more.isNotEmpty()) Text(more, style = type.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (a == true) Badge("${s.coming} · ${p.heads}", c.teal, c.tealSoft) else if (a == false) Badge(s.notComing, c.muted, c.soft)
    if (a == null && p.guest != null) IconAction(Icons.send, s.sendTo(p.name), { app.send(e.code, p.guest.token) }, Modifier.testTag("send"), c.narText, !app.busy)
    else Icon(Icons.chevron, null, Modifier.padding(horizontal = 14.dp).size(20.dp), c.muted)
  }
}

@Composable
fun PasteScreen(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; var text by rememberSaveable { mutableStateOf("") }; val found = remember(text) { parseGuests(text) }
  Page(s.pasteList, app::back) {
    Help(s.pasteText)
    Field(s.addGuests, text, { text = it }, max = 60_000, lines = 8, hint = s.pasteHint, caps = KeyboardCapitalization.Words, tag = "paste_field")
    if (text.isNotBlank()) Help(s.found(found.size))
    PrimaryButton(s.addN(found.size), { app.message = s.added(app.addGuests(e.code, found)); app.back() }, Modifier.fillMaxWidth().testTag("paste_add"), enabled = found.isNotEmpty())
  }
}

/** [key] boşsa yeni davetli. */
@Composable
fun GuestScreen(e: Event, key: String?) {
  val app = LocalApp.current; val s = LocalStrings.current
  if (key == null) {
    var name by rememberSaveable { mutableStateOf("") }; var phone by rememberSaveable { mutableStateOf("") }; var group by rememberSaveable { mutableStateOf("") }
    Page(s.newGuest, app::back) {
      Field(s.name, name, { name = it }, caps = KeyboardCapitalization.Words, tag = "guest_name")
      Field("${s.phone} (${s.optional})", phone, { phone = it }, max = 24, keyboard = KeyboardType.Phone, hint = "0532 000 00 00")
      Groups(e, group) { group = it }
      PrimaryButton(s.add, {
        val n = app.addGuests(e.code, listOf(name to phone)); app.message = s.added(n)
        if (n > 0) { app.event(e.code)!!.guests.last().let { g -> if (group.isNotBlank()) app.guest(e.code, g.token) { it.copy(group = group.trim()) } }; name = ""; phone = "" }
      }, Modifier.fillMaxWidth().testTag("guest_add"), enabled = name.isNotBlank())
    }
    return
  }
  val p = people(e).find { it.key == key } ?: return
  GuestDetail(e, p)
}

@Composable
private fun Groups(e: Event, value: String, set: (String) -> Unit) {
  val s = LocalStrings.current
  Field("${s.group} (${s.optional})", value, set, max = 30)
  Choices { (e.guests.map { it.group } + s.groupHints).filter { it.isNotEmpty() }.distinct().take(8).forEach { g -> Choice(g, g == value, { set(if (g == value) "" else g) }) } }
}

@Composable
private fun GuestDetail(e: Event, p: Person) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current; val g = p.guest; var ask by remember { mutableStateOf(false) }
  fun set(f: (Guest) -> Guest) { if (g != null) app.guest(e.code, g.token, f) }
  Page(p.name, app::back) {
    if (g == null) { Help(s.fromLink); PrimaryButton(s.addToList, { val rid = p.reply!!.rid; app.adopt(e.code, rid); app.back() }, Modifier.fillMaxWidth().testTag("adopt"), Icons.plus) }
    else {
      PrimaryButton(s.sendPersonal, { app.send(e.code, g.token) }, Modifier.fillMaxWidth().testTag("send_personal"), Icons.send, !app.busy)
      if (e.links[g.token] == g.name && e.open) QuietButton(s.copyPersonal, { app.platform.copy(app.link(e, g)); app.message = s.copied }, Modifier.fillMaxWidth(), Icons.link)
    }
    Head(s.answer)
    if (p.reply != null) {
      Help(s.answeredOnline)
      Group {
        e.invite.sorted.forEachIndexed { n, x -> if (n > 0) Line(); Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) { Text(x.name, Modifier.weight(1f), style = type.strong, color = c.ink)
          when (p.answer(x.id)) { true -> Badge(s.coming, c.teal, c.tealSoft); false -> Badge(s.notComing, c.muted, c.soft); null -> Badge(s.waiting, c.muted, c.soft) } } }
        if (p.comes) { Line(); Text(s.split(p.adults, p.kids), Modifier.padding(16.dp, 12.dp), style = type.body, color = c.ink) }
        if (p.reply.note.isNotEmpty()) { Line(); Text(p.reply.note, Modifier.padding(16.dp, 12.dp), style = type.body, color = c.ink) }
      }
    } else if (g != null) {
      Help(s.manualAnswer)
      e.invite.sorted.forEach { x ->
        if (e.invite.cers.size > 1) Text(x.name, style = type.strong, color = c.ink)
        Choices { listOf(true to s.coming, false to s.notComing, null to s.notAnswered).forEach { (v, l) -> Choice(l, g.manual[x.id] == v, { set { it.copy(manual = if (v == null) it.manual - x.id else it.manual + (x.id to v)) } }, Modifier.testTag("manual_${x.id}_$v")) } }
      }
      Column { Stepper(s.adults, g.adults, 1..30, { n -> set { it.copy(adults = n) } }); Stepper(s.kids, g.kids, 0..30, { n -> set { it.copy(kids = n) } }) }
    }
    if (g != null) {
      Field(s.name, g.name, { v -> set { it.copy(name = v) } }, caps = KeyboardCapitalization.Words)
      Field(s.phone, g.phone, { v -> set { it.copy(phone = v) } }, max = 24, keyboard = KeyboardType.Phone, hint = "0532 000 00 00")
      Groups(e, g.group) { v -> set { it.copy(group = v) } }
      if (e.tables.isNotEmpty()) { Head(s.table); Choices { Choice(s.noTable, g.table == null, { set { it.copy(table = null) } }); e.tables.forEach { t -> Choice(t.name, g.table == t.id, { set { it.copy(table = t.id) } }) } } }
    }
    TextAction(if (g == null) s.delete else s.removeGuest, { ask = true }, Modifier.testTag("remove_guest"), icon = Icons.trash)
  }
  if (ask) Confirm(s.removeGuestAsk, s.removeGuestText, s.delete, { ask = false; app.removePerson(e.code, g?.token, p.reply?.rid) }, { ask = false })
}
