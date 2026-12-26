package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppPreferences
import com.example.data.DayKey
import com.example.data.FarzVakit
import com.example.data.MercyBook
import com.example.data.MercyDeed
import com.example.data.MercyEvent
import com.example.data.MercyPerson
import com.example.data.PrayerTimeUtils
import com.example.data.VakitYoldasi
import com.example.reminder.ReminderScheduler
import com.example.reminder.ReminderScheduler.Type
import com.example.ui.screens.afterPrayerSteps
import com.example.ui.screens.dayToUtcMillis
import com.example.ui.screens.utcMillisToDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** Vakit Yoldaşı, Rahmet Defteri ve Namazdan Sonra'nın kuralları. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompanionMercyTest {
  private val ctx: Application = ApplicationProvider.getApplicationContext()
  private fun day(k: String) = DayKey.parse(k)

  @Test fun companion_suggestsMostMissed_ignoringUntrackedDays() {
    val log = (1..10).associate { DayKey.addDays("2027-01-20", -it) to if (it % 2 == 0) setOf(1, 2, 3, 4) else setOf(0, 1, 2, 3, 4) } + ("2027-01-20" to setOf(1))
    val s = VakitYoldasi.suggest(log, emptySet(), "2027-01-20")!!
    assertEquals(FarzVakit.SABAH, s.vakit); assertEquals(5, s.missed); assertEquals(10, s.days)
    assertNull(VakitYoldasi.suggest(log, setOf(FarzVakit.SABAH), "2027-01-20"))
    assertNull("az veri", VakitYoldasi.suggest(mapOf("2027-01-19" to setOf(1)), emptySet(), "2027-01-20"))
  }

  @Test fun companion_comesBeforeTheTimeEnds() {
    val p = AppPreferences(ctx)
    p.country = "Türkiye"; p.province = "Manisa"; p.district = "Saruhanlı"; p.useCoordinates = false; p.notificationsEnabled = true
    p.lastImsak = "06:40"; p.lastGunes = "08:10"; p.lastOgle = "13:05"; p.lastIkindi = "15:30"; p.lastAksam = "17:50"; p.lastYatsi = "19:15"
    assertTrue(!ReminderScheduler.isEnabled(p, Type.LAST_IKINDI))
    VakitYoldasi.setEnabled(p, FarzVakit.IKINDI, true)
    assertTrue(ReminderScheduler.isEnabled(p, Type.LAST_IKINDI)); assertTrue(!ReminderScheduler.isEnabled(p, Type.LAST_SABAH))
    val now = day("2027-01-10").timeInMillis
    for ((type, minutes) in listOf(Type.LAST_SABAH to 40, Type.LAST_OGLE to 45, Type.LAST_IKINDI to 45, Type.LAST_AKSAM to 30)) {
      val n = ReminderScheduler.next(ctx, p, type, now)!!
      assertEquals(type.name, minutes * 60_000L, n.target - n.triggerAt)
      assertTrue(n.triggerAt > now)
    }
    val yatsi = Calendar.getInstance().apply { timeInMillis = ReminderScheduler.next(ctx, p, Type.LAST_YATSI, now)!!.triggerAt }
    assertEquals("2027-01-10", DayKey.of(yatsi))
    assertTrue(yatsi.get(Calendar.HOUR_OF_DAY) * 60 + yatsi.get(Calendar.MINUTE) <= PrayerTimeUtils.parseTimeToMinutes("23:30"))
  }

  @Test fun mercy_anniversaryBeforeHolyBeforeThursday() {
    val dad = MercyPerson("1", "Babam", "2020-01-14"); val aunt = MercyPerson("2", "Teyzem")
    val thursday = day("2027-01-14") // perşembe ve babanın yıl dönümü
    val a = MercyBook.event(listOf(dad, aunt), thursday, "Berat Kandili", true)!!
    assertEquals(MercyEvent.Kind.ANNIVERSARY, a.kind); assertEquals(listOf(dad), a.people); assertEquals(7, MercyBook.anniversary(dad, thursday))
    assertTrue(MercyBook.text(a, thursday).second.contains("7. yıl"))
    assertEquals(MercyEvent.Kind.HOLY, MercyBook.event(listOf(aunt), thursday, "Berat Kandili", true)!!.kind)
    assertEquals(MercyEvent.Kind.THURSDAY, MercyBook.event(listOf(aunt), thursday, null, true)!!.kind)
    assertNull(MercyBook.event(listOf(aunt), thursday, null, false)); assertNull(MercyBook.event(emptyList(), thursday, "Berat Kandili", true))
    assertNull("vefat günü yıl dönümü değildir", MercyBook.anniversary(dad, day("2020-01-14")))
  }

  @Test fun home_showsOneCard_mostImportantFirst() {
    fun k(a: Boolean, b: Boolean, c: Boolean) = com.example.ui.components.homeNotice(a, b, c).name
    assertEquals(listOf("NOTIFICATION", "MERCY", "COMPANION", "TIP"), listOf(k(true, true, true), k(false, true, true), k(false, false, true), k(false, false, false)))
  }

  @Test fun fullScreenAds_startOnTheFourthDay() {
    assertEquals(listOf(true, true, true, false), (0..3).map { com.example.util.FullScreenAds.newcomer(it) })
  }

  @Test fun mercy_leapDay() {
    val p = MercyPerson("1", "Dedem", "2020-02-29")
    assertEquals(7, MercyBook.anniversary(p, day("2027-02-28"))); assertEquals(8, MercyBook.anniversary(p, day("2028-02-29")))
    assertNull(MercyBook.anniversary(p, day("2028-02-28"))); assertNull(MercyBook.anniversary(p, day("2027-03-01")))
  }

  @Test fun mercy_recordsUndoesAndKeepsCountsOnEdit() {
    MercyBook.put(ctx, null, "  Babam ", "2020-01-14"); MercyBook.put(ctx, null, "Annem", ""); MercyBook.put(ctx, null, "  ", "")
    val dad = MercyBook.all(ctx).first(); assertEquals(2, MercyBook.all(ctx).size); assertEquals("Babam", dad.name)
    MercyBook.record(ctx, null, MercyDeed.FATIHA); MercyBook.record(ctx, setOf(dad.id), MercyDeed.YASIN); MercyBook.record(ctx, setOf(dad.id), MercyDeed.YASIN, -1)
    MercyBook.put(ctx, dad.id, "Canım babam", dad.died)
    MercyBook.all(ctx).let { assertEquals(listOf(1, 1), it.map { p -> p.fatiha }); assertEquals(0, it[0].yasin); assertEquals("Canım babam", it[0].name) }
    MercyBook.remove(ctx, dad.id); assertEquals(listOf("Annem"), MercyBook.all(ctx).map { it.name })
  }

  @Test fun datePicker_doesNotShiftTheDay() = listOf("1985-03-31", "2020-02-29", "2026-12-25").forEach { assertEquals(it, utcMillisToDay(dayToUtcMillis(it))) }

  @Test fun afterPrayer_hasKursiAndThirtyThreeEach() {
    com.example.data.QuranText.preload(ctx)
    val s = afterPrayerSteps()
    assertEquals(8, s.size); assertEquals(listOf(3, 33, 33, 33), s.map { it.target }.filter { it > 0 })
    assertTrue(s.all { it.arabic.isNotBlank() && it.reading.isNotBlank() && it.meaning.isNotBlank() })
  }

  /** Her t("…") metninin İngilizcesi sözlükte olmalı; yoksa İngilizce telefonda Türkçe görünür. */
  @Test fun everyTranslatedText_hasEnglish() {
    val src = listOf("src/main/java", "app/src/main/java").map { java.io.File(it) }.first { it.isDirectory }
    val files = src.walk().filter { it.extension == "kt" }.map { it.readText() }.toList()
    val keys = files.flatMap { Regex("\"((?:[^\"\\\\]++|\\\\.)*+)\" to \"").findAll(it).map { m -> m.groupValues[1] } }.toSet()
    val missing = files.flatMap { Regex("(?<![\\w.])t\\(\"((?:[^\"\\\\$]++|\\\\.)*+)\"\\)").findAll(it).map { m -> m.groupValues[1] } }.toSet() - keys
    assertEquals(emptySet<String>(), missing)
  }
}
