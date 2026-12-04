package akinai.minikgurme

import akinai.minikgurme.billing.PlusManager
import akinai.minikgurme.community.WriteQuota
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Topluluk yazma kotaları (model C). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WriteQuotaTest {
    private var day = "2026-12-07" // Pazartesi

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        akinai.minikgurme.data.local.PlatformContext.init(ctx)
        ctx.getSharedPreferences("community", Context.MODE_PRIVATE).edit().clear().commit()
        PlusManager.purchasesEnabled = true
        WriteQuota.today = { day }
    }

    @After
    fun tearDown() { WriteQuota.today = { akinai.minikgurme.util.DateKit.todayIso() } }

    @Test
    fun freeRepliesThenRewardedBonusThenNextDay() {
        repeat(3) { assertTrue(WriteQuota.canReply(false)); WriteQuota.onReplied(false) }
        assertFalse(WriteQuota.canReply(false))
        assertEquals(0, WriteQuota.repliesLeft(false))
        assertTrue(WriteQuota.canEarnWithAd(false))
        WriteQuota.grantAdBonus()
        assertEquals(3, WriteQuota.repliesLeft(false))
        repeat(4) { WriteQuota.grantAdBonus() }
        assertFalse("Günde en çok 5 reklam", WriteQuota.canEarnWithAd(false))
        day = "2026-12-08"
        assertEquals(3, WriteQuota.repliesLeft(false))
        assertTrue(WriteQuota.canEarnWithAd(false))
    }

    @Test
    fun plusHasUnlimitedRepliesAndThreePostsPerDay() {
        repeat(20) { WriteQuota.onReplied(true) }
        assertNull(WriteQuota.repliesLeft(true))
        assertTrue(WriteQuota.canReply(true))
        assertFalse(WriteQuota.canEarnWithAd(true))
        repeat(3) { assertTrue(WriteQuota.canPost(true)); WriteQuota.onPosted(true) }
        assertFalse(WriteQuota.canPost(true))
        day = "2026-12-08"
        assertEquals(3, WriteQuota.postsLeft(true))
    }

    @Test
    fun freeMembersOnePostPerWeek() {
        assertTrue(WriteQuota.canPost(false)); WriteQuota.onPosted(false)
        assertFalse(WriteQuota.canPost(false))
        day = "2026-12-13" // aynı haftanın Pazarı
        assertFalse(WriteQuota.canPost(false))
        day = "2026-12-14" // yeni hafta (Pazartesi)
        assertTrue(WriteQuota.canPost(false))
    }

    @Test
    fun whenPlusNotSoldEveryoneGetsPlusRules() {
        PlusManager.purchasesEnabled = false
        try {
            repeat(10) { WriteQuota.onReplied(false) }
            assertTrue(WriteQuota.canReply(false))
            assertEquals(3, WriteQuota.postsLeft(false))
        } finally { PlusManager.purchasesEnabled = true }
    }
}
