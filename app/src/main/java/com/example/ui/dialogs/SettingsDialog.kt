package com.example.ui.dialogs

import com.example.i18n.t
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import com.example.i18n.tx
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppPreferences
import com.example.data.AppColorTheme
import com.example.data.AppThemeMode
import com.example.data.IftarSoundChoice
import com.example.util.NotificationHelper
import com.example.util.SoundManager

@Composable
fun SettingsDialog(
  prefs: AppPreferences,
  onThemeChanged: (AppThemeMode) -> Unit,
  onColorThemeChanged: (AppColorTheme) -> Unit,
  onLanguageChanged: (String) -> Unit = {},
  onChangeLocation: () -> Unit,
  onOpenWizard: () -> Unit = {},
  onOpenPremium: () -> Unit = {},
  onAddWidget: () -> Unit = {},
  onAutoLocationEnabled: () -> Unit = {},
  onCalcMethodChanged: () -> Unit = {},
  onDismiss: () -> Unit
) {
  val context = LocalContext.current

  var userName by remember { mutableStateOf(prefs.userName) }
  var isEditingName by remember { mutableStateOf(false) }

  var currentTheme by remember { mutableStateOf(prefs.themeMode) }
  var currentColorTheme by remember { mutableStateOf(prefs.colorTheme) }
  var currentLanguage by remember { mutableStateOf(prefs.language) }
  var notificationsEnabled by remember { mutableStateOf(prefs.notificationsEnabled) }
  val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
  ) { }
  var previewPlaying by remember { mutableStateOf<String?>(null) }

  // 5 Vakit Namaz Onayları
  var notifyImsak by remember { mutableStateOf(prefs.notifyImsak) }
  var notifyOgle by remember { mutableStateOf(prefs.notifyOgle) }
  var notifyIkindi by remember { mutableStateOf(prefs.notifyIkindi) }
  var notifyIftar by remember { mutableStateOf(prefs.notifyIftar) }
  var notifyYatsi by remember { mutableStateOf(prefs.notifyYatsi) }

  // Vaktinden Önce Hatırlatıcılar & Dinamik Dakika Barları
  var remindBeforeImsak by remember { mutableStateOf(prefs.remindBeforeImsak) }
  var remindBeforeImsakMin by remember { mutableIntStateOf(prefs.remindBeforeImsakMinutes) }

  var remindBeforeOgle by remember { mutableStateOf(prefs.remindBeforeOgle) }
  var remindBeforeOgleMin by remember { mutableIntStateOf(prefs.remindBeforeOgleMinutes) }

  var remindBeforeIkindi by remember { mutableStateOf(prefs.remindBeforeIkindi) }
  var remindBeforeIkindiMin by remember { mutableIntStateOf(prefs.remindBeforeIkindiMinutes) }

  var remindBeforeIftar by remember { mutableStateOf(prefs.remindBeforeIftar) }
  var remindBeforeIftarMin by remember { mutableIntStateOf(prefs.remindBeforeIftarMinutes) }

  var remindBeforeYatsi by remember { mutableStateOf(prefs.remindBeforeYatsi) }
  var remindBeforeYatsiMin by remember { mutableIntStateOf(prefs.remindBeforeYatsiMinutes) }

  var selectedSound by remember { mutableStateOf(prefs.iftarSound) }
  var currentlyPlayingSound by remember { mutableStateOf<IftarSoundChoice?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      SoundManager.stopSound()
    }
  }

  Dialog(
    onDismissRequest = {
      SoundManager.stopSound()
      onDismiss()
    },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .fillMaxHeight(0.90f)
        .clip(RoundedCornerShape(24.dp))
        .testTag("settings_dialog"),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = t("Ayarlar & Özelleştirme"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          IconButton(
            onClick = {
              SoundManager.stopSound()
              onDismiss()
            }
          ) {
            Icon(imageVector = Icons.Default.Close, contentDescription = tx("Kapat", "Close"))
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

        // Content
        Column(
          modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
        ) {
          // 1. Profile / Name Section
          SettingsSectionHeader(title = t("Kullanıcı Profili"))
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              if (isEditingName) {
                OutlinedTextField(
                  value = userName,
                  onValueChange = { userName = it },
                  label = { Text(t("Hitap Edilecek İsim")) },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.align(Alignment.End)) {
                  Button(
                    onClick = {
                      prefs.userName = userName.trim()
                      isEditingName = false
                      Toast.makeText(context, "İsminiz güncellendi", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(8.dp)
                  ) {
                    Text(t("Kaydet"))
                  }
                }
              } else {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(
                        text = if (userName.isNotBlank()) userName else "İsim Belirlenmedi",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                      )
                      Text(
                        text = t("Ana sayfa selamlama hitabı"),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                  IconButton(onClick = { isEditingName = true }) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = t("Düzenle"), tint = MaterialTheme.colorScheme.primary)
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 2. Location Setting
          SettingsSectionHeader(title = t("Konum"))
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onChangeLocation() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = "${prefs.province} / ${prefs.district}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                  )
                  Text(
                    text = "${prefs.country} " + (if (prefs.useCoordinates) t("(GPS koordinatına göre)") else t("(Resmî ilçe vakitleri)")),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Text(t("Değiştir ›"), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }
          }

          // 2-b. GPS ile otomatik konum
          var autoLoc by remember { mutableStateOf(prefs.autoLocation) }
          val autoLocLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
          ) { granted ->
            if (granted.values.any { it }) { prefs.autoLocation = true; autoLoc = true; onAutoLocationEnabled() }
            else { prefs.autoLocation = false; autoLoc = false }
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(t("Konumu otomatik takip et (GPS)"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text(t("Başka şehre gidince namaz vakitleri kendiliğinden güncellenir"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(
              checked = autoLoc,
              onCheckedChange = { on ->
                if (!on) { prefs.autoLocation = false; autoLoc = false }
                else if (com.example.util.AutoLocation.hasPermission(context)) { prefs.autoLocation = true; autoLoc = true; onAutoLocationEnabled() }
                else autoLocLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
              }
            )
          }

          // 2-c. Vakit hesaplama yöntemi (yurt dışında yaşayanlar için)
          var calcMethod by remember { mutableStateOf(prefs.calcMethod) }
          var asrSchool by remember { mutableStateOf(prefs.asrSchool) }
          var methodOpen by remember { mutableStateOf(false) }
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .clickable { methodOpen = !methodOpen }
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("settings_calc_method")
          ) {
            Text(t("Vakit hesaplama yöntemi"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
              (com.example.data.PrayerRepository.METHODS.firstOrNull { it.first == calcMethod }?.second ?: "") +
                if (calcMethod != com.example.data.PrayerRepository.DIYANET_METHOD)
                  " • " + (if (asrSchool == 1) t("İkindi: Hanefi") else t("İkindi: Standart")) else "",
              fontSize = 12.sp, color = MaterialTheme.colorScheme.primary
            )
            Text(t("Türkiye'de Diyanet önerilir. Yurt dışında bulunduğunuz yerdeki camiye göre seçebilirsiniz."),
              fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (methodOpen) {
              com.example.data.PrayerRepository.METHODS.forEach { (code, name) ->
                Row(
                  Modifier.fillMaxWidth().clickable {
                    calcMethod = code; prefs.calcMethod = code; onCalcMethodChanged()
                  }.padding(vertical = 2.dp).testTag("calc_method_$code"),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  androidx.compose.material3.RadioButton(selected = calcMethod == code, onClick = {
                    calcMethod = code; prefs.calcMethod = code; onCalcMethodChanged()
                  })
                  Text(name, fontSize = 13.sp)
                }
              }
              if (calcMethod != com.example.data.PrayerRepository.DIYANET_METHOD) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  listOf(0 to t("İkindi: Standart"), 1 to t("İkindi: Hanefi")).forEach { (v, label) ->
                    androidx.compose.material3.FilterChip(
                      selected = asrSchool == v,
                      onClick = { asrSchool = v; prefs.asrSchool = v; onCalcMethodChanged() },
                      label = { Text(label, fontSize = 12.sp) },
                      modifier = Modifier.testTag("asr_school_$v")
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 2a. Premium (reklamsız)
          androidx.compose.material3.OutlinedButton(
            onClick = onOpenPremium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
          ) { Text(t("Reklamsız Premium"), fontWeight = FontWeight.Bold) }

          // 2b. Bildirim sihirbazı (pil optimizasyonu, otomatik başlatma, test)
          androidx.compose.material3.Button(
            onClick = onOpenWizard,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
          ) { Text(t("Bildirim Sihirbazı • Ezan gelmiyor mu?"), fontWeight = FontWeight.Bold) }

          // 2c. Ana ekran widget'ı ekleme (Dahası'ndan taşındı)
          androidx.compose.material3.OutlinedButton(
            onClick = onAddWidget,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("settings_add_widget"),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
          ) { Text(t("Ana Ekran Widget'ı Ekle"), fontWeight = FontWeight.Bold) }

          // 3. VAKİT BİLDİRİMLERİ & DAKİKA BARLARI (Requirement 6)
          SettingsSectionHeader(title = t("Namaz Vakitleri & Hatırlatıcı Barları"))
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              // Master Switch
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(t("Tüm Vakit Bildirimleri"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text(t("Ezan ve iftar bildirimlerini aç / kapat"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                  checked = notificationsEnabled,
                  onCheckedChange = {
                    notificationsEnabled = it
                    prefs.notificationsEnabled = it
                    com.example.reminder.ReminderScheduler.rescheduleAll(context)
                    if (it && android.os.Build.VERSION.SDK_INT >= 33 &&
                      androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                      android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                      notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                  }
                )
              }

              if (notificationsEnabled) {
                // Android 12+: tam zamanlı alarm kullanıcı onayı ister; yoksa ezan birkaç dakika gecikebilir
                val exactOk = android.os.Build.VERSION.SDK_INT < 31 ||
                  (context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager).canScheduleExactAlarms()
                if (!exactOk) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Column(
                    modifier = Modifier.fillMaxWidth()
                      .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                      .padding(10.dp)
                  ) {
                    Text(t("Ezanın dakikası dakikasına gelmesi için \"Alarm ve hatırlatıcılar\" iznini açın."),
                      fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                    TextButton(onClick = {
                      runCatching {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                          android.net.Uri.parse("package:${context.packageName}")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                      }
                    }) { Text(t("İzni aç")) }
                  }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // 1. İmsak / Sahur
                PrayerReminderItem(
                  title = t("Sahur / İmsak Vakti"),
                  isNotifyChecked = notifyImsak,
                  onNotifyChanged = { notifyImsak = it; prefs.notifyImsak = it },
                  isRemindBeforeChecked = remindBeforeImsak,
                  onRemindBeforeChanged = { remindBeforeImsak = it; prefs.remindBeforeImsak = it },
                  minutes = remindBeforeImsakMin,
                  onMinutesChanged = { remindBeforeImsakMin = it; prefs.remindBeforeImsakMinutes = it }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // 2. Öğle
                PrayerReminderItem(
                  title = t("Öğle Namazı"),
                  isNotifyChecked = notifyOgle,
                  onNotifyChanged = { notifyOgle = it; prefs.notifyOgle = it },
                  isRemindBeforeChecked = remindBeforeOgle,
                  onRemindBeforeChanged = { remindBeforeOgle = it; prefs.remindBeforeOgle = it },
                  minutes = remindBeforeOgleMin,
                  onMinutesChanged = { remindBeforeOgleMin = it; prefs.remindBeforeOgleMinutes = it }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // 3. İkindi
                PrayerReminderItem(
                  title = t("İkindi Namazı"),
                  isNotifyChecked = notifyIkindi,
                  onNotifyChanged = { notifyIkindi = it; prefs.notifyIkindi = it },
                  isRemindBeforeChecked = remindBeforeIkindi,
                  onRemindBeforeChanged = { remindBeforeIkindi = it; prefs.remindBeforeIkindi = it },
                  minutes = remindBeforeIkindiMin,
                  onMinutesChanged = { remindBeforeIkindiMin = it; prefs.remindBeforeIkindiMinutes = it }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // 4. İftar / Akşam
                PrayerReminderItem(
                  title = t("İftar / Akşam Ezanı"),
                  isNotifyChecked = notifyIftar,
                  onNotifyChanged = { notifyIftar = it; prefs.notifyIftar = it },
                  isRemindBeforeChecked = remindBeforeIftar,
                  onRemindBeforeChanged = { remindBeforeIftar = it; prefs.remindBeforeIftar = it },
                  minutes = remindBeforeIftarMin,
                  onMinutesChanged = { remindBeforeIftarMin = it; prefs.remindBeforeIftarMinutes = it },
                  // Hiç dokunulmadıysa yalnız oruç günlerinde (iftar) hatırlatır; elle açılırsa her gün
                  beforeNote = if (remindBeforeIftar && !prefs.remindBeforeAksamChosen) tx("oruç günleri", "fasting days") else null
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // 5. Yatsı / Teravih
                PrayerReminderItem(
                  title = t("Yatsı / Teravih Vakti"),
                  isNotifyChecked = notifyYatsi,
                  onNotifyChanged = { notifyYatsi = it; prefs.notifyYatsi = it },
                  isRemindBeforeChecked = remindBeforeYatsi,
                  onRemindBeforeChanged = { remindBeforeYatsi = it; prefs.remindBeforeYatsi = it },
                  minutes = remindBeforeYatsiMin,
                  onMinutesChanged = { remindBeforeYatsiMin = it; prefs.remindBeforeYatsiMinutes = it }
                )

                // Günde bir manevi hatırlatma
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                var daily by remember { mutableStateOf(prefs.dailyReminder) }
                var dailyTime by remember { mutableStateOf(prefs.dailyReminderTime) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(Modifier.weight(1f)) {
                    Text(tx("Günün Hatırlatması", "Daily Reminder"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(tx("\"Bugün ahiretin için ne yaptın?\" gibi günde tek mesaj; salı, perşembe ve pazar günleri bir kıssa. O gün uygulamayı açtıysanız gelmez.",
                      "One message a day, like \"What did you do for your hereafter today?\", or a story on Tuesday, Thursday and Sunday. Skipped if you already opened the app."),
                      fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Switch(checked = daily, onCheckedChange = { daily = it; prefs.dailyReminder = it }, modifier = Modifier.testTag("settings_daily_reminder"))
                }
                if (daily) {
                  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("09:00", "13:30", "18:00", "21:00", "22:00").forEach { h ->
                      androidx.compose.material3.FilterChip(
                        selected = dailyTime == h,
                        onClick = { dailyTime = h; prefs.dailyReminderTime = h },
                        label = { Text(h, fontSize = 12.sp) }
                      )
                    }
                  }
                }

                // Cuma hatırlatıcısı ve canlı iftar sayacı
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                var notifyCuma by remember { mutableStateOf(prefs.notifyCuma) }
                var cumaMin by remember { mutableStateOf(prefs.cumaMinutesBefore) }
                var liveIftar by remember { mutableStateOf(prefs.liveIftarCountdown) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(Modifier.weight(1f)) {
                    Text(t("Cuma Hatırlatıcısı"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(t("Cuma günü öğleden önce ayet/hadisle hatırlatır"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Switch(checked = notifyCuma, onCheckedChange = { notifyCuma = it; prefs.notifyCuma = it })
                }
                if (notifyCuma) {
                  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Öğleden önce:"), fontSize = 12.sp)
                    listOf(15, 30, 45, 60).forEach { m ->
                      androidx.compose.material3.FilterChip(
                        selected = cumaMin == m,
                        onClick = { cumaMin = m; prefs.cumaMinutesBefore = m },
                        label = { Text("$m " + t("dk"), fontSize = 12.sp) }
                      )
                    }
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(Modifier.weight(1f)) {
                    Text(t("Canlı İftar Sayacı"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(t("Oruç günlerinde iftardan 1 saat önce bildirim çubuğunda saniye saniye geri sayım"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Switch(checked = liveIftar, onCheckedChange = { liveIftar = it; prefs.liveIftarCountdown = it })
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 4. ÖZEL İSLAMİ SESLER KÜTÜPHANESİ (Requirement 4)
          SettingsSectionHeader(title = t("Bildirim Sesi"))
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              // Şu an tek etkin seçenek: sistem sesi
              // Bildirim sesleri: ezan (vakitler), davul (sahur), ney (diğer bildirimler)
              listOf(
                Triple("", t("Ezan Sesi"), t("Tüm namaz vakti bildirimlerinde çalar")) to NotificationHelper.ezanSoundUri(context),
                Triple("", t("Sahur Davulu"), t("Sahur hatırlatıcısında çalar, titreşimli")) to NotificationHelper.davulSoundUri(context),
                Triple("", t("Ney"), t("İftar hatırlatıcısı ve diğer tüm bildirimler")) to NotificationHelper.neySoundUri(context)
              ).forEach { (info, uri) ->
                val (emoji, title, subtitle) = info
                SoundOptionRow(emoji = emoji, title = title, subtitle = subtitle, selected = true, available = true)
                val playingThis = previewPlaying == title
                Text(
                  text = if (playingThis) t("⏹ Durdur") else t("▶ Dinle"),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(start = 44.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                      if (playingThis) {
                        SoundManager.stopSound(); previewPlaying = null
                      } else {
                        previewPlaying = title
                        SoundManager.playUri(context, uri) { previewPlaying = null }
                      }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
              SoundOptionRow(
                emoji = "",
                title = t("Ramazan Topu"),
                subtitle = t("İftar vaktinde geleneksel top sesi"),
                selected = false,
                available = false
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = t("Özel sesler yüklendiğinde buradan seçilebilecek."),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 4b. Dil / Language
          SettingsSectionHeader(title = t("Dil / Language"))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("tr" to "Türkçe", "en" to "English").forEach { (code, label) ->
              val sel = currentLanguage == code
              Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                  .clickable {
                    if (!sel) {
                      currentLanguage = code
                      prefs.language = code
                      onLanguageChanged(code)
                    }
                  }
                  .padding(vertical = 12.dp)
                  .testTag("language_$code")
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 5. Theme Settings
          SettingsSectionHeader(title = t("Görünüm & Tema"))
          // Renk teması: Midnight Blue (eski 3 tema seçimi kaldırıldı; kayıtlı tercih silinmedi)
          Text(
            t("Gece mavisi tasarım. Açık, koyu ya da sistem temasını seçebilirsiniz."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
          )
          // 5b. Aydınlık / Koyu / Sistem
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              ThemeOptionRow(
                title = t("Aydınlık"),
                isSelected = currentTheme == AppThemeMode.LIGHT,
                onClick = {
                  currentTheme = AppThemeMode.LIGHT
                  prefs.themeMode = AppThemeMode.LIGHT
                  onThemeChanged(AppThemeMode.LIGHT)
                }
              )
              ThemeOptionRow(
                title = t("Koyu (Gece Mavisi)"),
                isSelected = currentTheme == AppThemeMode.DARK,
                onClick = {
                  currentTheme = AppThemeMode.DARK
                  prefs.themeMode = AppThemeMode.DARK
                  onThemeChanged(AppThemeMode.DARK)
                }
              )
              ThemeOptionRow(
                title = t("Sistem Teması"),
                isSelected = currentTheme == AppThemeMode.SYSTEM,
                onClick = {
                  currentTheme = AppThemeMode.SYSTEM
                  prefs.themeMode = AppThemeMode.SYSTEM
                  onThemeChanged(AppThemeMode.SYSTEM)
                }
              )
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          // Reklam gizlilik seçenekleri (GDPR/KVKK onayı gerekiyorsa)
          val activity = run {
            var c: android.content.Context? = context
            while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
            c as? android.app.Activity
          }
          if (activity != null && com.example.util.AdsConsent.privacyOptionsRequired(context)) {
            androidx.compose.material3.OutlinedButton(
              onClick = { com.example.util.AdsConsent.showPrivacyOptions(activity) },
              modifier = Modifier.fillMaxWidth()
            ) { Text(t("Reklam gizlilik seçenekleri")) }
            Spacer(modifier = Modifier.height(10.dp))
          }

          // Mağaza sayfasını açar (uygulama içi puan penceresi Google kuralı gereği düğmeye bağlanmaz)
          androidx.compose.material3.OutlinedButton(
            onClick = { com.example.util.ReviewPrompt.openStorePage(context) },
            modifier = Modifier.fillMaxWidth().testTag("settings_rate")
          ) { Text(tx("Bizi Google Play'de puanla", "Rate us on Google Play")) }

          // Gizlilik politikası
          androidx.compose.material3.TextButton(
            onClick = { com.example.util.AppLinks.open(context, com.example.util.AppLinks.PRIVACY_URL) },
            modifier = Modifier.fillMaxWidth()
          ) { Text(t("Gizlilik Politikası"), fontWeight = FontWeight.Bold) }

          // Privacy note
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = t("Kayıtlarınız cihazınızda kalır. Vakitler, Diyanet İşleri Başkanlığı'nın yayımladığı tablolar esas alınarak gösterilir; bu uygulama Diyanet ile bağlantılı değildir."),
              fontSize = 10.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          // Sürüm satırı: 5 kez dokununca "Reklam durumu" tanı penceresi açılır
          var versionTaps by remember { mutableStateOf(0) }
          var showAdDiag by remember { mutableStateOf(false) }
          Text(
            text = tx("Sürüm", "Version") + " " + com.example.BuildConfig.VERSION_NAME,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 10.dp)
              .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
              ) {
                versionTaps++
                if (versionTaps >= 5) { versionTaps = 0; showAdDiag = true }
              }
              .testTag("settings_version")
          )
          if (showAdDiag) AdDiagDialog(onDismiss = { showAdDiag = false })
        }
      }
    }
  }
}

@Composable
private fun AdDiagDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val diag by com.example.util.AdsConsent.diag.collectAsState()
  val text = remember(diag) { com.example.util.AdsConsent.diagText() }
  androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tx("Reklam durumu", "Ad status")) },
    text = { Text(text, fontSize = 13.sp, modifier = Modifier.testTag("ad_diag_text")) },
    confirmButton = {
      androidx.compose.material3.TextButton(onClick = {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Reklam durumu", text))
        android.widget.Toast.makeText(context, tx("Kopyalandı", "Copied"), android.widget.Toast.LENGTH_SHORT).show()
      }) { Text(tx("Kopyala", "Copy")) }
    },
    dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tx("Kapat", "Close")) } }
  )
}

@Composable
private fun PrayerReminderItem(
  title: String,
  isNotifyChecked: Boolean,
  onNotifyChanged: (Boolean) -> Unit,
  isRemindBeforeChecked: Boolean,
  onRemindBeforeChanged: (Boolean) -> Unit,
  minutes: Int,
  onMinutesChanged: (Int) -> Unit,
  beforeNote: String? = null
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    // Exact time switch
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
      Switch(checked = isNotifyChecked, onCheckedChange = onNotifyChanged)
    }

    // Remind before toggle & Minute Slider Bar
    if (isNotifyChecked) {
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
          Switch(checked = isRemindBeforeChecked, onCheckedChange = onRemindBeforeChanged)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = t("Vaktinden Önce Hatırlat") + (beforeNote?.let { " ($it)" } ?: ""),
            fontSize = 11.sp,
            color = if (isRemindBeforeChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        if (isRemindBeforeChecked) {
          // Dynamic Minute Bar [-] X dk [+]
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Box(
              modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable { if (minutes > 5) onMinutesChanged(minutes - 5) },
              contentAlignment = Alignment.Center
            ) {
              Icon(imageVector = Icons.Default.Remove, contentDescription = t("Azalt"), modifier = Modifier.size(16.dp))
            }

            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
              Text(
                text = "$minutes " + tx("dk", "min"),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }

            Box(
              modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable { if (minutes < 60) onMinutesChanged(minutes + 5) },
              contentAlignment = Alignment.Center
            ) {
              Icon(imageVector = Icons.Default.Add, contentDescription = t("Arttır"), modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionHeader(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(vertical = 4.dp)
  )
}

@Composable
private fun ThemeOptionRow(
  title: String,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .clickable { onClick() }
      .padding(vertical = 8.dp, horizontal = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text = title, fontSize = 13.sp)
    if (isSelected) {
      Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
  }
}


@Composable
private fun ColorThemeCard(
  theme: AppColorTheme,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .padding(vertical = 10.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Renk örnekleri: arka plan zemini üzerinde temanın vurgu renkleri
    Row(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(Color(theme.swatches.first()))
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
        .padding(horizontal = 8.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      theme.swatches.drop(1).forEach { c ->
        Box(
          modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(Color(c))
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = (if (isSelected) "✓ " else "") + theme.title,
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1
    )
    Text(
      text = theme.subtitle,
      fontSize = 9.sp,
      lineHeight = 11.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      maxLines = 3
    )
  }
}


@Composable
private fun SoundOptionRow(
  emoji: String,
  title: String,
  subtitle: String,
  selected: Boolean,
  available: Boolean
) {
  val contentAlpha = if (available) 1f else 0.5f
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 3.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
      .padding(10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(22.dp)
        .clip(CircleShape)
        .background(
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = contentAlpha)
        ),
      contentAlignment = Alignment.Center
    ) {
      if (selected) {
        Icon(imageVector = Icons.Default.Check, contentDescription = t("Seçili"), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
      }
    }
    Spacer(modifier = Modifier.width(10.dp))
    if (emoji.isNotEmpty()) Text(emoji, fontSize = 16.sp, modifier = Modifier.alpha(contentAlpha))
    Spacer(modifier = Modifier.width(8.dp))
    Column(modifier = Modifier.weight(1f).alpha(contentAlpha)) {
      Text(title, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
      Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (!available) {
      Text(
        text = t("Yakında"),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
          .padding(horizontal = 8.dp, vertical = 3.dp)
      )
    }
  }
}
