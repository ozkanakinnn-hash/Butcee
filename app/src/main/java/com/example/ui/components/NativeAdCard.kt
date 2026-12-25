package com.example.ui.components

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.i18n.tx
import com.example.ui.theme.Midnight
import com.example.util.AdFlags
import com.example.util.AdsConsent
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Liste arasında içerik kartı görünümünde yerel reklam. "Reklam" etiketi her zaman görünür
 * (AdMob politikası). Remote Config `ads_native_enabled` kapalıysa hiçbir şey çizmez.
 */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier) {
  val flags by AdFlags.flags.collectAsState()
  val canShowAds by AdsConsent.canShowAds.collectAsState()
  val isPremium by com.example.billing.PremiumManager.isPremium.collectAsState()
  if (!flags.native || !canShowAds || isPremium) return

  val context = LocalContext.current
  var ad by remember { mutableStateOf<NativeAd?>(null) }
  LaunchedEffect(flags.nativeUnit) {
    AdsConsent.onAdRequested()
    AdLoader.Builder(context, flags.nativeUnit)
      .forNativeAd { ad = it; AdsConsent.onAdLoaded() }
      .withAdListener(object : AdListener() {
        override fun onAdFailedToLoad(e: LoadAdError) { AdsConsent.onAdFailed(e.code, "yerel: ${e.message}") }
      })
      .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
      .build()
      .loadAd(AdRequest.Builder().build())
  }
  DisposableEffect(Unit) { onDispose { ad?.destroy() } }

  val loaded = ad ?: return
  val card = Midnight.card.toArgb()
  val border = Midnight.border.toArgb()
  val cText = Midnight.text.toArgb()
  val cText2 = Midnight.text2.toArgb()
  val light = Midnight.light.toArgb()
  val accent = Midnight.accent.toArgb()
  val label = tx("Reklam", "Ad")

  AndroidView(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("native_ad_card"),
    factory = { ctx ->
      fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()
      val view = NativeAdView(ctx)
      val root = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(card); setStroke(dp(1), border) }
      }
      val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
      val icon = ImageView(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) } }
      val titles = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
      val badge = TextView(ctx).apply {
        this.text = label; setTextColor(light); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setStroke(dp(1), light) }
        setPadding(dp(5), dp(1), dp(5), dp(1))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(2) }
      }
      val headline = TextView(ctx).apply { setTextColor(cText); textSize = 15f; typeface = Typeface.DEFAULT_BOLD; maxLines = 1 }
      titles.addView(badge); titles.addView(headline)
      top.addView(icon); top.addView(titles)
      val body = TextView(ctx).apply { setTextColor(cText2); textSize = 13f; maxLines = 2; setPadding(0, dp(8), 0, dp(8)) }
      val cta = Button(ctx).apply {
        setTextColor(0xFFFFFFFF.toInt()); isAllCaps = false; textSize = 14f
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(accent) }
        layoutParams = LinearLayout.LayoutParams(-1, dp(42))
      }
      root.addView(top); root.addView(body); root.addView(cta)
      view.addView(root)
      view.iconView = icon; view.headlineView = headline; view.bodyView = body; view.callToActionView = cta
      view
    },
    update = { view ->
      (view.headlineView as TextView).text = loaded.headline
      (view.bodyView as TextView).apply { text = loaded.body; visibility = if (loaded.body.isNullOrBlank()) View.GONE else View.VISIBLE }
      (view.callToActionView as Button).apply { text = loaded.callToAction; visibility = if (loaded.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE }
      (view.iconView as ImageView).apply {
        val d = loaded.icon?.drawable
        setImageDrawable(d); visibility = if (d == null) View.GONE else View.VISIBLE
      }
      view.setNativeAd(loaded)
    }
  )
}
