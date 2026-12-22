package akin.tesrif

import akin.tesrif.model.Settings
import akin.tesrif.model.UserState
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Ekranlar gerçek dokunuşlarla: her düğme bir şey yapar. Sunucu gerektiren adımlar ServerTest'te. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class ScreensTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
  private val p = FakePlatform(); private lateinit var app: AppState
  @Before fun setUp() = initResources()
  private fun launch(user: UserState) { app = appState(p, user); rule.setContent { TesrifRoot(app) }; rule.waitForIdle() }
  private fun tap(tag: String, n: Int = 0) { val x = rule.onAllNodesWithTag(tag)[n]; runCatching { x.performScrollTo() }; x.performClick(); rule.waitForIdle() }
  private fun type(tag: String, text: String) { rule.onNodeWithTag(tag).performScrollTo().performTextReplacement(text); rule.waitForIdle() }
  private fun sees(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
  private val calm = Settings(language = "tr", reduceMotion = true)
  private val e get() = app.events.first()

  @Test fun `sıfırdan davetiye hazırlanır`() {
    launch(UserState(calm)); tap("new_event"); rule.onNodeWithTag("type_dugun").performClick(); rule.waitForIdle()
    type("name_a", "Elif"); type("name_b", "Can"); tap("ready_texts"); rule.onNodeWithText("Bir ömür sürecek mutluluğumuza şahitlik etmeniz dileğiyle.").performClick(); rule.waitForIdle(); tap("done")
    assertEquals("Elif", e.invite.a); assertTrue(e.invite.msg.startsWith("Bir ömür"))
    // Eksik tarihle yayımlanamaz, ilgili sayfa açılır
    tap("publish"); assertEquals(Route.Edit(e.code, Section.PLACE), app.stack.last()); tap("pick_date"); tap("next_month"); tap("day_15"); tap("pick_start"); tap("hour_20"); tap("minute_30"); tap("time_done"); type("venue", "Bahçe")
    val next = java.time.LocalDate.now().plusMonths(1).withDayOfMonth(15); assertEquals("${next}T20:30", e.invite.cers[0].start)
    tap("add_ceremony"); assertEquals(2, e.invite.cers.size); assertEquals(e.invite.cers[0].id, e.invite.main); rule.onAllNodesWithText("Bu töreni kaldır")[1].performScrollTo().performClick(); rule.waitForIdle(); assertEquals(1, e.invite.cers.size); tap("done")
    tap("change_design"); rule.onNodeWithTag("design_bahce").performClick(); tap("designs_done"); assertEquals("bahce", e.invite.design)
    tap("edit_gift"); type("iban", "TR330006100519786457841327"); assertTrue(sees("IBAN numarası hatalı")); type("iban", "TR330006100519786457841326"); assertFalse(sees("IBAN numarası hatalı")); tap("done")
    tap("edit_reply"); tap("rsvp"); assertFalse(e.invite.rsvp); tap("rsvp"); tap("deadline"); tap("day_10"); assertNotNull(e.invite.deadline); tap("done")
    assertTrue(app.missing(e.invite).isEmpty()); assertTrue(sees("Taslak")); tap("back"); assertTrue(sees("Elif ve Can"))
  }
  @Test fun `davetliler eklenir, süzülür, işaretlenir`() {
    launch(UserState(calm, listOf(sample().copy(guests = emptyList(), replies = emptyList())))); tap("event"); tap("tab_guests"); assertTrue(sees("Davetli listesi boş"))
    tap("add_guests"); tap("paste"); type("paste_field", "Ayşe Yılmaz 0532 000 00 00\nMehmet Demir"); assertTrue(sees("2 kişi bulundu")); tap("paste_add"); assertEquals(2, e.guests.size)
    p.contacts = listOf("Zeki Ak" to "0555 111 22 33"); tap("add_guests"); tap("contacts"); assertEquals(3, e.guests.size)
    tap("add_guests"); tap("add_one"); type("guest_name", "Işıl Su"); tap("guest_add"); tap("back"); assertEquals(4, e.guests.size)
    tap("person"); tap("manual_dugun_true"); assertEquals(true, e.guests.first { it.name.startsWith("Ayşe") }.manual["dugun"]); tap("back"); rule.onNodeWithTag("coming", useUnmergedTree = true).assertTextEquals("1")
    tap("show_yes"); assertEquals(1, rule.onAllNodesWithTag("person").fetchSemanticsNodes().size); tap("show_all")
    tap("send"); assertTrue(app.message!!.contains("önce davetiyeni yayımla")); tap("person", 1); tap("remove_guest"); tap("confirm"); assertEquals(3, e.guests.size)
    tap("more"); rule.onNodeWithText("Listeyi dışa aktar").performClick(); rule.waitForIdle(); assertTrue(p.file!!.third.toString(Charsets.UTF_8).contains("Ayşe Yılmaz"))
  }
  @Test fun `hazırlık sekmesi çalışır`() {
    launch(liveUser()); tap("event"); tap("tab_plan"); val done = e.todos.count { it.done }; tap("todo"); assertEquals(done + 1, e.todos.count { it.done })
    tap("new_todo"); type("todo_text", "Davul zurna"); tap("todo_save"); assertTrue(e.todos.any { it.text == "Davul zurna" })
    tap("plan_1"); tap("new_expense"); type("expense_name", "Pasta"); type("expense_planned", "12000"); tap("expense_save"); assertEquals(12000, e.expenses.last().planned); type("budget", "100000"); assertTrue(sees("Bütçe aşıldı"))
    tap("plan_2"); tap("new_table"); tap("table_save"); assertEquals(3, e.tables.size); tap("seat", 2); tap("seat_person"); tap("seat_done"); assertTrue(e.guests.any { it.table == e.tables[2].id })
  }
  @Test fun `gönderme ekranı bağlantı, görsel ve PDF verir`() {
    launch(liveUser()); tap("event"); tap("share"); tap("whatsapp"); assertTrue(p.opened.last().startsWith("https://wa.me/?text=")); tap("copy_link"); assertEquals("https://tesrif-davet.web.app/Kx7mPq2RtA", p.copied); tap("share_text"); assertTrue(p.shared!!.contains("Zeytinli Bahçe"))
    fun draw() = rule.runOnUiThread { rule.activity.window.decorView.let { v -> v.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888))) } } // Robolectric kendiliğinden çizmez
    rule.waitUntil(8000) { draw(); tap("share_image"); p.file != null }; val b = android.graphics.BitmapFactory.decodeByteArray(p.file!!.third, 0, p.file!!.third.size); assertEquals(1080 to 1920, b.width to b.height); assertNotEquals(b.getPixel(540, 960), b.getPixel(20, 20)); p.file = null
    rule.waitUntil(8000) { tap("share_pdf"); p.file != null }; assertTrue(p.file!!.third.decodeToString(0, 8).startsWith("%PDF"))
  }
  @Test fun `ayarlar, yedek ve silme`() {
    launch(liveUser()); tap("settings"); tap("backup"); assertTrue(p.exported!!.contains("tesrif-backup")); tap("language_en"); assertTrue(sees("Settings")); tap("dark_true"); assertEquals(true, app.user.settings.dark); tap("language_tr")
    p.toImport = "bozuk"; tap("restore"); assertTrue(app.message!!.contains("Teşrif yedeği değil")); p.toImport = p.exported; tap("restore"); assertEquals(1, app.events.size)
    tap("delete_all"); tap("confirm"); assertEquals(0, app.events.size); assertTrue(sees("İlk davetiyeni hazırla"))
  }
  @Test fun `kopya yeni kod alır, fotoğraf tasarımı değiştirir`() {
    launch(liveUser()); tap("event"); tap("more"); tap("duplicate"); assertEquals(2, app.events.size); assertNull(e.published); assertTrue(e.guests.none { g -> g.token == app.events[1].guests[0].token })
    p.photo = java.io.File("src/test/resources/kapak.jpg").readBytes(); tap("change_design"); tap("pick_photo"); assertTrue(e.invite.cover); assertEquals("foto-krem", e.invite.design); assertEquals(Status.DRAFT, app.status(e))
  }
  @Test fun `kısa şifre ve boş alanla hesap açılmaz`() { launch(liveUser()); tap("settings"); tap("account"); rule.onNodeWithTag("account_go").assertIsNotEnabled(); type("email", "a@example.com"); type("password", "1234"); tap("account_go"); assertTrue(app.message!!.contains("Şifre çok kısa")) }
}
