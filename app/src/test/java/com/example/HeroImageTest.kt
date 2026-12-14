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

  @Test fun vakteGoreGorsel() {
    assertEquals(R.drawable.home_mosque_sabah, heroImageFor(pt, rain, 8 * 60, Calendar.MARCH))
    assertEquals(R.drawable.home_mosque_ogle, heroImageFor(pt, rain, 13 * 60, Calendar.MARCH))
    assertEquals(R.drawable.home_mosque_aksam, heroImageFor(pt, null, 18 * 60, Calendar.MARCH))
    assertEquals(R.drawable.home_mosque_yatsi, heroImageFor(pt, null, 23 * 60, Calendar.JANUARY))
  }

  @Test fun ocakAksamKarli() {
    assertEquals(R.drawable.home_mosque_karli, heroImageFor(pt, null, 18 * 60, Calendar.JANUARY))
  }
}
