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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen() {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(start = Gutter, end = 6.dp, top = 6.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
      Icon(Icons.bow, null, Modifier.size(28.dp), c.narText)
      Text(s.app, Modifier.weight(1f), style = type.title, color = c.narText)
      IconAction(Icons.gear, s.settings, { app.open(Route.Settings) }, Modifier.testTag("settings"))
    }
    if (app.events.isEmpty()) Welcome()
    else {
      LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Gutter, 12.dp, Gutter, 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(app.events, key = { it.code }) { EventRow(it) } }
      PrimaryButton(s.newInvite, { app.open(Route.New) }, Modifier.navigationBarsPadding().padding(horizontal = Gutter, vertical = 12.dp).fillMaxWidth().testTag("new_event"), Icons.plus)
    }
  }
}

@Composable
private fun Welcome() {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
    val today = dateOf(nowMillis())
    // Gerçek tasarımlarla örnek davetiyeler
    val samples = remember(s) {
      fun one(type: String, design: String, a: String, b: String) = eventType(type).let { t -> Invite(type = type, a = a, b = b, lead = t.lead(s.en), msg = t.messages(s.en).first(), design = design, lang = if (s.en) "en" else "tr", cers = listOf(Ceremony("a", t.ceremony(s.en), stamp(dueDate(today, -120), kotlinx.datetime.LocalTime(19, 30))))) }
      listOf(one("nisan", "sakayik", "Elif", "Kerem"), one("kina", "kina", "Zeynep", ""), one("dugun", "kemer-gul", "Defne", "Mert"))
    }
    Box(Modifier.padding(top = 26.dp).height(300.dp).fillMaxWidth(), Alignment.Center) {
      samples.forEachIndexed { n, i ->
        val side = when (n) { 0 -> -1; 1 -> 1; else -> 0 }
        InviteCard(i, app.design(i.design), null, Modifier.offset(x = (side * 82).dp, y = if (side == 0) 0.dp else 14.dp).rotate(side * 7f).height(if (side == 0) 290.dp else 250.dp).shadow(if (side == 0) 10.dp else 4.dp, Shape.card).clip(Shape.card), thumb = true)
      }
    }
    Empty(s.homeEmpty, s.homeEmptyText) {
      Spacer(Modifier.height(6.dp))
      PrimaryButton(s.start, { app.open(Route.New) }, Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("new_event"))
      if (app.user.session?.email == null) TextAction(s.haveAccount, { app.open(Route.Account) }, color = c.ink)
    }
  }
}

@Composable
fun StatusBadge(e: Event) {
  val s = LocalStrings.current; val c = LocalPalette.current
  when (LocalApp.current.status(e)) {
    Status.DRAFT -> Badge(s.draft, c.muted, c.soft); Status.LIVE -> Badge(s.live, c.teal, c.tealSoft); Status.CHANGED -> Badge(s.changed, c.warn, c.soft)
  }
}
@Composable fun eventTitle(i: Invite): String { val s = LocalStrings.current; return i.names.joinToString(" ${s.and} ").ifEmpty { s.noName } }

@Composable
private fun EventRow(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  val at = parseLocal(e.invite.mainCeremony?.start)
  Row(Modifier.fillMaxWidth().clip(Shape.panel).background(c.surface).border(1.dp, c.line, Shape.panel).clickable(role = Role.Button) { app.openEvent(e.code) }.padding(12.dp).testTag("event"), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
    InviteCard(e.invite, app.design(e.invite.design), rememberCover(e), Modifier.width(84.dp).clip(Shape.card), thumb = true)
    Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
      Text(eventType(e.invite.type).name(s.en), style = type.label, color = c.narText)
      Text(eventTitle(e.invite), style = type.section, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
      Text(at?.let { dateText(it.date, s.en) + " · " + s.daysLeft(daysTo(dateOf(nowMillis()), it.date)) } ?: s.noDate, style = type.small, color = c.muted)
      FlowRow(Modifier.padding(top = 3.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) { StatusBadge(e); app.fresh(e).let { if (it > 0) Badge(s.newReplies(it), c.onNar, c.nar) } }
    }
  }
}

@Composable
fun NewScreen() {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  Column {
    TopBar(s.chooseType, app::back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(Gutter, 8.dp, Gutter, 40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      items(EVENT_TYPES, key = { it.id }) { t ->
        Row(Modifier.fillMaxWidth().heightIn(min = 92.dp).clip(Shape.panel).background(c.surface).border(1.dp, c.line, Shape.panel).clickable(role = Role.Button) { app.create(t.id, dateOf(nowMillis())) }.testTag("type_${t.id}"), verticalAlignment = Alignment.CenterVertically) {
          InviteCard(remember { Invite() }, app.design(t.design), null, Modifier.width(52.dp), thumb = true)
          Text(t.name(s.en), Modifier.padding(12.dp), style = type.strong, color = c.ink)
        }
      }
    }
  }
}
