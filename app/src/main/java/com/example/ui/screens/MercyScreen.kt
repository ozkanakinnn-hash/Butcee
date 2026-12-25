package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppPreferences
import com.example.data.DayKey
import com.example.data.MercyBook
import com.example.data.MercyDeed
import com.example.data.MercyPerson
import com.example.i18n.tx
import com.example.reminder.ReminderScheduler
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import java.util.Calendar
import java.util.TimeZone

private fun deedName(d: MercyDeed) = when (d) {
  MercyDeed.FATIHA -> tx("Fâtiha", "Fatiha")
  MercyDeed.YASIN -> tx("Yâsîn", "Ya-Sin")
  MercyDeed.IHLAS -> tx("İhlâs", "Ikhlas")
}

private fun showDate(key: String) = key.split("-").reversed().joinToString(".")

/** Tarih seçici UTC gece yarısı verir; yerel saatle okunursa bir gün kayar. */
internal fun utcMillisToDay(ms: Long): String = DayKey.of(Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms })
internal fun dayToUtcMillis(key: String): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
  clear(); val p = key.split("-").map { it.toInt() }; set(p[0], p[1] - 1, p[2])
}.timeInMillis

/** Rahmet Defteri: vefat etmiş yakınlar, onlar için okunanlar ve hatırlatma ayarı. Reklam gösterilmez. */
@Composable
fun MercyScreen(prefs: AppPreferences, onBack: () -> Unit, onReadSurah: (Int) -> Unit) {
  BackHandler { onBack() }
  val ctx = LocalContext.current
  val version by MercyBook.version.collectAsState()
  val people = remember(version) { MercyBook.all(ctx) }
  var editing by remember { mutableStateOf<MercyPerson?>(null) }
  var adding by remember { mutableStateOf(false) }
  // Yanlışlıkla dokunma için: son yazılan okuma geri alınabilir (kimlik null: herkes)
  var last by remember { mutableStateOf<Pair<String?, MercyDeed>?>(null) }
  var special by remember { mutableStateOf(prefs.mercyReminder) }
  var thursday by remember { mutableStateOf(prefs.mercyThursday) }

  fun record(id: String?, d: MercyDeed) { MercyBook.record(ctx, id?.let { setOf(it) }, d); last = id to d }

  MidnightSubScreen(tx("Rahmet Defteri", "Book of Mercy"), onBack = onBack, actions = {
    if (people.isNotEmpty()) IconButton(onClick = { adding = true }, modifier = Modifier.testTag("mercy_add_top")) { Icon(Icons.Default.Add, contentDescription = tx("Yakınını ekle", "Add someone"), tint = Midnight.light) }
  }) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("mercy_screen"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (people.isEmpty()) {
        Column(Modifier.fillMaxWidth().glassCard(glow = true).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(tx("Kaybettiklerini rahmetle an", "Remember those you have lost"), color = Midnight.text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
          Text(tx("Vefat eden yakınlarını ekle. Yıl dönümlerinde, kandillerde ve cuma gecelerinde sana hatırlatalım; onlar için okuduğun Fâtiha ve Yâsînler burada birikir.",
            "Add the loved ones who have passed away. We will remind you on anniversaries, blessed nights and Friday eves, and keep count of what you recite for them."), color = Midnight.text2, fontSize = 15.sp, lineHeight = 22.sp)
          Primary(tx("Yakınını ekle", "Add someone"), "mercy_add") { adding = true }
        }
      } else {
        Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(tx("Hepsi için oku", "Recite for all"), color = Midnight.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onReadSurah(1) }, modifier = Modifier.weight(1f).testTag("mercy_read_fatiha")) { Text(tx("Fâtiha'yı aç", "Open Fatiha"), color = Midnight.light, fontSize = 14.sp) }
            OutlinedButton(onClick = { onReadSurah(36) }, modifier = Modifier.weight(1f).testTag("mercy_read_yasin")) { Text(tx("Yâsîn'i aç", "Open Ya-Sin"), color = Midnight.light, fontSize = 14.sp) }
          }
          Deeds(null, last) { record(null, it) }
          Undo(null, last) { MercyBook.record(ctx, null, it, -1); last = null }
        }
        people.forEach { p ->
          Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).testTag("mercy_person"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(p.name, color = Midnight.text, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              IconButton(onClick = { editing = p }) { Icon(Icons.Default.Edit, contentDescription = tx("Düzenle: ", "Edit: ") + p.name, tint = Midnight.text2) }
            }
            if (p.died.isNotEmpty()) Text(tx("Vefatı: ", "Passed away: ") + showDate(p.died), color = Midnight.text2, fontSize = 13.sp)
            Text(
              if (p.fatiha + p.yasin + p.ihlas == 0) tx("Henüz bir okuma yazılmadı.", "Nothing recorded yet.")
              else listOf(MercyDeed.FATIHA to p.fatiha, MercyDeed.YASIN to p.yasin, MercyDeed.IHLAS to p.ihlas).filter { it.second > 0 }.joinToString(", ") { "${it.second} ${deedName(it.first)}" },
              color = Midnight.light, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Deeds(p.id, last) { record(p.id, it) }
            Undo(p.id, last) { MercyBook.record(ctx, setOf(p.id), it, -1); last = null }
          }
        }
        Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(tx("Hatırlatmalar", "Reminders"), color = Midnight.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
          Toggle(tx("Yıl dönümü, kandil ve arefe", "Anniversaries and blessed days"), special, "mercy_special") { special = it; prefs.mercyReminder = it; ReminderScheduler.rescheduleAll(ctx) }
          if (special) Toggle(tx("Perşembe akşamları", "Thursday evenings"), thursday, "mercy_thursday") { thursday = it; prefs.mercyThursday = it; ReminderScheduler.rescheduleAll(ctx) }
          if (!prefs.notificationsEnabled) Text(tx("Bildirimler kapalı. Ayarlar'dan açınca hatırlatmalar gelir.", "Notifications are off. Turn them on in Settings to get reminders."), color = Midnight.danger, fontSize = 13.sp, lineHeight = 18.sp)
        }
      }
      Text(tx("Bu defter yalnız telefonunda durur; kimseyle paylaşılmaz.", "This book stays only on your phone and is never shared."), color = Midnight.text2, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 4.dp))
    }
  }

  if (adding || editing != null) PersonDialog(editing,
    onSave = { name, died -> MercyBook.put(ctx, editing?.id, name, died); ReminderScheduler.rescheduleAll(ctx); adding = false; editing = null },
    onDelete = { editing?.let { MercyBook.remove(ctx, it.id) }; last = null; ReminderScheduler.rescheduleAll(ctx); editing = null },
    onDismiss = { adding = false; editing = null })
}

