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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ShareScreen(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  val link = app.link(e); val text = app.inviteText(e, null); val scope = rememberCoroutineScope()
  // Tam boy kart ekranda görünmeden çizilir; paylaşılan görsel ve PDF bundan üretilir
  val layer = rememberGraphicsLayer(); var ready by remember(e.invite) { mutableStateOf(false) }
  InviteCard(e.invite, app.design(e.invite.design), rememberCover(e), Modifier.layout { m, _ -> val p = m.measure(Constraints.fixed(1080, 1920)); layout(0, 0) { p.place(0, 0) } }
    .drawWithContent { layer.record(size = IntSize(1080, 1920)) { this@drawWithContent.drawContent() } }, onReady = { ready = true })
  fun image(pdf: Boolean) { scope.launch {
    if (layer.size == IntSize.Zero) return@launch // kart henüz çizilmedi
    val img = layer.toImageBitmap(); val b = app.background { app.platform.encode(img, pdf) }
    if (pdf) app.platform.shareFile("davetiye.pdf", "application/pdf", jpegPdf(b, 1080, 1920)) else app.platform.shareFile("davetiye.png", "image/png", b, if (e.open) text else "")
  } }
  Page(if (e.open) s.shareTitle else s.filesTitle, app::back) {
    if (e.open) {
      PrimaryButton(s.whatsapp, { if (!app.platform.openUrl("https://wa.me/?text=" + app.encode(text))) app.platform.shareText(text) }, Modifier.fillMaxWidth().testTag("whatsapp"), Icons.send)
      QuietButton(s.otherApps, { app.platform.shareText(text) }, Modifier.fillMaxWidth().testTag("share_text"), Icons.share)
      Row(Modifier.fillMaxWidth().clip(Shape.panel).background(c.surface).border(1.dp, c.line, Shape.panel).padding(14.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        QrCode(link, Modifier.size(112.dp).clip(Shape.card))
        Column(Modifier.weight(1f)) {
          Text(s.generalLink, style = type.label, color = c.muted)
          Text(link.removePrefix("https://"), Modifier.testTag("link"), style = type.strong, color = c.ink)
        }
      }
      Group {
        LinkRow(Icons.copy, s.copyLink, null, { app.platform.copy(link); app.message = s.copied }, Modifier.testTag("copy_link"), chevron = false); Line()
        LinkRow(Icons.eye, s.openPage, null, { app.platform.openUrl(link) }, chevron = false); Line()
        LinkRow(Icons.share, s.shareQr, null, { app.platform.shareFile("davetiye-qr.png", "image/png", app.platform.encode(qrImage(link), false)) }, chevron = false)
      }
      Help(s.personalNote)
    }
    if (e.open) Head(s.filesTitle)
    Group {
      LinkRow(Icons.image, s.shareImage, null, { if (ready) image(false) }, Modifier.testTag("share_image"), chevron = false); Line()
      LinkRow(Icons.envelope, s.sharePdf, null, { if (ready) image(true) }, Modifier.testTag("share_pdf"), chevron = false)
    }
  }
}
