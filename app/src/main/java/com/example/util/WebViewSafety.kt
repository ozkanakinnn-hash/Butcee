package com.example.util

import android.content.Context
import android.content.pm.PackageInfo
import android.os.Build
import android.webkit.WebView

/**
 * Onay formu ve reklamlar WebView başlatır. Fabrika çıkışı kalmış eski WebView (Android 8'de sürüm 58) başlarken
 * kendi içinde çöküp uygulamayı kapatabiliyor (Resources$NotFoundException, org.chromium…; Aralık 2026 cihaz denemesi).
 * Çökme ana iş parçacığında, bizim kodumuzun dışında olduğu için yakalanamaz: eski WebView'da reklam hiç başlatılmaz.
 */
object WebViewSafety {
  private const val MIN_MAJOR = 70

  /** "58.0.3029.125" → yeterli değil; bilinmeyen sürüm güvenli sayılmaz. */
  internal fun isSafe(versionName: String?): Boolean = (versionName?.substringBefore('.')?.trim()?.toIntOrNull() ?: 0) >= MIN_MAJOR

  fun supported(context: Context): Boolean = isSafe(runCatching { current(context) }.getOrNull()?.versionName)

  private fun current(context: Context): PackageInfo? {
    if (Build.VERSION.SDK_INT >= 26) return WebView.getCurrentWebViewPackage()
    // Android 7: açıksa Chrome, değilse ayrı WebView paketi kullanılır
    val pm = context.packageManager
    return listOf("com.android.chrome", "com.google.android.webview", "com.android.webview").firstNotNullOfOrNull { name ->
      runCatching { pm.getPackageInfo(name, 0) }.getOrNull()?.takeIf { it.applicationInfo?.enabled == true }
    }
  }
}