@Composable
private fun Primary(text: String, tag: String, onClick: () -> Unit) = Button(onClick = onClick, shape = RoundedCornerShape(14.dp),
  colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White), modifier = Modifier.fillMaxWidth().testTag(tag)) {
  Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
}

/** "Okudum" düğmeleri: dokununca o kişiye bir okuma yazılır. */
@Composable
private fun Deeds(id: String?, last: Pair<String?, MercyDeed>?, onDeed: (MercyDeed) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(tx("Okudum:", "I recited:"), color = Midnight.text2, fontSize = 13.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      MercyDeed.entries.forEach { d ->
        val on = last?.first == id && last?.second == d
        OutlinedButton(onClick = { onDeed(d) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).testTag("mercy_${d.name.lowercase(java.util.Locale.ROOT)}")) {
          Text(deedName(d), color = if (on) Midnight.success else Midnight.light, fontSize = 14.sp, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun Undo(id: String?, last: Pair<String?, MercyDeed>?, onUndo: (MercyDeed) -> Unit) {
  if (last == null || last.first != id) return
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(tx("${deedName(last.second)} yazıldı. Allah kabul etsin.", "${deedName(last.second)} recorded. May God accept it."), color = Midnight.success, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    TextButton(onClick = { onUndo(last.second) }, modifier = Modifier.testTag("mercy_undo")) { Text(tx("Geri al", "Undo"), color = Midnight.light) }
  }
}

@Composable
private fun Toggle(label: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
  Text(label, color = Midnight.text, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
  Switch(checked = on, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonDialog(person: MercyPerson?, onSave: (String, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
  var name by remember { mutableStateOf(person?.name ?: "") }
  var died by remember { mutableStateOf(person?.died ?: "") }
  var picking by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (confirmDelete) tx("Silinsin mi?", "Delete?") else if (person == null) tx("Yakınını ekle", "Add someone") else tx("Düzenle", "Edit")) },
    text = {
      if (confirmDelete) Text(tx("${person?.name} ve onun için yazılan okumalar defterden silinir.", "${person?.name} and everything recorded for them will be deleted."))
      else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it.take(MercyBook.MAX_NAME) }, singleLine = true,
          label = { Text(tx("Adı (örneğin: Babam)", "Name (for example: My father)")) }, modifier = Modifier.fillMaxWidth().testTag("mercy_name"))
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().testTag("mercy_date")) {
          Text(if (died.isEmpty()) tx("Vefat tarihini seç (isteğe bağlı)", "Date of passing (optional)") else tx("Vefatı: ", "Passed away: ") + showDate(died))
        }
        if (died.isNotEmpty()) TextButton(onClick = { died = "" }) { Text(tx("Tarihi kaldır", "Remove the date")) }
        if (person != null) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("mercy_delete")) { Text(tx("Defterden sil", "Delete from the book"), color = Midnight.danger) }
      }
    },
    confirmButton = {
      if (confirmDelete) TextButton(onClick = onDelete, modifier = Modifier.testTag("mercy_delete_confirm")) { Text(tx("Sil", "Delete"), color = Midnight.danger) }
      else TextButton(onClick = { onSave(name, died) }, enabled = name.isNotBlank(), modifier = Modifier.testTag("mercy_save")) { Text(tx("Kaydet", "Save")) }
    },
    dismissButton = { TextButton(onClick = { if (confirmDelete) confirmDelete = false else onDismiss() }) { Text(tx("Vazgeç", "Cancel")) } }
  )
  if (picking) {
    val today = DayKey.today()
    val state = rememberDatePickerState(initialSelectedDateMillis = dayToUtcMillis(died.ifEmpty { today }), yearRange = 1900..today.take(4).toInt())
    DatePickerDialog(
      onDismissRequest = { picking = false },
      // Gelecek tarih seçilirse bugün yazılır
      confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { died = minOf(utcMillisToDay(it), today) }; picking = false }) { Text(tx("Seç", "Select")) } },
      dismissButton = { TextButton(onClick = { picking = false }) { Text(tx("Vazgeç", "Cancel")) } }
    ) { DatePicker(state) }
  }
}
