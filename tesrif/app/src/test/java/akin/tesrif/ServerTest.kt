package akin.tesrif

import akin.tesrif.data.Backend
import akin.tesrif.data.Endpoints
import akin.tesrif.data.coverFile
import akin.tesrif.model.Ceremony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Uygulamanın gerçek istemcisi, Firebase emülatörüne ve gerçek kurallara karşı:
 *   firebase emulators:exec --only auth,firestore --project demo-tesrif "./gradlew :app:testDebugUnitTest --tests '*ServerTest'"
 */
@RunWith(RobolectricTestRunner::class)
class ServerTest {
  private val fs = System.getenv("FIRESTORE_EMULATOR_HOST"); private val auth = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
  private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
  private val docs get() = "http://$fs/v1/projects/demo-tesrif/databases/(default)/documents"
  @Before fun ready() = assumeTrue(fs != null && auth != null)

  private fun phone(p: FakePlatform = FakePlatform()) = appState(p, null, Backend.client(), Endpoints("http://$auth/identitytoolkit.googleapis.com", "http://$auth/securetoken.googleapis.com", "http://$fs"), "demo-tesrif", "http://127.0.0.1:5000", CoroutineScope(main)).also { a -> wait { a.ready } }
  private fun wait(what: String = "", f: () -> Boolean) { val end = System.currentTimeMillis() + 15_000; while (!runBlocking { withContext(main) { f() } }) { if (System.currentTimeMillis() > end) fail("zaman aşımı $what"); Thread.sleep(15) } }
  private fun AppState.act(f: AppState.() -> Unit) { message = null; runBlocking { withContext(main) { f() } }; wait("iş: $message") { !busy && !refreshing } }
  /** Hesapsız davetli gibi istek atar. */
  private fun web(path: String, body: String? = null): Pair<Int, String> { val c = URI(docs + path).toURL().openConnection() as HttpURLConnection; if (body != null) { c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toByteArray()) } }
    val code = c.responseCode; return code to ((if (code < 400) c.inputStream else c.errorStream)?.readBytes()?.toString(Charsets.UTF_8).orEmpty()) }
  private fun reply(code: String, rid: String, name: String, json: String) = web(":commit", """{"writes":[{"update":{"name":"projects/demo-tesrif/databases/(default)/documents/invites/$code/replies/$rid","fields":{"name":{"stringValue":"$name"},"json":{"stringValue":"${json.replace("\"", "\\\"")}"}}},"updateTransforms":[{"fieldPath":"at","setToServerValue":"REQUEST_TIME"}]}]}""").first

  private fun AppState.make(): String { act { create("nikah", kotlinx.datetime.LocalDate(2026, 12, 22)) }; val c = events.first().code; act { invite(c) { it.copy(a = "Elif", b = "Can", cers = listOf(Ceremony("t1", "Nikâh", "2027-05-08T14:00", venue = "Belediye"))) }; stack.clear() }; return c }

  @Test fun `yayımla, kişisel bağlantı gönder, yanıt al, sil`() {
    val p = FakePlatform(); val a = phone(p); val c = a.make(); assertEquals(404 to true, web("/invites/$c").let { it.first to true }.let { (if (it.first == 403) 404 else it.first) to true })
    p.photo = java.io.File("src/test/resources/kapak.jpg").readBytes(); a.act { pickCover(c) }; assertEquals("foto-krem", a.event(c)!!.invite.design)
    a.act { addGuests(c, listOf("Ayşe Yılmaz" to "0532 000 00 00", "Ali" to "", "Ayşe Yılmaz" to "0532 000 00 00")) }; assertEquals(2, a.event(c)!!.guests.size)
    a.act { publish(c) }; assertEquals(a.message, Status.LIVE, a.status(a.event(c)!!)); assertNull(a.user.session!!.email)
    val (st, body) = web("/invites/$c"); assertEquals(200, st); assertTrue(body.contains("Elif") && !body.contains("Ayşe")); assertEquals(200, web("/invites/$c/media/cover").first)
    val g = a.event(c)!!.guests[0]; assertTrue(web("/invites/$c/links/${g.token}").second.contains("Ayşe Yılmaz"))
    a.act { send(c, g.token) }; assertTrue(p.opened.last().startsWith("https://wa.me/905320000000?text=Say%C4%B1n%20Ay%C5%9Fe")); assertTrue(p.opened.last().contains("%3Fg%3D${g.token}")); assertNotNull(a.event(c)!!.guests[0].sentAt)
    // Yayından sonra eklenen davetlinin bağlantısı gönderirken oluşur
    a.act { addGuests(c, listOf("Sonradan Gelen" to "")) }; val late = a.event(c)!!.guests[2]; assertNotEquals(200, web("/invites/$c/links/${late.token}").first); a.act { send(c, late.token) }; assertEquals(200, web("/invites/$c/links/${late.token}").first); assertTrue(p.shared!!.contains(late.token))
    assertEquals(200, reply(c, "A".repeat(20), "Ayşe", """{"a":{"t1":true},"n":2,"k":1,"note":"Geliyoruz","g":"${g.token}"}""")); assertEquals(200, reply(c, "B".repeat(20), "Komşu", """{"a":{"t1":false},"n":0,"k":0,"note":""}"""))
    a.act { refresh(c) }; val e = a.event(c)!!; assertEquals(2, e.replies.size); assertEquals(2, a.fresh(e)); val t = akin.tesrif.logic.tally(akin.tesrif.logic.people(e), "t1"); assertEquals(akin.tesrif.logic.Tally(3, 2, 1, 1, 2), t)
    a.act { seen(c) }; assertEquals(0, a.fresh(a.event(c)!!))
    a.act { adopt(c, "B".repeat(20)) }; assertEquals(4, a.event(c)!!.guests.size); a.act { removePerson(c, a.event(c)!!.guests[3].token, "B".repeat(20)) }; a.act { refresh(c) }; assertEquals(1, a.event(c)!!.replies.size)
    a.act { invite(c) { it.copy(msg = "Yeni metin", rsvp = false) } }; assertEquals(Status.CHANGED, a.status(a.event(c)!!)); a.act { publish(c) }; assertTrue(web("/invites/$c").second.contains("Yeni metin")); assertNotEquals(200, reply(c, "C".repeat(20), "Geç", "{}"))
    a.act { unpublish(c) }; assertEquals(Status.DRAFT, a.status(a.event(c)!!)); assertEquals(403, web("/invites/$c").first); a.act { publish(c) }; assertEquals(200, web("/invites/$c").first)
    a.act { delete(c) }; assertEquals(a.message, 0, a.events.size); assertNotEquals(200, web("/invites/$c").first); assertNotEquals(200, web("/invites/$c/links/${g.token}").first); assertNotEquals(200, web("/invites/$c/replies/" + "A".repeat(20)).first); assertNull(p.files.read(coverFile(c)))
  }

  @Test fun `e-posta ekle, ikinci telefonda aç, iki yönde eşitle, hesabı sil`() {
    val mail = "dene${System.nanoTime()}@example.com"; val a = phone(); val c = a.make(); val p1 = a.platform as FakePlatform
    p1.photo = java.io.File("src/test/resources/kapak.jpg").readBytes(); a.act { pickCover(c) }; a.act { addGuests(c, listOf("Ayşe" to "")) }; a.act { publish(c) }; val uid = a.user.session!!.uid
    a.act { addEmail("yanlis", "12345678") {} }; assertEquals("E-posta adresi hatalı.", a.message)
    a.act { addEmail(mail, "sifre-1234") {} }; assertEquals(mail, a.user.session!!.email); assertEquals(uid, a.user.session!!.uid); assertTrue(a.event(c)!!.syncedAt > 0)
    val b = phone(); b.act { signIn(mail, "yanlis-sifre") {} }; assertEquals("E-posta ya da şifre yanlış.", b.message)
    b.act { signIn(mail, "sifre-1234") {} }; assertEquals(b.message, 1, b.events.size); assertEquals("Ayşe", b.event(c)!!.guests[0].name); assertNotNull(b.platform.files.read(coverFile(c))); assertEquals(Status.LIVE, b.status(b.event(c)!!))
    b.act { invite(c) { it.copy(msg = "İkinci telefondan") }; publish(c) }; assertEquals(b.message, Status.LIVE, b.status(b.event(c)!!)); b.act { signOut {} }; assertEquals(0, b.events.size); assertNull(b.user.session)
    // Birinci telefon yeniden açılınca ikincideki değişikliği alır
    Thread.sleep(200); val a2 = phone(FakePlatform(p1.files)); wait("çekme") { a2.event(c)?.invite?.msg == "İkinci telefondan" }
    // Başka telefonda silinen davet burada da kalkar
    val d = phone(); d.act { signIn(mail, "sifre-1234") {} }; d.act { delete(c) }; Thread.sleep(200); val a3 = phone(FakePlatform(p1.files)); wait("silinme") { a3.events.isEmpty() }
    val k = d.make(); d.act { publish(k) }; d.act { deleteEverything("sifre-1234") {} }; assertEquals(d.message, 0, d.events.size); assertNull(d.user.session); assertNotEquals(200, web("/invites/$k").first)
    val z = phone(); z.act { signIn(mail, "sifre-1234") {} }; assertEquals("E-posta ya da şifre yanlış.", z.message)
  }

  @Test fun `başka hesabın davetine yazılamaz, yayındayken hesap değiştirilemez, silinen oturum toparlanır`() {
    val a = phone(); val c = a.make(); a.act { publish(c) }; a.act { signIn("x@example.com", "12345678") {} }; assertTrue(a.message!!.contains("e-postasız hesabına bağlı"))
    a.act { exportBackup() }; val pb = FakePlatform().also { it.toImport = (a.platform as FakePlatform).exported }; val b = phone(pb); b.act { importBackup() }; assertEquals(1, b.events.size)
    b.act { invite(c) { it.copy(a = "Ele geçirildi") }; publish(c) }; assertTrue(b.message!!.contains("başka bir hesapla")); assertFalse(web("/invites/$c").second.contains("geçirildi"))
    b.act { duplicate(c) }; val n = b.events.first().code; assertNotEquals(c, n); b.act { publish(n) }; assertEquals(Status.LIVE, b.status(b.event(n)!!))
    a.act { deleteEverything(null) {} }; assertEquals("Hesabın ve verilerin silindi.", a.message); assertNotEquals(200, web("/invites/$c").first)
    val c2 = a.make(); a.act { publish(c2) }; assertEquals(Status.LIVE, a.status(a.event(c2)!!))
  }
}
