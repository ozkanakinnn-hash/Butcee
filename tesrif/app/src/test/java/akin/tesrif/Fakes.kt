package akin.tesrif

import akin.tesrif.data.AppJson
import akin.tesrif.data.Backend
import akin.tesrif.data.Endpoints
import akin.tesrif.data.Files
import akin.tesrif.data.FirebaseConfig
import akin.tesrif.data.UserStore
import akin.tesrif.model.Ceremony
import akin.tesrif.model.Design
import akin.tesrif.model.Event
import akin.tesrif.model.Expense
import akin.tesrif.model.Guest
import akin.tesrif.model.Invite
import akin.tesrif.model.Reply
import akin.tesrif.model.Settings
import akin.tesrif.model.Table
import akin.tesrif.model.Todo
import akin.tesrif.model.UserState
import akin.tesrif.model.eventType
import akin.tesrif.model.starterTodos
import akin.tesrif.platform.Platform
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.builtins.ListSerializer
import java.io.ByteArrayOutputStream
import java.io.File

class MemoryFiles : Files {
  val map = java.util.concurrent.ConcurrentHashMap<String, String>()
  override fun read(name: String) = map[name]
  override fun write(name: String, text: String) { map[name] = text }
  override fun delete(name: String) { map.remove(name) }
}

class FakePlatform(override val files: MemoryFiles = MemoryFiles(), override val languageCode: String = "tr") : Platform {
  val opened = mutableListOf<String>(); var shared: String? = null; var copied: String? = null; var file: Triple<String, String, ByteArray>? = null
  var exported: String? = null; var toImport: String? = null; var photo: ByteArray? = null; var contacts = emptyList<Pair<String, String>>()
  override val appVersion = "1.0.0"; override val storeUrl = "https://example.invalid"
  override fun tick() = Unit
  override fun openUrl(url: String): Boolean { opened += url; return true }
  override fun copy(text: String) { copied = text }
  override fun shareText(text: String) { shared = text }
  override fun shareFile(name: String, mime: String, bytes: ByteArray, text: String) { file = Triple(name, mime, bytes) }
  override fun encode(image: ImageBitmap, jpeg: Boolean): ByteArray = ByteArrayOutputStream().also { image.asAndroidBitmap().compress(if (jpeg) android.graphics.Bitmap.CompressFormat.JPEG else android.graphics.Bitmap.CompressFormat.PNG, 90, it) }.toByteArray()
  override fun exportFile(name: String, mime: String, text: String) { exported = text }
  override fun importText(onText: (String?) -> Unit) = onText(toImport)
  override fun pickPhoto(onPhoto: (ByteArray?) -> Unit) = onPhoto(photo)
  override fun pickContacts(onContacts: (List<Pair<String, String>>) -> Unit) = onContacts(contacts)
}

val DESIGNS: List<Design> by lazy { AppJson.decodeFromString(ListSerializer(Design.serializer()), File("../shared/src/commonMain/composeResources/files/designs.json").readText()) }
fun offline() = HttpClient(MockEngine { respond("", HttpStatusCode.ServiceUnavailable) }) { expectSuccess = false }

fun appState(platform: FakePlatform = FakePlatform(), user: UserState? = null, http: HttpClient = offline(), at: Endpoints = Endpoints(), project: String = "tesrif-davet", site: String = "", scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined)): AppState {
  if (user != null) platform.files.write(UserStore.FILE, AppJson.encodeToString(UserState.serializer(), user))
  return AppState(platform, UserStore(platform.files, scope), scope, System::currentTimeMillis, Dispatchers.Unconfined) { onSession -> Boot(DESIGNS, Backend(http, FirebaseConfig(project, "test", site), at, System::currentTimeMillis, onSession)) }.also { it.load() }
}

