package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.Course
import com.example.data.DayKey
import com.example.data.DietTag
import com.example.data.FarzVakit
import com.example.data.Ingredient
import com.example.data.KazaStore
import com.example.data.MenuPlanner
import com.example.data.PrayerLog
import com.example.data.PrayerTimes
import com.example.data.RecipeBook
import com.example.data.RecipeStore
import com.example.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** Namaz takibi (PrayerLog, otomatik kaza) ve tarif/menü mantığı. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackingRecipesTest {
  private val ctx: Context get() = ApplicationProvider.getApplicationContext()
  private val times = PrayerTimes("05:45", "07:10", "12:30", "15:20", "17:45", "19:10", "", "Manisa", "Saruhanlı")

  @Before fun setUp() { AppLanguage.current = "tr" }

  private fun at(h: Int, m: Int) = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }

  @Test fun currentVakitAndMarkTarget() {
    assertEquals(null, PrayerLog.currentVakit(times, at(4, 0)))
    assertEquals(FarzVakit.SABAH, PrayerLog.currentVakit(times, at(6, 0)))
    assertEquals(FarzVakit.OGLE, PrayerLog.currentVakit(times, at(13, 0)))
    val now = at(3, 0)
    val (v, day) = PrayerLog.markTarget(times, now)
    assertEquals(FarzVakit.YATSI, v)
    assertEquals(DayKey.addDays(DayKey.of(now), -1), day)
    assertEquals(listOf(FarzVakit.SABAH, FarzVakit.OGLE, FarzVakit.IKINDI), PrayerLog.enteredVakits(times, at(16, 0)))
  }

  @Test fun toggleAndStreak() {
    val today = DayKey.today()
    PrayerLog.toggle(ctx, FarzVakit.OGLE, today)
    assertTrue(PrayerLog.isPrayed(ctx, FarzVakit.OGLE, today))
    PrayerLog.toggle(ctx, FarzVakit.OGLE, today)
    assertFalse(PrayerLog.isPrayed(ctx, FarzVakit.OGLE, today))
    for (d in 1..3) FarzVakit.entries.forEach { PrayerLog.set(ctx, it, DayKey.addDays(today, -d), true) }
    assertEquals(3, PrayerLog.streak(ctx, today))
  }

  @Test fun autoKazaAddsUnmarkedOnlyOnTrackedDaysOnce() {
    val today = DayKey.today()
    val y = DayKey.addDays(today, -1)
    PrayerLog.set(ctx, FarzVakit.SABAH, y, true)
    PrayerLog.set(ctx, FarzVakit.OGLE, y, true)
    val k = KazaStore(ctx)
    val before = KazaStore.Vakit.entries.sumOf { k.remaining(it) }
    PrayerLog.applyAutoKaza(ctx, times, at(13, 0))
    val after = KazaStore.Vakit.entries.sumOf { k.remaining(it) }
    assertEquals(3, after - before)            // ikindi, akşam, yatsı
    PrayerLog.applyAutoKaza(ctx, times, at(14, 0))
    assertEquals(after, KazaStore.Vakit.entries.sumOf { k.remaining(it) })  // ikinci kez sayılmaz
  }

  @Test fun recipesLoadAndScale() {
    val all = RecipeBook.all(ctx)
    assertEquals(41, all.size)
    assertTrue(Course.entries.all { c -> all.any { it.course == c } })
    AppLanguage.current = "tr" // önceki testin arka plan işi dili değiştirmiş olabilir
    assertEquals("1 ½ su bardağı kırmızı mercimek", Ingredient("1|su bardağı|kırmızı mercimek").text(1.5))
    assertEquals("kimyon, pul biber, kararınca", Ingredient("|| kimyon, pul biber").text(2.0))
    assertNotNull(RecipeBook.match(ctx, "Süzme Mercimek Çorbası"))
  }

  @Test fun dietExclusionAdaptsMenuAndOverrideWins() {
    val key = "2027-02-08"
    MenuPlanner.setExcluded(ctx, setOf(DietTag.ET))
    val menu = MenuPlanner.iftar(ctx, 1, key)   // 1. gün: Hünkar Beğendi (et) → uyarlanır
    val main = menu.first { it.course == Course.MAIN }
    assertTrue(main.adapted)
    assertFalse(DietTag.ET in main.recipe!!.dietTags)
    val alt = MenuPlanner.alternatives(ctx, Course.SOUP, 1).first()
    MenuPlanner.setOverride(ctx, alt.id, Course.SOUP, key)
    assertEquals(alt.id, MenuPlanner.iftar(ctx, 1, key).first { it.course == Course.SOUP }.recipe?.id)
    MenuPlanner.setExcluded(ctx, emptySet())
  }

  @Test fun favoritesAndHistory() {
    RecipeStore.toggleFavorite(ctx, "mercimek")
    assertTrue(RecipeStore.isFavorite(ctx, "mercimek"))
    RecipeStore.markCooked(ctx, "mercimek")
    RecipeStore.markCooked(ctx, "mercimek")   // aynı gün tekrar eklenmez
    assertEquals(1, RecipeStore.cookedCount(ctx, "mercimek"))
  }
}
