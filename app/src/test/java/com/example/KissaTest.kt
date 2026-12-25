package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DayKey
import com.example.data.Kissa
import com.example.data.KissaStore
import com.example.data.KissaText
import com.example.data.UsageStats
import com.example.ui.components.WelcomeTip
import com.example.ui.components.welcomeTip
import com.example.util.NotificationHelper
import com.example.util.ReviewPrompt
import com.example.util.VideoLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Günün Kıssası havuzu ve sırası, ilk hafta kartları, puan penceresi koşulları. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KissaTest {
  private val ctx: Application = ApplicationProvider.getApplicationContext()
  private fun k(id: String, title: String = id) = KissaText(title, "m", "x", "d", "k").let { Kissa(id, it, it) }

  @Test fun pool_60stories_bothLanguages_withSource() {
    val all = KissaStore.all(ctx)
    assertEquals(60, all.size)
    all.forEach { s ->
      assertTrue(s.id, s.tr.source.contains("suresi") || s.tr.source.contains("Buhârî") || s.tr.source.contains("Müslim"))
      listOf(s.tr, s.en).forEach { assertTrue(s.id, it.body.length in 250..900 && it.title.length <= 45 && it.hook.length <= 70) }
    }
  }

  @Test fun everyDayNewStory_thenStartsAgainFromTheOldest() {
    var day = "2027-01-01"; val seen = mutableListOf<String>()
    repeat(60) { val s = KissaStore.today(ctx, day)!!; assertEquals(s.id, KissaStore.today(ctx, day)!!.id); seen += s.id; day = DayKey.addDays(day, 1) }
    assertEquals(60, seen.toSet().size)
    repeat(60) { assertEquals(seen[it], KissaStore.today(ctx, day)!!.id); day = DayKey.addDays(day, 1) }
  }

  @Test fun daysWithoutTheApp_doNotUseUpStories() {
    val first = KissaStore.today(ctx, "2027-01-01")!!.id
    val next = KissaStore.today(ctx, "2027-02-01")!!.id
    val ids = KissaStore.all(ctx).map { it.id }
    assertEquals(ids.indexOf(first) + 1, ids.indexOf(next))
    assertEquals(listOf(first), KissaStore.previous(ctx, "2027-02-01").map { it.id })
  }

  @Test fun remotePool_fixesTextAndAddsNewOnesAtTheEnd() {
    val m = KissaStore.merge(listOf(k("a"), k("b")), listOf(k("yeni"), k("b", "düzeltildi")))
    assertEquals(listOf("a", "b", "yeni"), m.map { it.id }); assertEquals("düzeltildi", m[1].tr.title)
    // Hepsi gösterilmişken havuza eklenen kıssa hemen ertesi gün gelir
    assertEquals("yeni", KissaStore.pick(m.map { it.id }, mapOf("a" to "2027-01-01", "b" to "2027-01-02"), "2027-01-03"))
  }

  @Test fun brokenRemoteFile_isIgnored() {
    assertTrue(KissaStore.parse("<html>404</html>").isEmpty())
    assertTrue(KissaStore.parse("""{"kissalar":[{"id":"x","tr":{"baslik":"a"}}]}""").isEmpty())
  }

  @Test fun storyNotification_opensThatStory() {
    NotificationHelper.sendDailyReminder(ctx, "Kuyudan saraya", "…", 7304, kissaId = "yusuf-affi")
    val n = shadowOf(ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications.single()
    val i = shadowOf(n.contentIntent).savedIntent
    assertEquals("yusuf-affi", i.getStringExtra(MainActivity.EXTRA_KISSA)); assertEquals(MainActivity::class.java.name, i.component!!.className)
  }

  @Test fun welcomeTips_oneADay_widgetStaysUntilClosed() {
    val none = { _: WelcomeTip -> false }
    assertEquals(WelcomeTip.QIBLA, welcomeTip(0, true, none)); assertEquals(WelcomeTip.WIDGET, welcomeTip(1, true, none))
    assertEquals(WelcomeTip.STORY, welcomeTip(2, true, none)); assertEquals(WelcomeTip.WIDGET, welcomeTip(30, true, none))
    assertNull(welcomeTip(1, false, none)); assertEquals(WelcomeTip.MERCY, welcomeTip(30, true) { it == WelcomeTip.WIDGET })
    assertNull(welcomeTip(30, true) { it == WelcomeTip.WIDGET || it == WelcomeTip.MERCY })
  }

  @Test fun usage_countsDaysInARow() {
    UsageStats.touch(ctx, false, "2027-01-01"); UsageStats.touch(ctx, false, "2027-01-02"); UsageStats.touch(ctx, false, "2027-01-02")
    assertEquals(2, UsageStats.runOfDays(ctx)); assertEquals(1, UsageStats.dayNumber(ctx, "2027-01-02"))
    UsageStats.touch(ctx, false, "2027-01-05"); assertEquals(1, UsageStats.runOfDays(ctx)); assertEquals(4, UsageStats.dayNumber(ctx, "2027-01-05"))
  }

  @Test fun review_onlyAfterAGoodMoment_andRarely() {
    val never = Long.MAX_VALUE; val month = 30L * 86_400_000L
    assertTrue(ReviewPrompt.shouldAsk(3, 3, 0, 0, never, false))
    assertFalse("ilk günler", ReviewPrompt.shouldAsk(2, 3, 5, 3, never, false))
    assertFalse("yeni soruldu", ReviewPrompt.shouldAsk(90, 9, 9, 9, month, false))
    assertFalse("ezan vakti", ReviewPrompt.shouldAsk(9, 9, 9, 9, never, true))
    assertFalse("iyi an yok", ReviewPrompt.shouldAsk(9, 1, 1, 0, never, false))
  }

  @Test fun kaabaBackups_alwaysAtLeastOne() {
    assertEquals(listOf(VideoLinks.DEFAULT_KABE), VideoLinks.parseVideos(null))
    assertEquals(listOf("AAAAAAAAAAA", "BBBBBBBBBBB", VideoLinks.DEFAULT_KABE), VideoLinks.parseVideos("AAAAAAAAAAA, https://youtu.be/BBBBBBBBBBB"))
  }
}
