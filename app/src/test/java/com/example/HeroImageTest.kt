package com.example

import com.example.data.PrayerTimes
import com.example.data.WeatherKind
import com.example.data.WeatherNow
import com.example.ui.components.heroImageFor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class HeroImageTest {
  private val pt = PrayerTimes("06:21", "07:51", "12:52", "15:21", "17:42", "19:07", "", "", "")
  private val rain = WeatherNow(WeatherKind.RAIN, 7, "rain")

  // Vakitler: imsak 06:21, güneş 07:51, öğle 12:52, ikindi 15:21, akşam 17:42, yatsı 19:07
  private fun at(h: Int, m: Int, month: Int = Calendar.MARCH) = heroImageFor(pt, rain, h * 60 + m, month)

  @Test fun vakteBagliGorsel() {
    assertEquals(R.drawable.home_hero_0000, at(0, 0))
    assertEquals(R.drawable.home_hero_0000, at(5, 20))
    assertEquals(R.drawable.home_hero_0500, at(5, 21))
    assertEquals(R.drawable.home_hero_0630, at(6, 21))
    assertEquals(R.drawable.home_hero_0800, at(7, 51))
    assertEquals(R.drawable.home_hero_1000, at(9, 21))
    assertEquals(R.drawable.home_hero_1200, at(12, 52))
    assertEquals(R.drawable.home_hero_1500, at(15, 21))
    assertEquals(R.drawable.home_hero_1700, at(16, 27))
    assertEquals(R.drawable.home_hero_1900, at(17, 17))
    assertEquals(R.drawable.home_hero_2030, at(17, 42))
    assertEquals(R.drawable.home_hero_2130, at(19, 7))
    assertEquals(R.drawable.home_hero_2300, at(20, 7))
    assertEquals(R.drawable.home_hero_2300, at(23, 59))
  }

  @Test fun yazGeceDilimiTasmaz() {
    val summer = PrayerTimes("03:20", "05:30", "13:10", "17:05", "20:40", "22:30", "", "", "")
    assertEquals(R.drawable.home_hero_2130, heroImageFor(summer, null, 23 * 60 + 10, Calendar.JUNE))
    assertEquals(R.drawable.home_hero_2300, heroImageFor(summer, null, 23 * 60 + 40, Calendar.JUNE))
    assertEquals(R.drawable.home_hero_0500, heroImageFor(summer, null, 2 * 60 + 30, Calendar.JUNE))
  }

  @Test fun ocakAksamKarli() {
    assertEquals(R.drawable.home_mosque_karli, at(18, 0, Calendar.JANUARY))
  }
}