/** Örnek düğün: iki tören, davetliler, yanıtlar, masalar. Ekran görüntüleri ve ekran testleri bunu kullanır. */
fun sample(en: Boolean = false, now: Long = System.currentTimeMillis()): Event {
  val t = eventType("dugun"); fun p(tr: String, e: String) = if (en) e else tr
  val day = java.time.LocalDate.now().plusDays(60).with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.SATURDAY))
  val i = Invite(type = "dugun", a = "Defne", b = "Mert", lead = t.lead(en), msg = t.messages(en).first(), fam1 = p("Aylin ve Murat Aksoy", "Aylin and Murat Aksoy"), fam2 = p("Sevgi ve Kemal Tuna", "Sevgi and Kemal Tuna"), design = "kemer-gul", lang = if (en) "en" else "tr",
    cers = listOf(Ceremony("kina", p("Kına gecesi", "Henna night"), "${day.minusDays(2)}T20:00", venue = p("Aksoy Konağı", "Aksoy Mansion"), addr = "Cumalıkızık, Bursa"), Ceremony("dugun", p("Düğün", "Wedding"), "${day}T19:30", "${day.plusDays(1)}T00:30", p("Zeytinli Bahçe", "Zeytinli Garden"), "Mudanya, Bursa")),
    main = "dugun", deadline = day.minusDays(14).toString(), iban = akin.tesrif.model.Iban("TR33 0006 1005 1978 6457 8413 26", "Defne Aksoy"))
  val names = listOf("Ayşe Yılmaz" to 0, "Burak Şen" to 1, "Ceren Doğan" to 0, "Çağla Ergin" to 2, "Emre Kaya" to 1, "Gülsüm Arslan" to 0, "Hakan Öztürk" to 1, "İpek Güneş" to 2, "Leyla Koç" to 0, "Onur Aydın" to 2, "Seda Bulut" to 1, "Tolga Acar" to 0)
  val groups = listOf(p("Gelin tarafı", "Bride’s side"), p("Damat tarafı", "Groom’s side"), p("Arkadaş", "Friends"))
  val guests = names.mapIndexed { n, (name, g) -> Guest("T".padEnd(18, 'a') + (n + 10), name, "0532 000 00 ${n + 10}", groups[g], if (n < 5) "m1" else if (n < 8) "m2" else null, sentAt = if (n < 10) now else null) }
  val note = p("Heyecanla bekliyoruz!", "Can’t wait!")
  val replies = guests.take(8).mapIndexed { n, g -> val yes = n != 4; Reply("R".padEnd(18, 'b') + (n + 10), g.name, mapOf("kina" to (yes && n % 2 == 0), "dugun" to yes), if (yes) 2 else 0, if (n == 2 || n == 6) 2 else 0, if (n == 1) note else "", g.token, now - (n + 1) * 3_600_000L) } +
    Reply("R".padEnd(18, 'b') + "99", "Nermin Uçar", mapOf("kina" to true, "dugun" to true), 1, 0, "", null, now - 600_000)
  val todos = starterTodos("dugun", en).mapIndexed { n, (x, b) -> Todo("t$n", x, n < 6, b) }
  val items = listOf(Triple(p("Mekân ve yemek", "Venue and dinner"), 240_000L, 120_000L), Triple(p("Fotoğraf", "Photography"), 45_000L, 15_000L), Triple(p("Gelinlik", "Dress"), 38_000L, 38_000L), Triple(p("Müzik", "Music"), 30_000L, 0L))
  return Event("Kx7mPq2RtA", i, guests, replies, todos, items.mapIndexed { n, (a, b, c) -> Expense("e$n", a, b, c) }, listOf(Table("m1", p("Masa 1", "Table 1"), 10), Table("m2", p("Masa 2", "Table 2"), 8)), 400_000, links = guests.associate { it.token to it.name }, owner = "u1", seenAt = now - 3 * 3_600_000L, fetchedAt = now, changedAt = now)
}
/** Yayında ve değişmemiş hâli */
fun AppState.asLive(e: Event) = e.copy(published = publicJson(e.invite), open = true)
fun liveUser(e: Event = sample(), settings: Settings = Settings(language = "tr", reduceMotion = true)): UserState { val a = appState(); return UserState(settings, listOf(a.asLive(e))) }

/** Robolectric kitaplıkların sağlayıcısını başlatmaz; Compose kaynakları bağlamı buradan alır. */
fun initResources() {
  @Suppress("UNCHECKED_CAST") val c = Class.forName("org.jetbrains.compose.resources.AndroidContextProvider") as Class<android.content.ContentProvider>
  org.robolectric.Robolectric.buildContentProvider(c).create(android.content.pm.ProviderInfo().apply { authority = "akin.ai6.resources.AndroidContextProvider" })
}
