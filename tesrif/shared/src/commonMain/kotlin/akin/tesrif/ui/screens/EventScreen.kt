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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun EventScreen(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current
  var menu by remember { mutableStateOf(false) }; var ask by remember { mutableStateOf<String?>(null) }
  Column(Modifier.fillMaxSize()) {
    TopBar(eventTitle(e.invite), app::back) { IconAction(Icons.dots, s.more, { menu = true }, Modifier.testTag("more")) }
    Box(Modifier.weight(1f)) { when (app.tab) { Tab.INVITE -> InviteTab(e); Tab.GUESTS -> GuestsTab(e); Tab.PLAN -> PlanTab(e) } }
    Row(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().height(66.dp)) {
      listOf(Triple(Tab.INVITE, Icons.envelope, s.tabInvite), Triple(Tab.GUESTS, Icons.people, s.tabGuests), Triple(Tab.PLAN, Icons.checklist, s.tabPlan)).forEach { (tab, icon, label) ->
        val on = app.tab == tab
        Column(Modifier.weight(1f).fillMaxHeight().selectable(on, role = Role.Tab) { app.tab = tab }.testTag("tab_${tab.name.lowercase()}"), Arrangement.Center, Alignment.CenterHorizontally) {
          Box {
            Box(Modifier.clip(Shape.pill).background(if (on) c.narSoft else c.surface).padding(horizontal = 20.dp, vertical = 4.dp)) { Icon(icon, null, Modifier.size(23.dp), if (on) c.narText else c.muted) }
            if (tab == Tab.GUESTS && app.fresh(e) > 0) Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(Shape.pill).background(c.nar))
          }
          Text(label, Modifier.padding(top = 3.dp), style = LocalType.current.label, color = if (on) c.ink else c.muted, maxLines = 1)
        }
      }
    }
  }
  if (menu) Sheet({ menu = false }) {
    Group {
      LinkRow(Icons.image, s.filesTitle, null, { menu = false; app.open(Route.Share(e.code)) }, Modifier.testTag("files"), chevron = false); Line()
      LinkRow(Icons.copy, s.duplicate, null, { menu = false; app.duplicate(e.code) }, Modifier.testTag("duplicate"), chevron = false)
      if (e.guests.isNotEmpty() || e.replies.isNotEmpty()) { Line(); LinkRow(Icons.share, s.export, null, { menu = false; app.exportGuests(e.code) }, chevron = false) }
      if (e.open) { Line(); LinkRow(Icons.close, s.unpublish, null, { menu = false; ask = "off" }, Modifier.testTag("unpublish"), chevron = false) }
      Line(); LinkRow(Icons.trash, s.deleteEvent, null, { menu = false; ask = "delete" }, Modifier.testTag("delete_event"), chevron = false)
    }
  }
  when (ask) {
    "off" -> Confirm(s.unpublishAsk, s.unpublishText, s.unpublish, { ask = null; app.unpublish(e.code) }, { ask = null })
    "delete" -> Confirm(s.deleteEventAsk, s.deleteEventText, s.delete, { ask = null; app.delete(e.code) }, { ask = null })
  }
}

