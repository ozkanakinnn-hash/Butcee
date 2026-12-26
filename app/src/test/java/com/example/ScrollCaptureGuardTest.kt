package com.example

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import com.example.util.ScrollCaptureGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android 12–13'te pencereler kaydırmalı ekran görüntüsü aramasına aday vermez (sistem hatası uygulamayı çökertiyordu). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScrollCaptureGuardTest {
  @Test fun onlyAffectedVersions() {
    listOf(31, 32, 33).forEach { assertTrue(ScrollCaptureGuard.needed(it)) }
    listOf(24, 30, 34, 36).forEach { assertFalse(ScrollCaptureGuard.needed(it)) }
  }
  @Test fun everyOpenWindow_isExcluded() {
    val a = Robolectric.buildActivity(Activity::class.java).setup().get()
    a.setContentView(FrameLayout(a).apply { addView(ScrollView(a)) })
    val dialog = android.app.AlertDialog.Builder(a).setMessage("x").show()
    ScrollCaptureGuard.excludeAll()
    val want = View.SCROLL_CAPTURE_HINT_EXCLUDE or View.SCROLL_CAPTURE_HINT_EXCLUDE_DESCENDANTS
    assertEquals(want, a.window.decorView.scrollCaptureHint)
    assertEquals(want, dialog.window!!.decorView.scrollCaptureHint)
  }
}
