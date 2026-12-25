package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Kissa
import com.example.data.KissaStore
import com.example.i18n.tx
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import com.example.ui.theme.wellBox
import com.example.util.ReviewPrompt
import kotlinx.coroutines.delay

/** Kıssa okuma ekranı: metin, bugüne ders, kaynak, paylaş ve daha önce gelen kıssalar. [id] yoksa ya da bulunamazsa bugünkü açılır. */
@Composable
fun KissaScreen(id: String?, onBack: () -> Unit, onOpen: (String) -> Unit) {
  val ctx = LocalContext.current
  val today = remember { KissaStore.today(ctx) }
  val kissa = remember(id) { id?.let { KissaStore.byId(ctx, it) } ?: today }
  val previous = remember(id) { (listOfNotNull(today) + KissaStore.previous(ctx)).filter { it.id != kissa?.id } }
  val list = rememberLazyListState()
  LaunchedEffect(kissa?.id) {
    list.scrollToItem(0)
    delay(8_000) // açıp hemen çıkmak okumak sayılmaz
    kissa?.let { KissaStore.markRead(ctx, it.id) }
  }
  MidnightSubScreen(
    if (kissa?.id == today?.id) tx("Günün Kıssası", "Story of the Day") else tx("Kıssa", "Story"), onBack = onBack,
    actions = {
      if (kissa != null) IconButton(onClick = { share(ctx, kissa) }, modifier = Modifier.testTag("kissa_share")) {
        Icon(Icons.Default.Share, contentDescription = tx("Paylaş", "Share"), tint = Midnight.light)
      }
    }
  ) {
    LazyColumn(Modifier.fillMaxSize().testTag("kissa_screen"), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (kissa == null) {
        item { Text(tx("Kıssalar yüklenemedi.", "Stories could not be loaded."), color = Midnight.text2, fontSize = 15.sp) }
        return@LazyColumn
      }
      val k = kissa.text
      item(key = "metin") {
        Column(Modifier.fillMaxWidth().glassCard(glow = true).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Text(k.title, color = Midnight.text, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
          k.body.split("\n\n").forEach { p -> Text(p, color = Midnight.text, fontSize = 17.sp, lineHeight = 27.sp) }
          Column(Modifier.fillMaxWidth().wellBox().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tx("Bugüne ders", "For today"), color = Midnight.light, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(k.lesson, color = Midnight.text, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
          }
          Text(tx("Kaynak: ", "Source: ") + k.source, color = Midnight.text2, fontSize = 12.sp, lineHeight = 17.sp)
        }
      }
      item(key = "yarin") {
        Text(tx("Yarın yeni bir kıssa seni bekliyor.", "A new story is waiting for you tomorrow."), color = Midnight.text2, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 4.dp))
      }
      if (previous.isNotEmpty()) item(key = "onceki") {
        Text(tx("Diğer kıssalar", "Other stories"), color = Midnight.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
      }
      items(previous, key = { it.id }) { p ->
        Row(Modifier.fillMaxWidth().glassCard(16.dp).clickable { onOpen(p.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(p.text.title, color = Midnight.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(p.text.hook, color = Midnight.text2, fontSize = 13.sp, lineHeight = 18.sp)
          }
          Spacer(Modifier.width(10.dp))
          if (KissaStore.isRead(ctx, p.id)) Icon(Icons.Default.CheckCircle, contentDescription = tx("Okundu", "Read"), tint = Midnight.success, modifier = Modifier.size(20.dp))
          else Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Midnight.light)
        }
      }
    }
  }
}

private fun share(ctx: android.content.Context, kissa: Kissa) {
  val k = kissa.text
  val text = "${k.title}\n\n${k.body}\n\n${tx("Bugüne ders", "For today")}: ${k.lesson}\n${tx("Kaynak", "Source")}: ${k.source}\n\nEzan & Vakit: ${ReviewPrompt.storeUrl(ctx)}"
  runCatching {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tx("Kıssayı paylaş", "Share the story"))
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }
}
