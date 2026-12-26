package com.example.util

import android.os.Build
import android.view.View
import android.view.inspector.WindowInspector

/**
 * Android 12–13 sistem hatası: kaydırmalı ekran görüntüsü araması sürerken pencere kapanırsa sistem uygulamayı çökertir
 * (NullPointerException, ViewRootImpl.dispatchScrollCaptureSearchResponse; Aralık 2026 cihaz denemesi, Android 13).
 * Arama eşzamansız sürmesin diye bu sürümlerde pencerelerimiz aramanın dışında tutulur. Normal ekran görüntüsü etkilenmez.
 */
object ScrollCaptureGuard {
  internal fun needed(sdk: Int): Boolean = sdk in 31..33

  /** Açık bütün pencerelere (ana ekran, iletişim kutuları, alt sayfalar) uygular. */
  fun apply() { if (needed(Build.VERSION.SDK_INT)) excludeAll() }

  internal fun excludeAll() {
    if (Build.VERSION.SDK_INT >= 31) runCatching { WindowInspector.getGlobalWindowViews().forEach(::exclude) }
  }

  internal fun exclude(root: View) {
    if (Build.VERSION.SDK_INT >= 31) root.scrollCaptureHint = View.SCROLL_CAPTURE_HINT_EXCLUDE or View.SCROLL_CAPTURE_HINT_EXCLUDE_DESCENDANTS
  }
}
