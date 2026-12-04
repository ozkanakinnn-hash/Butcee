package akinai.minikgurme.ads

import akinai.minikgurme.BuildConfig
import akinai.minikgurme.platform.RewardedAds
import android.app.Activity
import android.os.Build
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob ödüllü reklam (yalnızca toplulukta, kullanıcı "Reklam izle" deyince).
 * Sıra: UMP onayı (AB/İngiltere'de form) → MobileAds başlatılır → reklam yüklenir.
 * Reklam içeriği: çocuklara yönelik değil ama bebek/ebeveyn uygulaması → en kısıtlı içerik derecesi (G).
 */
object AndroidRewardedAds : RewardedAds.Provider {
    private const val TAG = "RewardedAds"
    private var activity = WeakReference<Activity>(null)
    private val started = AtomicBoolean(false)
    private var ad: RewardedAd? = null
    private var loading = false
    private lateinit var consent: ConsentInformation

    /** MainActivity.onCreate'te çağrılır. Robolectric testlerinde reklam SDK'sı başlatılmaz. */
    fun install(activity: Activity) {
        this.activity = WeakReference(activity)
        if (Build.FINGERPRINT == "robolectric") return
        RewardedAds.provider = this
        consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { err ->
                    if (err != null) Log.w(TAG, "Onay formu: ${err.message}")
                    startIfAllowed(activity)
                }
            },
            { err -> Log.w(TAG, "Onay bilgisi: ${err.message}"); startIfAllowed(activity) }
        )
        // Önceki oturumdan onay varsa beklemeden başla
        startIfAllowed(activity)
    }

    private fun startIfAllowed(activity: Activity) {
        if (!::consent.isInitialized || !consent.canRequestAds()) return
        if (!started.compareAndSet(false, true)) return
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build()
        )
        MobileAds.initialize(activity.applicationContext) { preload() }
    }

    override fun preload() {
        val act = activity.get() ?: return
        if (!started.get() || ad != null || loading) return
        loading = true
        RewardedAd.load(act, BuildConfig.ADMOB_REWARDED_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(loaded: RewardedAd) { ad = loaded; loading = false }
            override fun onAdFailedToLoad(error: LoadAdError) { ad = null; loading = false; Log.w(TAG, "Yüklenemedi: ${error.message}") }
        })
    }

    override fun show(onReward: () -> Unit, onDone: (Boolean) -> Unit) {
        val act = activity.get()
        val current = ad
        if (act == null || current == null) {
            preload()
            onDone(false)
            return
        }
        ad = null
        var rewarded = false
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { onDone(rewarded); preload() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { onDone(false); preload() }
        }
        current.show(act) { rewarded = true; onReward() }
    }

    /** Ayarlar › Gizlilik: AB kullanıcısının onayını değiştirmesi için (gerekliyse). */
    override fun privacyOptionsRequired(): Boolean =
        ::consent.isInitialized && consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override fun showPrivacyOptions() {
        val act = activity.get() ?: return
        UserMessagingPlatform.showPrivacyOptionsForm(act) { err -> if (err != null) Log.w(TAG, "Gizlilik formu: ${err.message}") }
    }
}
