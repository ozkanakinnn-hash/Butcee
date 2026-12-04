package akinai.minikgurme.community

import akinai.minikgurme.shared.KeyValueStore
import akinai.minikgurme.util.DateKit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus

/**
 * Toplulukta yazma hakları (model C):
 * - Ücretsiz: günde [FREE_REPLIES_PER_DAY] yorum; bitince ödüllü reklam başına +[AD_BONUS_REPLIES] (günde en çok
 *   [MAX_AD_BONUSES_PER_DAY] kez); haftada [FREE_POSTS_PER_WEEK] gönderi.
 * - Plus: yorum sınırsız; günde [PLUS_POSTS_PER_DAY] gönderi (gereksiz konu açılmasın diye).
 * - Plus satılmayan platformda ([enforced] false, ör. iOS ilk sürüm) herkes Plus kurallarıyla yazar.
 * Sayaçlar cihazdadır (gün: yerel tarih, hafta: Pazartesi başlar). Sunucu tarafı sınır yok; amaç dürüst kullanıcıyı yönlendirmek.
 */
object WriteQuota {
    const val FREE_REPLIES_PER_DAY = 3
    const val AD_BONUS_REPLIES = 3
    const val MAX_AD_BONUSES_PER_DAY = 5
    const val FREE_POSTS_PER_WEEK = 1
    const val PLUS_POSTS_PER_DAY = 3

    private val store by lazy { KeyValueStore("community") }

    /** Compose durumunu yenilemek için: her sayım değişince artar. */
    var version by mutableIntStateOf(0)
        private set

    /** Bugünün tarihi ve haftanın Pazartesisi (testler değiştirebilir). */
    /** Testler için değiştirilebilir saat. */
    var today: () -> String = { DateKit.todayIso() }
    private fun weekStart(): String {
        val d = DateKit.parseIso(today()) ?: DateKit.today()
        return d.minus(DatePeriod(days = DateKit.mondayIndex(d))).toString()
    }

    private fun dayInt(key: String): Int =
        if (store.getString("${key}_day", null) == today()) store.getInt("${key}_n", 0) else 0
    private fun bumpDay(key: String, by: Int = 1) {
        val n = dayInt(key) + by
        store.putString("${key}_day", today()); store.putInt("${key}_n", n); version++
    }
    private fun weekInt(key: String): Int =
        if (store.getString("${key}_week", null) == weekStart()) store.getInt("${key}_n", 0) else 0
    private fun bumpWeek(key: String) {
        val n = weekInt(key) + 1
        store.putString("${key}_week", weekStart()); store.putInt("${key}_n", n); version++
    }

    /** Kotalar uygulanıyor mu (Plus satılan platform). */
    val enforced: Boolean get() = akinai.minikgurme.billing.PlusManager.purchasesEnabled
    private fun plusRules(isPlus: Boolean) = isPlus || !enforced

    // ---- Yorumlar ----
    /** Kalan yorum hakkı; null = sınırsız. */
    fun repliesLeft(isPlus: Boolean): Int? {
        if (plusRules(isPlus)) return null
        val allowance = FREE_REPLIES_PER_DAY + dayInt("q_bonus") * AD_BONUS_REPLIES
        return (allowance - dayInt("q_reply")).coerceAtLeast(0)
    }
    fun canReply(isPlus: Boolean): Boolean = repliesLeft(isPlus)?.let { it > 0 } ?: true
    fun onReplied(isPlus: Boolean) { if (!plusRules(isPlus)) bumpDay("q_reply") }

    /** Bugün daha reklam izlenerek hak kazanılabilir mi. */
    fun canEarnWithAd(isPlus: Boolean): Boolean = !plusRules(isPlus) && dayInt("q_bonus") < MAX_AD_BONUSES_PER_DAY
    /** Ödüllü reklam tamamlandı: +[AD_BONUS_REPLIES] yorum. */
    fun grantAdBonus() = bumpDay("q_bonus")

    // ---- Gönderiler ----
    fun postsLeft(isPlus: Boolean): Int =
        if (plusRules(isPlus)) (PLUS_POSTS_PER_DAY - dayInt("q_post_plus")).coerceAtLeast(0)
        else (FREE_POSTS_PER_WEEK - weekInt("q_post_free")).coerceAtLeast(0)
    fun canPost(isPlus: Boolean): Boolean = postsLeft(isPlus) > 0
    fun onPosted(isPlus: Boolean) {
        if (plusRules(isPlus)) bumpDay("q_post_plus") else bumpWeek("q_post_free")
    }

    /** Hak bitince gösterilecek açıklama (Türkçe kaynak; ekranda çevrilir). */
    fun postLimitMessage(isPlus: Boolean): String =
        if (plusRules(isPlus)) "Bugün en fazla $PLUS_POSTS_PER_DAY gönderi açabilirsiniz. Yarın yeniden deneyin; yorum yazmaya devam edebilirsiniz."
        else "Ücretsiz kullanımda haftada $FREE_POSTS_PER_WEEK gönderi açabilirsiniz. Plus ile günde $PLUS_POSTS_PER_DAY gönderi açabilirsiniz."
}
