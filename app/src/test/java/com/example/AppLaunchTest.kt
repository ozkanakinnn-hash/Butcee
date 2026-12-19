package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppPreferences
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h930dp-xxhdpi")
/** Gerçek MainActivity açılışı: ilk açılış (tanıtım) ve ana sayfa çökmeden çizilmeli. 1.2.0 tanıtım ekranında çöküyordu. */
class AppLaunchTest {
  private val ctx: Context get() = ApplicationProvider.getApplicationContext()
  private fun run(onb: Boolean) {
    val prefs = AppPreferences(ctx)
    prefs.country = "Türkiye"; prefs.province = "Manisa"; prefs.district = "Saruhanlı"; prefs.useCoordinates = false
    prefs.isOnboardingCompleted = onb
    val c = Robolectric.buildActivity(MainActivity::class.java).setup()
    repeat(30) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500)) }
    c.pause().stop().destroy()
  }
  @Test fun home() = run(true)
  @Test fun onboarding() = run(false)
}
