package com.example

import com.example.util.WebViewSafety
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Eski WebView'da reklam başlatılmaz (Android 8, sürüm 58 başlarken çöküyordu). */
class WebViewSafetyTest {
  @Test fun oldOrUnknownWebView_isNotSafe() {
    listOf("58.0.3029.125", "69.0.3497.100", "", "x", null).forEach { assertFalse("$it", WebViewSafety.isSafe(it)) }
  }
  @Test fun firstSession_neverStartsAds() {
    assertFalse(com.example.util.AdsConsent.startsThisSession(onboardedBefore = false))
    assertTrue(com.example.util.AdsConsent.startsThisSession(onboardedBefore = true))
  }
  @Test fun currentWebView_isSafe() {
    listOf("70.0.3538.80", "74.0.3729.185", "143.0.7499.34").forEach { assertTrue(it, WebViewSafety.isSafe(it)) }
  }
}