@Composable
private fun InviteTab(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  val i = e.invite; val missing = app.missing(i); val status = app.status(e)
  fun go(x: Section) = app.open(Route.Edit(e.code, x))
  Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Gutter), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
      InviteCard(i, app.design(i.design), rememberCover(e), Modifier.padding(top = 8.dp).widthIn(max = 280.dp).fillMaxWidth(.7f).shadow(8.dp, Shape.card).clip(Shape.card).clickable(role = Role.Button) { app.open(Route.Designs(e.code)) }.testTag("card"))
      TextAction(s.chooseDesign, { app.open(Route.Designs(e.code)) }, Modifier.testTag("change_design"), icon = Icons.palette)
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        StatusBadge(e)
        Text(when (status) { Status.DRAFT -> s.draftText; Status.LIVE -> s.liveText; Status.CHANGED -> s.changedText }, Modifier.padding(top = 6.dp), style = type.small, color = c.muted, textAlign = TextAlign.Center)
      }
      Group {
        @Composable fun row(x: Section, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) { val m = missing.find { it.first == x }; LinkRow(icon, title, m?.second ?: value, { go(x) }, Modifier.testTag("edit_${x.name.lowercase()}"), alert = m != null) }
        row(Section.NAMES, Icons.text, s.names, listOf(i.names.joinToString(" ${s.and} "), i.lead).filter { it.isNotBlank() }.joinToString(" · ")); Line()
        row(Section.PLACE, Icons.pin, s.place, i.sorted.joinToString("\n") { x -> listOf(x.name, parseLocal(x.start)?.let { dateText(it.date, s.en, weekday = false) }.orEmpty(), x.venue).filter { it.isNotBlank() }.joinToString(" · ") }); Line()
        row(Section.REPLY, Icons.reply, s.reply, if (!i.rsvp) s.replyOff else i.deadline?.let { s.replyUntil(dateText(kotlinx.datetime.LocalDate.parse(it), s.en, weekday = false)) } ?: s.replyOn); Line()
        row(Section.GIFT, Icons.gift, s.gift, i.iban?.no?.takeIf { it.isNotBlank() } ?: s.notAdded); Line()
        row(Section.ALBUM, Icons.image, s.album, i.album.ifBlank { s.notAdded }); Line()
        row(Section.CONTACT, Icons.phone, s.contact, i.contact?.let { listOf(it.name, it.tel).filter { x -> x.isNotBlank() }.joinToString(" · ") }?.ifEmpty { null } ?: s.notAdded)
      }
      Spacer(Modifier.height(12.dp))
    }
    Column(Modifier.fillMaxWidth().background(c.bg).padding(horizontal = Gutter, vertical = 10.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
      if (status == Status.DRAFT) TextAction(s.termsNote, { app.platform.openUrl(app.site + "/kosullar") }, Modifier.testTag("terms"), color = c.muted)
      if (status == Status.LIVE) PrimaryButton(s.sendInvite, { app.open(Route.Share(e.code)) }, Modifier.fillMaxWidth().testTag("share"), Icons.send)
      else PrimaryButton(if (app.busy) s.publishing else if (status == Status.DRAFT) s.publish else s.publishChanges, {
        val first = missing.firstOrNull()
        if (first != null) { app.message = first.second; go(first.first) } else { val was = status; app.publish(e.code) { if (was == Status.DRAFT) app.open(Route.Share(e.code)) } }
      }, Modifier.fillMaxWidth().testTag("publish"), enabled = !app.busy)
    }
  }
}

@Composable
fun DesignsScreen(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current; val i = e.invite
  var all by rememberSaveable { mutableStateOf(false) }
  val list = remember(all, i.type) { app.designs.filter { all || i.type in it.types }.sortedBy { it.slot != null } }
  val cover = rememberCover(e)
  val at = rememberLazyGridState()
  LaunchedEffect(all) { val n = list.indexOfFirst { it.id == i.design }; if (n > 1) at.scrollToItem(n + 2) }
  Column {
    TopBar(s.designs, app::back) { TextAction(s.done, app::back, Modifier.testTag("designs_done")) }
    LazyVerticalGrid(GridCells.Adaptive(142.dp), state = at, contentPadding = PaddingValues(Gutter, 4.dp, Gutter, 40.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item(span = { GridItemSpan(maxLineSpan) }) { Choices { Choice(s.forType(eventType(i.type).name(s.en)), !all, { all = false }); Choice(s.allDesigns, all, { all = true }, Modifier.testTag("all_designs")) } }
      item(span = { GridItemSpan(maxLineSpan) }) {
        Group {
          LinkRow(Icons.image, if (i.cover) s.changePhoto else s.yourPhoto, s.photoText, { app.pickCover(e.code) }, Modifier.testTag("pick_photo"))
          if (i.cover) { Line(); LinkRow(Icons.trash, s.removePhoto, null, { app.removeCover(e.code) }, chevron = false) }
        }
      }
      items(list, key = { it.id }) { d ->
        val on = d.id == i.design
        Column(Modifier.clip(Shape.card).selectable(on, role = Role.RadioButton) { app.invite(e.code) { it.copy(design = d.id) } }.testTag("design_${d.id}"), Arrangement.spacedBy(6.dp)) {
          Box {
            InviteCard(i, d, cover, Modifier.fillMaxWidth().clip(Shape.card).then(if (on) Modifier.border(4.dp, c.nar, Shape.card) else Modifier), thumb = true)
            if (on) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).clip(Shape.pill).background(c.nar), Alignment.Center) { Icon(Icons.check, null, Modifier.size(18.dp), c.onNar) }
          }
          Text(d.name(s.en), style = type.label, color = if (on) c.narText else c.ink)
        }
      }
    }
  }
}
