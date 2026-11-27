package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.DavetimPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Davetim", appName)
  }

  @Test
  fun `preferences save and restore create draft typography and tables`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val draft = DavetimPreferences.CreateEventDraft(
      eventType = "Nişan",
      title = "Elif & Can Nişan",
      hostNames = "Elif & Can",
      venueName = "Boğaz Bahçe",
      address = "Bebek, İstanbul"
    )
    DavetimPreferences.saveCreateDraft(context, draft)
    val loadedDraft = DavetimPreferences.loadCreateDraft(context)
    assertNotNull(loadedDraft)
    assertEquals("Nişan", loadedDraft?.eventType)
    assertEquals("Elif & Can", loadedDraft?.hostNames)
    DavetimPreferences.clearCreateDraft(context)
    assertNull(DavetimPreferences.loadCreateDraft(context))

    DavetimPreferences.setInvitationTypography(context, "evt_1", "start", "large")
    val typo = DavetimPreferences.getInvitationTypography(context, "evt_1")
    assertEquals("start", typo.alignment)
    assertEquals("large", typo.textScale)

    val tables = listOf(
      DavetimPreferences.EventTableConfig("10", "VIP", 12),
      DavetimPreferences.EventTableConfig("11", "Gençler", 8)
    )
    DavetimPreferences.saveEventTables(context, "evt_1", tables)
    val loadedTables = DavetimPreferences.getEventTables(context, "evt_1")
    assertEquals(2, loadedTables.size)
    assertEquals("VIP", loadedTables[0].label)
    assertEquals(12, loadedTables[0].capacity)
  }
}
