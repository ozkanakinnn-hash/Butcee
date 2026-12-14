package com.example

import com.example.data.DailyWish
import com.example.data.IslamicDays
import com.example.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DailyWishTest {
  private fun cal(key: String): Calendar = Calendar.getInstance().apply {
    val (y, m, d) = key.split("-").map { it.toInt() }
    clear(); set(y, m - 1, d, 12, 0)
  }

  @Test fun changesDailyAndSpecialDays() {
    AppLanguage.current = "tr"
    // Sıradan iki ardışık gün (Cuma olmayan) farklı dilek gösterir
    assertNotEquals(DailyWish.forToday(cal("2026-12-14")), DailyWish.forToday(cal("2026-12-15")))
    // Cuma
    assertTrue(DailyWish.forToday(cal("2026-12-18")).contains("Cuma", ignoreCase = true) ||
      DailyWish.forToday(cal("2026-12-18")).contains("mübarek"))
    // Bayram ve kandil günleri o güne özel
    val days = IslamicDays.forYear(2027)
    val bayram = days.entries.first { it.value.title.contains("Kurban Bayramı 1") }.key
    assertTrue(DailyWish.forToday(cal(bayram)).contains("Kurban"))
    val arefe = days.entries.first { it.value.title.contains("Arefe") }.key
    assertTrue(DailyWish.forToday(cal(arefe)).contains("Arefe"))
    val berat = days.entries.first { it.value.title.contains("Berat") }.key
    assertEquals(true, DailyWish.forToday(cal(berat)).isNotBlank())
  }
}
