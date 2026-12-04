package akinai.minikgurme.platform

/**
 * Ödüllü reklam (topluluk: reklam izle → +yorum hakkı). Yalnızca kullanıcı düğmeye basınca gösterilir.
 * Platform [provider]'ı kurar (Android: AdMob). Kurulmamışsa (iOS ilk sürüm) düğme gösterilmez.
 */
object RewardedAds {
    interface Provider {
        /** Reklamı göster; ödül kazanılınca [onReward], reklam kapanınca/yüklenemezse [onDone] (kazanıldı mı). */
        fun show(onReward: () -> Unit, onDone: (rewarded: Boolean) -> Unit)
        /** Önceden yükle (topluluk açılınca). */
        fun preload() {}
        /** AB/İngiltere: kullanıcının reklam onayını değiştirebileceği giriş noktası gerekli mi (UMP). */
        fun privacyOptionsRequired(): Boolean = false
        fun showPrivacyOptions() {}
    }

    var provider: Provider? = null

    val available: Boolean get() = provider != null
}
