package com.example.wear

import android.os.Looper
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** Çökme kapısı: saat uygulaması telefon verisi olmadan (ilk kurulum) baştan açılabilmeli. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w227dp-h227dp-round-watch-xhdpi")
class WearLaunchTest {
  @Test fun launches_without_phone_data() {
    val c = Robolectric.buildActivity(WearMainActivity::class.java).setup()
    repeat(20) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500)) }
    c.pause().stop().destroy()
  }
}
