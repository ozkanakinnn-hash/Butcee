package com.example.wear

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Saatin kendi vakit kaynağı: AlAdhan ayrıştırma + telefon / saat önceliği. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WearPrayerSourceTest {
  private val ctx: Context get() = ApplicationProvider.getApplicationContext()
  private val today get() = WearPrayerSource.todayKey()

  private fun sample(day: String): String {
    val (y, m, d) = day.split("-")
    return """{"code":200,"data":[{"timings":{"Fajr":"06:41 (+03)","Sunrise":"08:10 (+03)","Dhuhr":"13:06 (+03)","Asr":"15:28 (+03)","Maghrib":"17:52 (+03)","Isha":"19:15 (+03)","Imsak":"06:31 (+03)"},
      "date":{"gregorian":{"date":"$d-$m-$y"}}}]}"""
  }

  @Test fun parses_calendar() {
    val map = WearPrayerSource.parseCalendar(sample("2026-12-23"))
    assertEquals(listOf("06:41", "08:10", "13:06", "15:28", "17:52", "19:15"), map["2026-12-23"])
  }

  @Test fun own_times_used_without_phone_and_phone_wins_when_synced_today() {
    val store = WearStore(ctx)
    assertTrue(store.needsOwnSource()); assertFalse(store.hasData())
    store.saveMonth(2026, 12, 38.7, 27.6, WearPrayerSource.parseCalendar(sample(today)))
    assertFalse(store.needsOwnSource())
    assertEquals("06:41", store.times()[0])
    assertEquals("Saat konumu • Diyanet yöntemi", store.place(false))
    store.save(mapOf("imsak" to "06:40", "gunes" to "08:09", "ogle" to "13:05", "ikindi" to "15:27", "aksam" to "17:51", "yatsi" to "19:14", "place" to "Manisa / Saruhanlı", "lang" to "tr"))
    assertEquals("06:40", store.times()[0])
    assertEquals("Manisa / Saruhanlı", store.place(false))
  }
}
