package com.example

import com.example.util.AdsConsent
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AdDiagTest {
  @Test fun diagCountsRequestsAndErrors() {
    AdsConsent.onAdRequested()
    AdsConsent.onAdFailed(3, "No fill")
    val t = AdsConsent.diagText()
    assertTrue(t, t.contains("İstek / yüklenen: 1 / 0"))
    assertTrue(t, t.contains("Son hata: 3: No fill"))
    assertTrue(t, t.contains("(TEST)")) // debug paketi test kimliği kullanır
    AdsConsent.onAdLoaded()
    assertTrue(AdsConsent.diagText().contains("Son hata: -"))
  }
}
