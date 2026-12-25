package com.example

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.AladhanSource
import com.example.data.AppPreferences
import com.example.data.DayKey
import com.example.data.DiyanetSource
import com.example.data.PrayerTable
import com.example.reminder.DailyReminderMessages
import com.example.reminder.ReminderReceiver
import com.example.reminder.ReminderScheduler
import com.example.reminder.ReminderScheduler.Type
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** Vakit denetimi: her bildirim, ekrandaki tabloyla aynı günün aynı dakikasında gelmeli. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationTimingTest {
  private val ctx: Application = ApplicationProvider.getApplicationContext()
  private val prefs = AppPreferences(ctx)
  private val oldTz = TimeZone.getDefault()
  private fun res(n: String) = javaClass.classLoader!!.getResource(n)!!.readText()
  private val year by lazy { DiyanetSource.parseYearTable(res("diyanet_istanbul_2027_yillik.html")) }
  private val five = listOf(Type.PRAYER_IMSAK, Type.PRAYER_OGLE, Type.PRAYER_IKINDI, Type.PRAYER_AKSAM, Type.PRAYER_YATSI)

  @Before fun setUp() {
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))
    prefs.isOnboardingCompleted = true; prefs.language = "tr"
    prefs.country = "Türkiye"; prefs.province = "İstanbul"; prefs.district = "İstanbul"; prefs.useCoordinates = false
    prefs.notificationsEnabled = true
  }
  @After fun tearDown() = TimeZone.setDefault(oldTz)

  private fun storeOfficial(month: String? = null, withYear: Boolean = true) {
    val e = ctx.getSharedPreferences("diyanet_source_v1", Context.MODE_PRIVATE).edit().putString("id|turkiye|istanbul|istanbul", "9541")
    month?.let { e.putString("month|9541", it) }
    if (withYear) e.putString("year|9541", JSONArray().apply {
      year.forEach { put(JSONObject().put("MiladiTarihKisa", it.date).put("Imsak", it.imsak).put("Gunes", it.gunes).put("Ogle", it.ogle).put("Ikindi", it.ikindi).put("Aksam", it.aksam).put("Yatsi", it.yatsi)) }
    }.toString())
    e.commit()
  }
  private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0) = GregorianCalendar(y, m - 1, d, h, min, s).timeInMillis
  private fun text(ms: Long) = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.ROOT).format(java.util.Date(ms))
  private fun next(t: Type, now: Long) = ReminderScheduler.next(ctx, prefs, t, now)
  private fun fire(type: Type, target: Long = System.currentTimeMillis()) = ReminderReceiver().onReceive(ctx, Intent()
    .putExtra(ReminderScheduler.EXTRA_TYPE, type.name).putExtra(ReminderScheduler.EXTRA_TARGET_MILLIS, target))
  private fun posted() = shadowOf(ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications
  private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
  private fun Notification.body() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

  @Test fun officialYearTable_365days_and_matchesMonthTable() {
    assertEquals(365, year.size)
    val month = DiyanetSource.parseAll(res("diyanet_istanbul_2026_12.json"))
    val common = month.filter { m -> year.any { it.date == m.date } }
    assertTrue(common.size >= 20)
    common.forEach { m -> assertEquals(m.copy(kibleSaati = null), year.first { it.date == m.date }) }
  }

  /** Bütün 2027: uygulama hiç açılmadan, her alarm çaldığında bir sonrakini kurarak 365 gün × 5 vakit. */
  @Test fun wholeYear_everyPrayerExactlyOnce_onTheOfficialMinute() {
    storeOfficial()
    for ((type, pick) in five.zip(listOf<(DiyanetSource.Day) -> String>({ it.imsak }, { it.ogle }, { it.ikindi }, { it.aksam }, { it.yatsi }))) {
      var now = at(2026, 12, 31, 23, 59, 30)
      for (d in year) {
        val n = next(type, now)!!
        assertEquals("$type", "${d.date} ${pick(d)}", text(n.triggerAt))
        now = n.triggerAt + 300 // alarm çaldı, alıcı 0,3 sn sonra yeniden kurdu
      }
    }
  }

  @Test fun openingAppSecondsBefore_doesNotLoseTodaysAdhan() {
    storeOfficial()
    val ogle = year.first { it.date == "05.03.2027" }.ogle
    val (h, m) = ogle.split(":").map { it.toInt() }
    val t = at(2027, 3, 5, h, m)
    assertEquals(t, next(Type.PRAYER_OGLE, t - 5_000)!!.triggerAt)
    assertEquals("06.03.2027", text(next(Type.PRAYER_OGLE, t)!!.triggerAt).substringBefore(" "))
  }

  @Test fun beforeReminders_areScheduledAndShown() {
    storeOfficial()
    prefs.remindBeforeOgle = true; prefs.remindBeforeOgleMinutes = 20
    prefs.remindBeforeIkindi = true; prefs.remindBeforeYatsi = true
    val now = at(2027, 6, 10, 1, 0); val d = year.first { it.date == "10.06.2027" }
    val n = next(Type.BEFORE_OGLE, now)!!
    assertEquals("10.06.2027 ${d.ogle}", text(n.target)); assertEquals(20 * 60_000L, n.target - n.triggerAt)
    assertEquals("10.06.2027 ${d.yatsi}", text(next(Type.BEFORE_YATSI, now)!!.target))
    fire(Type.BEFORE_IKINDI, System.currentTimeMillis() + 15 * 60_000L)
    assertEquals("İkindi vaktine 15 dakika kaldı", posted().single().title())
  }

  @Test fun beforeReminder_thatArrivesAfterThePrayer_isNotShown() {
    prefs.remindBeforeOgle = true
    fire(Type.BEFORE_OGLE, System.currentTimeMillis() - 60_000L)
    assertEquals(0, posted().size)
  }

  @Test fun aksamReminder_outsideRamadan_onlyIfUserChoseIt() {
    val t = at(2027, 6, 10, 20, 0) + 0L
    val target = System.currentTimeMillis() + 15 * 60_000L
    assertTrue(t > 0)
    fire(Type.IFTAR, target); assertEquals(0, posted().size)
    prefs.remindBeforeIftar = true
    fire(Type.IFTAR, target); assertEquals("Akşam vaktine 15 dakika kaldı", posted().single().title())
  }

  /** Başka hesap yöntemi seçildiyse ekran da bildirim de o takvimi kullanır (eskiden bildirim Diyanet saatinde geliyordu). */
  @Test fun otherMethod_usesItsOwnCalendar() {
    storeOfficial()
    prefs.calcMethod = 3
    ctx.getSharedPreferences("aladhan_months_v1", Context.MODE_PRIVATE).edit()
      .putString(AladhanSource.key(prefs), JSONObject().put("10.06.2027", JSONArray(listOf("03:00", "05:30", "13:11", "17:09", "20:33", "22:22"))).toString()).commit()
    assertEquals("10.06.2027 13:11", text(next(Type.PRAYER_OGLE, at(2027, 6, 10, 1, 0))!!.triggerAt))
  }

  /** Koordinat modunda (yurt dışı) her gün kendi saatini alır; bugünün saati ertesi güne kopyalanmaz. */
  @Test fun coordinates_offline_everyDayIsRecomputed() {
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
    prefs.country = "Almanya"; prefs.province = "Berlin"; prefs.district = "Berlin"
    prefs.useCoordinates = true; prefs.latitude = 52.52; prefs.longitude = 13.405
    val a = next(Type.PRAYER_AKSAM, at(2027, 3, 1, 12, 0))!!.triggerAt
    val b = next(Type.PRAYER_AKSAM, at(2027, 3, 8, 12, 0))!!.triggerAt
    val shift = ((b - a) - 7 * 86_400_000L) / 60_000
    assertTrue("bir haftada akşam $shift dk ileri", shift in 10..15)
    assertEquals(PrayerTable.Source.ESTIMATE, PrayerTable.day(ctx, prefs, GregorianCalendar(2027, 2, 1))!!.source)
  }

  @Test fun aladhanMonth_parsed_withFajrAsImsak() {
    fun day(d: String) = """{"timings":{"Fajr":"06:09 (CET)","Sunrise":"08:10 (CET)","Dhuhr":"12:11 (CET)","Asr":"13:45 (CET)","Maghrib":"16:03 (CET)","Isha":"17:57 (CET)","Imsak":"05:59 (CET)"},"date":{"gregorian":{"date":"$d"}},"meta":{"latitude":52.52,"longitude":13.405,"timezone":"Europe/Berlin"}}"""
    val m = AladhanSource.parseMonth("""{"data":[${day("25-12-2026")},${day("26-12-2026")}]}""", diyanet = false)
    assertEquals(listOf("06:09", "08:10", "12:11", "13:45", "16:03", "17:57"), m["25.12.2026"])
    assertEquals(2, m.size)
  }

  @Test fun widgets_useThatDaysTable_notYesterdaysSavedTimes() {
    storeOfficial()
    prefs.lastImsak = "01:01"
    val d = year.first { it.date == "10.06.2027" }
    assertEquals(listOf(d.imsak, d.gunes, d.ogle, d.ikindi, d.aksam, d.yatsi),
      com.example.widget.WidgetUpdater.times(ctx, prefs, GregorianCalendar(2027, 5, 10, 0, 5)))
  }

  @Test fun noLocationYet_noPrayerAlarm_noInventedCity() {
    ctx.getSharedPreferences("ramazan_rehberi_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    assertEquals("", prefs.province); assertFalse(prefs.hasLocation)
    prefs.notificationsEnabled = true
    five.forEach { assertNull(next(it, System.currentTimeMillis())) }
    assertNull(PrayerTable.day(ctx, prefs, Calendar.getInstance()))
  }

  @Test fun oldUserWithoutSavedCity_keepsWhatWasOnScreen() {
    ctx.getSharedPreferences("ramazan_rehberi_prefs", Context.MODE_PRIVATE).edit().clear().putBoolean("key_onboarding_completed", true).commit()
    assertEquals("Manisa", prefs.province); assertEquals("Saruhanlı", prefs.district)
  }

  @Test fun rescheduleAll_setsExactAlarmsForAllFivePrayers() {
    storeOfficial(res("diyanet_istanbul_2026_12.json"))
    ReminderScheduler.rescheduleAll(ctx)
    val alarms = shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms
    val types = alarms.mapNotNull { a -> a.operation?.let { shadowOf(it).savedIntent.getStringExtra(ReminderScheduler.EXTRA_TYPE) } }
    five.forEach { assertTrue(it.name, it.name in types) }
    assertTrue(Type.DAILY.name in types)
    assertEquals("her tür en çok bir kez", types.size, types.toSet().size)
  }

  // ── Metinler ──
  @Test fun texts_turkishAndEnglish() {
    fire(Type.PRAYER_IKINDI)
    assertTrue(posted().single().body(), posted().single().body().contains("ikindi namazı vakti girdi"))
    prefs.language = "en"
    fire(Type.PRAYER_IKINDI)
    val n = posted().single() // aynı kimlik: yenisi eskisinin yerine geçer
    assertEquals("Asr time", n.title()); assertTrue(n.body(), n.body().startsWith("It is time for Asr"))
  }

  @Test fun veryLateAdhan_isSilentInfo_notAdhanSound() {
    fire(Type.PRAYER_OGLE, System.currentTimeMillis() - 45 * 60_000L)
    assertEquals("ramazan_rehberi_ney_v1", posted().single().channelId)
  }

  // ── Günlük hatırlatma ──
  @Test fun daily_onlyIfAppNotOpenedToday() {
    prefs.lastOpenDay = DayKey.today()
    fire(Type.DAILY); assertEquals(0, posted().size)
    prefs.lastOpenDay = DayKey.addDays(DayKey.today(), -1)
    fire(Type.DAILY); assertEquals(1, posted().size)
    assertEquals("ramazan_rehberi_gunluk_v1", posted().single().channelId)
  }

  @Test fun daily_respectsSwitches() {
    prefs.dailyReminder = false; fire(Type.DAILY); assertEquals(0, posted().size)
    prefs.dailyReminder = true; prefs.notificationsEnabled = false; fire(Type.DAILY); assertEquals(0, posted().size)
  }

  @Test fun daily_oncePerDay_atChosenTime_andNeverOnTopOfYatsi() {
    storeOfficial(); prefs.dailyReminderTime = "21:00"
    var now = at(2026, 12, 31, 23, 0)
    for (d in year.dropLast(1)) {
      val n = next(Type.DAILY, now)!!
      assertEquals(d.date, text(n.triggerAt).substringBefore(" "))
      val (h, m) = d.yatsi.split(":").map { it.toInt() }
      val clock = text(n.triggerAt).substringAfter(" ").split(":").map { it.toInt() }
      assertTrue(d.date, Math.abs((clock[0] * 60 + clock[1]) - (h * 60 + m)) >= 15)
      now = n.triggerAt + 1000
    }
  }

  @Test fun daily_messagesRotate_andAreTranslated() {
    val c = GregorianCalendar(2027, 0, 1, 21, 0)
    val seen = (0 until DailyReminderMessages.size).map { DailyReminderMessages.forDay(false, c).also { c.add(Calendar.DAY_OF_MONTH, 1) } }
    assertEquals(DailyReminderMessages.size, seen.toSet().size)
    assertTrue(seen.any { it.first == "Bugün ahiretin için ne yaptın?" })
    assertNotNull(DailyReminderMessages.forDay(true, c))
  }

  @Test fun kazaFastReminder_onlyWithDebt() {
    assertFalse(ReminderScheduler.isEnabled(prefs, Type.KAZA_FAST))
    prefs.kazaDebtCount = 3
    assertTrue(ReminderScheduler.isEnabled(prefs, Type.KAZA_FAST))
    val n = next(Type.KAZA_FAST, at(2027, 6, 11, 12, 0))!! // Cuma → Pazar akşamı
    assertEquals("13.06.2027 19:30", text(n.triggerAt))
  }

  // ── Kıble ──
  /** İ, Ş, Ç, Ğ, Ü, Ö geçen 25 il bulunamıyor, konum izni olmayan kullanıcıda pusula hiç açılmıyordu. */
  @Test fun qibla_all81Provinces_haveCoordinates() {
    com.example.util.PrayerCalc.provinceCoords.forEach { (name, c) ->
      val q = com.example.qibla.QiblaPlaces.coordinates(name, "Merkez")
      assertNotNull(name, q)
      assertTrue("$name $q $c", Math.abs(q!!.first - c.first) < 0.6 && Math.abs(q.second - c.second) < 0.6)
    }
    assertEquals(81, com.example.util.PrayerCalc.provinceCoords.size)
  }

  @Test fun offlineLocation_fallsBackToNearestProvince_onlyInsideTurkey() {
    val d = com.example.util.AutoLocation.nearestProvince(41.02, 29.0)!!
    assertEquals("İstanbul", d.province); assertTrue(d.provinceOnly)
    assertNull(com.example.util.AutoLocation.nearestProvince(52.52, 13.4))
  }

  /** Android 8–10 çökmesi: sistem dört yöntemi de çağırır, sınıf hepsini kendisi tanımlamalı. */
  @Test fun locationListener_definesEveryMethodOldAndroidCalls() {
    val declared = com.example.util.AutoLocation.singleListener { }.javaClass.declaredMethods.map { it.name }
    listOf("onLocationChanged", "onStatusChanged", "onProviderEnabled", "onProviderDisabled").forEach { assertTrue(it, it in declared) }
  }

  @Test fun language_followsPhone_onlyOnFreshInstall() {
    val sp = ctx.getSharedPreferences("ramazan_rehberi_prefs", Context.MODE_PRIVATE)
    sp.edit().clear().commit(); prefs.initLanguageFromPhone("de"); assertEquals("en", prefs.language)
    sp.edit().clear().commit(); prefs.initLanguageFromPhone("tr"); assertEquals("tr", prefs.language)
    sp.edit().clear().putBoolean("key_onboarding_completed", true).commit(); prefs.initLanguageFromPhone("en"); assertEquals("tr", prefs.language)
  }
}
