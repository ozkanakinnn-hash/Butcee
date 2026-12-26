package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AppPreferences
import com.example.data.PrayerRepository
import com.example.data.PrayerTimeUtils
import com.example.data.PrayerTimes
import com.example.i18n.t
import com.example.i18n.tx
import com.example.reminder.ReminderScheduler
import com.example.ui.dialogs.LocationSelectorDialog
import com.example.ui.theme.Midnight
import com.example.ui.theme.MidnightBackdrop
import com.example.ui.theme.glassCard
import com.example.util.AutoLocation
import kotlinx.coroutines.launch

/** Bulunan / seçilen yeri kaydeder. Listeden seçilince konum takibi kapanır, GPS ile bulununca açık kalır. */
internal fun saveDetected(prefs: AppPreferences, d: AutoLocation.Detected) {
  prefs.country = d.country; prefs.province = d.province; prefs.district = d.district
  prefs.latitude = d.latitude; prefs.longitude = d.longitude
  prefs.useCoordinates = !d.matchedTurkey
  prefs.autoLocation = true
}

/** "Alarm ve hatırlatıcılar" izin ekranı; açılamazsa uygulama ayarları. */
internal fun openExactAlarmSettings(context: Context) {
  val uri = Uri.parse("package:${context.packageName}")
  val screens = listOfNotNull(
    if (Build.VERSION.SDK_INT >= 31) Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM else null,
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
  screens.firstOrNull { runCatching { context.startActivity(Intent(it, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
}

private enum class Step { PLACE, NOTIFY, EXACT }

/**
 * İlk açılış: tek soru "Neredesin?", ardından o yerin gerçek vakitleri gösterilip ezan bildirimi teklif edilir.
 * Hazır şehir yok, isim sorulmaz, izinler nedeni yazıldıktan sonra istenir. Her adım izin verilmeden de geçilebilir.
 */
@Composable
fun OnboardingScreen(
  prefs: AppPreferences,
  onComplete: () -> Unit,
  modifier: Modifier = Modifier,
  /** Yalnızca testler için: gerçek konum servisi yerine. */
  detect: suspend (Context) -> AutoLocation.Detected? = { AutoLocation.detect(it) },
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  // Uygulama bu ekranda kapatılıp yeniden açılırsa seçilmiş konum tekrar sorulmaz
  var step by rememberSaveable { mutableStateOf(if (prefs.hasLocation) Step.NOTIFY else Step.PLACE) }
  var showList by remember { mutableStateOf(false) }
  var searching by remember { mutableStateOf(false) }
  var problem by remember { mutableStateOf<String?>(null) }

  fun finish() {
    prefs.autoLocationAsked = true
    prefs.isOnboardingCompleted = true
    ReminderScheduler.rescheduleAll(context)
    onComplete()
  }

  // ── Konum ──
  fun findMe() {
    if (searching) return
    searching = true; problem = null
    scope.launch {
      val d = detect(context)
      searching = false
      if (d != null) { saveDetected(prefs, d); step = Step.NOTIFY }
      else {
        problem = tx("Konumun alınamadı. Telefonun konum özelliği kapalı olabilir; şehrini listeden seçebilirsin.",
          "Your location couldn't be read. Location may be turned off; you can choose your city from the list.")
      }
    }
  }
  val askLocation = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
  var askAgain by remember { androidx.compose.runtime.mutableIntStateOf(0) }
  val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    // Boş yanıt: izin penceresi hiç açılmadan iptal edilmiş, kullanıcı reddetmiş değil → bir kez daha sor
    if (granted.isEmpty() && askAgain == 0 && !AutoLocation.hasPermission(context)) askAgain = 1
    else if (granted.values.any { it } || AutoLocation.hasPermission(context)) findMe()
    else {
      problem = tx("Sorun değil, izin vermeden de kullanabilirsin. Şehrini listeden seç.",
        "No problem, you can use the app without it. Choose your city from the list.")
      showList = true
    }
  }

  LaunchedEffect(askAgain) { if (askAgain == 1) { kotlinx.coroutines.delay(700); locationPermission.launch(askLocation) } }

  // ── Bildirim ──
  fun notificationsOn() {
    prefs.notificationsEnabled = true
    ReminderScheduler.rescheduleAll(context)
    if (ReminderScheduler.canBeExact(context)) finish() else step = Step.EXACT
  }
  val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) notificationsOn() else finish() // istemedi: ısrar etme, ana sayfadaki kart sonra hatırlatır
  }

  BackHandler(enabled = step != Step.PLACE) { step = if (step == Step.EXACT) Step.NOTIFY else Step.PLACE }

  MidnightBackdrop(modifier.testTag("onboarding_screen")) {
    Column(
      Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(Modifier.widthIn(max = 460.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(28.dp))
        when (step) {
          Step.PLACE -> {
            AppLogo()
            Spacer(Modifier.height(24.dp))
            Title(tx("Neredesin?", "Where are you?"))
            Body(tx("Ezan vakitleri bulunduğun ilçeye göre dakikası dakikasına gösterilir.",
              "Prayer times are shown to the minute for the place you are in."))
            Spacer(Modifier.height(28.dp))
            BigButton(tx("Konumumu bul", "Find my location"), Icons.Default.MyLocation, "onboarding_gps_button", busy = searching) {
              if (AutoLocation.hasPermission(context)) findMe()
              else locationPermission.launch(askLocation)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
              onClick = { showList = true },
              modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("onboarding_choose_location_button"),
              shape = RoundedCornerShape(16.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Midnight.light),
            ) { Text(tx("Şehrimi listeden seç", "Choose my city"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
            problem?.let {
              Spacer(Modifier.height(16.dp))
              Text(it, color = Midnight.text, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().glassCard(14.dp).padding(14.dp).testTag("onboarding_problem"))
            }
            Spacer(Modifier.height(20.dp))
            Text(tx("Konumun ezan vakitleri, kıble ve hava durumu için kullanılır.", "Your location is used for prayer times, the qibla and the weather."),
              color = Midnight.text2, fontSize = 12.sp, textAlign = TextAlign.Center)
          }

          Step.NOTIFY -> {
            RoundIcon(Icons.Default.Notifications)
            Spacer(Modifier.height(20.dp))
            Title(tx("Ezan vaktinde haber verelim mi?", "Shall we call you to prayer?"))
            Body(tx("Beş vakitte ezan sesiyle bildirim gelir. İstediğin vakti Ayarlar'dan kapatabilirsin.",
              "You get the adhan at the five daily prayers. You can turn any of them off in Settings."))
            Spacer(Modifier.height(20.dp))
            TimesPreview(prefs) { step = Step.PLACE }
            Spacer(Modifier.height(24.dp))
            BigButton(tx("Ezan bildirimini aç", "Turn on the adhan"), Icons.Default.Notifications, "onboarding_notif_button") {
              if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled())
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
              else notificationsOn()
            }
            Later("onboarding_finish_button", tx("Şimdi değil", "Not now")) { finish() }
          }

          Step.EXACT -> {
            // Ayardan izin verilip dönülünce kendiliğinden devam eder
            LifecycleResumeEffect(Unit) {
              if (ReminderScheduler.canBeExact(context)) finish()
              onPauseOrDispose { }
            }
            RoundIcon(Icons.Default.Schedule)
            Spacer(Modifier.height(20.dp))
            Title(tx("Ezan tam dakikasında gelsin", "Get the adhan right on time"))
            Body(tx("Telefonun, uyurken bildirimleri geciktirebilir. Açılan sayfada \"Alarm ve hatırlatıcılar\" iznini açman yeterli.",
              "Your phone may delay notifications while it sleeps. Just turn on \"Alarms & reminders\" on the next page."))
            Spacer(Modifier.height(28.dp))
            BigButton(tx("İzin sayfasını aç", "Open the permission page"), Icons.Default.Schedule, "onboarding_exact_button") { openExactAlarmSettings(context) }
            Later("onboarding_exact_later_button", tx("Sonra", "Later")) { finish() }
          }
        }
      }
    }
  }

  if (showList) {
    LocationSelectorDialog(
      currentCountry = prefs.country, currentCity = prefs.province, currentDistrict = prefs.district,
      onLocationSelected = { country, city, district ->
        prefs.autoLocation = false; prefs.useCoordinates = false
        prefs.country = country; prefs.province = city; prefs.district = district
        problem = null; step = Step.NOTIFY
      },
      onDetected = { saveDetected(prefs, it); problem = null; step = Step.NOTIFY },
      onDismiss = { showList = false },
    )
  }
}

/** Seçilen yerin bugünkü gerçek vakitleri: kullanıcı daha kurulumda doğru yerde olduğunu görür. */
@Composable
private fun TimesPreview(prefs: AppPreferences, onChange: () -> Unit) {
  val context = LocalContext.current
  var times by remember { mutableStateOf<PrayerTimes?>(null) }
  LaunchedEffect(prefs.province, prefs.district) { times = PrayerRepository(context).today() }
  Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp).testTag("onboarding_times")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.LocationOn, contentDescription = null, tint = Midnight.light, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(8.dp))
      Text(listOf(prefs.district, prefs.province).filter { it.isNotBlank() }.distinct().joinToString(", "),
        color = Midnight.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
      TextButton(onClick = onChange) { Text(tx("Değiştir", "Change"), color = Midnight.light) }
    }
    val v = times
    if (v == null) Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(Modifier.size(22.dp), color = Midnight.light, strokeWidth = 2.dp)
    } else {
      val list = listOf(t("İmsak") to v.imsak, t("Öğle") to v.ogle, t("İkindi") to v.ikindi, t("Akşam") to v.aksam, t("Yatsı") to v.yatsi)
      val now = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }
      val next = list.indexOfFirst { PrayerTimeUtils.parseTimeToMinutes(it.second) > now }.coerceAtLeast(0)
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        list.forEachIndexed { i, (name, time) ->
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, fontSize = 12.sp, color = if (i == next) Midnight.light else Midnight.text2, maxLines = 1)
            Text(time, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (i == next) Midnight.light else Midnight.text, maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun Title(text: String) =
  Text(text, color = Midnight.text, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

@Composable
private fun Body(text: String) {
  Spacer(Modifier.height(10.dp))
  Text(text, color = Midnight.text2, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
}

@Composable
private fun BigButton(label: String, icon: ImageVector, tag: String, busy: Boolean = false, onClick: () -> Unit) {
  Button(
    onClick = onClick, enabled = !busy,
    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).testTag(tag),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Midnight.accent, contentColor = Color.White,
      disabledContainerColor = Midnight.accent.copy(alpha = 0.6f), disabledContentColor = Color.White),
  ) {
    if (busy) {
      CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
      Spacer(Modifier.width(10.dp))
      Text(tx("Konumun bulunuyor…", "Finding your location…"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
    } else {
      Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
  }
}

@Composable
private fun Later(tag: String, label: String, onClick: () -> Unit) {
  Spacer(Modifier.height(8.dp))
  TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
    Text(label, color = Midnight.text2, fontSize = 15.sp)
  }
}

@Composable
private fun RoundIcon(icon: ImageVector) = Box(
  Modifier.size(76.dp).clip(CircleShape).background(Midnight.selectedBrush), contentAlignment = Alignment.Center,
) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp)) }

// Not: R.mipmap.ic_launcher uyarlanabilir (XML) simgedir; painterResource onu çizemez ve çöker.
// Bu yüzden simgenin PNG ön katmanı, simge zemini ile aynı degrade üzerinde çizilir.
@Composable
private fun AppLogo() = Box(
  Modifier.size(88.dp).clip(RoundedCornerShape(22.dp))
    .background(Brush.verticalGradient(listOf(Color(0xFF24426C), Color(0xFF0A1C46)))),
  contentAlignment = Alignment.Center,
) {
  androidx.compose.foundation.Image(
    painter = androidx.compose.ui.res.painterResource(com.example.R.drawable.ic_launcher_foreground),
    contentDescription = null,
    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
  )
}
