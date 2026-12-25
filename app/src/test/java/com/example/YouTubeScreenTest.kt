package com.example

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.ui.screens.YouTubeScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** Kur'an Dinle / Kâbe Canlı: uygulama içi oynatıcı çökmeden kurulur; uzaktan kapatılınca kapak kartı YouTube'u açar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeScreenTest {
  @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

  @Test fun poster_opens_youtube() {
    val url = "https://www.youtube.com/watch?v=abc123"
    rule.setContent { YouTubeScreen("Kâbe Canlı", "açıklama", "abc123", url, onBack = {}, tag = "kabe_live", inApp = false) }
    rule.onNodeWithTag("kabe_live_player").assertIsDisplayed().performClick()
    val started = Shadows.shadowOf(rule.activity).nextStartedActivity
    assertEquals(Intent.ACTION_VIEW, started.action); assertEquals(url, started.dataString)
    rule.onNodeWithTag("kabe_live_open_youtube").performClick()
    assertEquals(url, Shadows.shadowOf(rule.activity).nextStartedActivity.dataString)
  }

  @Test fun playlist_poster_renders() {
    rule.setContent { YouTubeScreen("Kur'an Dinle", "açıklama", "videoseries?list=PL1", "https://www.youtube.com/playlist?list=PL1", onBack = {}, tag = "quran_audio", inApp = false) }
    rule.onNodeWithTag("quran_audio_player").assertIsDisplayed()
  }

  @Test fun in_app_player_builds() {
    rule.setContent { YouTubeScreen("Kâbe Canlı", "açıklama", "abc123", "https://x", onBack = {}, tag = "kabe_live", inApp = true) }
    rule.onNodeWithTag("kabe_live_player").assertIsDisplayed()
    rule.onNodeWithTag("kabe_live_open_youtube").assertIsDisplayed()
  }

  @Test fun in_app_playlist_player_builds() {
    rule.setContent { YouTubeScreen("Kur'an Dinle", "açıklama", "videoseries?list=PL1", "https://x", onBack = {}, tag = "quran_audio", inApp = true) }
    rule.onNodeWithTag("quran_audio_player").assertIsDisplayed()
  }
}
