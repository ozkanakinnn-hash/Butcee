package akin.tesrif

import akin.tesrif.data.Backend
import akin.tesrif.data.BackendException
import akin.tesrif.data.Backup
import akin.tesrif.data.Fail
import akin.tesrif.data.PublicJson
import akin.tesrif.data.UserStore
import akin.tesrif.data.coverFile
import akin.tesrif.i18n.Strings
import akin.tesrif.logic.csv
import akin.tesrif.logic.ibanValid
import akin.tesrif.logic.newCode
import akin.tesrif.logic.parseLocal
import akin.tesrif.logic.people
import akin.tesrif.logic.waNumber
import akin.tesrif.model.Ceremony
import akin.tesrif.model.Design
import akin.tesrif.model.Event
import akin.tesrif.model.Guest
import akin.tesrif.model.Invite
import akin.tesrif.model.Session
import akin.tesrif.model.Settings
import akin.tesrif.model.Todo
import akin.tesrif.model.eventType
import akin.tesrif.model.starterTodos
import akin.tesrif.platform.Platform
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

enum class Tab { INVITE, GUESTS, PLAN }
enum class Section { NAMES, PLACE, REPLY, GIFT, ALBUM, CONTACT }
sealed interface Route {
  data object New : Route
  data class Open(val code: String) : Route
  data class Designs(val code: String) : Route
  data class Edit(val code: String, val section: Section) : Route
  data class Share(val code: String) : Route
  data class GuestPage(val code: String, val key: String?) : Route
  data class Paste(val code: String) : Route
  data object Settings : Route
  data object Account : Route
}
enum class Status { DRAFT, LIVE, CHANGED }

/** Başlangıçta dosyalardan gelenler. */
class Boot(val designs: List<Design>, val backend: Backend)

class AppState(
  val platform: Platform, private val store: UserStore, private val scope: CoroutineScope, private val now: () -> Long,
  private val worker: CoroutineDispatcher = Dispatchers.Default,
  private val boot: suspend (onSession: (Session?) -> Unit) -> Boot,
) {
  var user by mutableStateOf(store.load()); private set
  var designs by mutableStateOf<List<Design>>(emptyList()); private set
  var ready by mutableStateOf(false); private set
  val stack = mutableStateListOf<Route>()
  var tab by mutableStateOf(Tab.INVITE)
  var message by mutableStateOf<String?>(null)
  /** Süren iş (yayımlama, giriş gibi); düğmeler bu sırada kapalıdır. */
  var busy by mutableStateOf(false); private set
  var refreshing by mutableStateOf(false); private set
  private lateinit var backend: Backend
  private val covers = mutableStateMapOf<String, ImageBitmap>()
  private var push: Job? = null

  val english: Boolean get() = (user.settings.language ?: platform.languageCode) != "tr"
  val s: Strings get() = if (english) EN else TR
  val site get() = backend.config.url
  val events: List<Event> get() = user.events
  fun event(code: String): Event? = user.events.find { it.code == code }
  fun design(id: String): Design = designs.find { it.id == id } ?: designs.find { it.id == "sade" } ?: designs.first()

  fun load() {
    scope.launch {
      val b = boot { ses -> user = user.copy(session = ses); store.save(user) }
      designs = b.designs; backend = b.backend; ready = true
      if (user.session?.email != null) quiet { pull() }
    }
  }

  // --- Yerel değişiklikler ---
  private fun put(events: List<Event>) { user = user.copy(events = events); store.save(user) }
  /** Hesaba da kaydedilecek değişiklik. */
  fun change(code: String, f: (Event) -> Event) {
    put(user.events.map { if (it.code == code) f(it).copy(changedAt = maxOf(now(), it.changedAt + 1)) else it }); schedulePush()
  }
  /** Yalnızca bu telefonu ilgilendiren değişiklik (gelen yanıtlar, okundu bilgisi). */
  private fun local(code: String, f: (Event) -> Event) = put(user.events.map { if (it.code == code) f(it) else it })
  fun invite(code: String, f: (Invite) -> Invite) = change(code) { it.copy(invite = f(it.invite)) }
  fun ceremony(code: String, id: String, f: (Ceremony) -> Ceremony) = invite(code) { i -> i.copy(cers = i.cers.map { if (it.id == id) f(it) else it }) }
  fun guest(code: String, token: String, f: (Guest) -> Guest) = change(code) { e -> e.copy(guests = e.guests.map { if (it.token == token) f(it) else it }) }
  fun settings(f: (Settings) -> Settings) { user = user.copy(settings = f(user.settings)); store.save(user) }

  // --- Gezinme ---
  fun open(r: Route) { stack += r }
  fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
  fun openEvent(code: String, to: Tab = Tab.INVITE) { tab = to; stack.clear(); stack += Route.Open(code); val e = event(code) ?: return; if (e.published != null && now() - e.fetchedAt > 30_000) refresh(code, silent = true) }

  fun create(type: String, today: kotlinx.datetime.LocalDate) {
    val t = eventType(type); val code = newCode(10); val id = newCode(6)
    val e = Event(code, Invite(type = type, lead = t.lead(english), msg = t.messages(english).first(), design = t.design, lang = if (english) "en" else "tr", cers = listOf(Ceremony(id, t.ceremony(english), ""))),
      todos = starterTodos(type, english).map { (text, before) -> Todo(newCode(8), text, before = before) }, changedAt = now())
    put(listOf(e) + user.events); schedulePush()
    openEvent(code); open(Route.Edit(code, Section.NAMES))
  }
  /** Yeni kodla, yayımlanmamış kopya; davetliler gelir, yanıtlar gelmez. */
  fun duplicate(code: String) {
    val e = event(code) ?: return; val next = newCode(10)
    platform.files.read(coverFile(code))?.let { platform.files.write(coverFile(next), it) }
    val copy = Event(next, e.invite, e.guests.map { it.copy(token = newCode(20), manual = emptyMap(), sentAt = null, rid = null) }, todos = e.todos, expenses = e.expenses, tables = e.tables, budget = e.budget, coverRev = if (e.invite.cover) 1 else 0, changedAt = now())
    put(listOf(copy) + user.events); schedulePush(); openEvent(next); message = s.duplicated
  }

  fun missing(i: Invite): List<Pair<Section, String>> = buildList {
    if (i.a.isBlank()) add(Section.NAMES to s.needName)
    if (i.cers.isEmpty() || i.cers.any { parseLocal(it.start) == null }) add(Section.PLACE to s.needDate)
    else if (i.cers.any { it.name.isBlank() }) add(Section.PLACE to s.needCeremonyName)
    if (i.iban?.no.orEmpty().isNotBlank() && !ibanValid(i.iban!!.no)) add(Section.GIFT to s.badIban)
    if (i.album.isNotBlank() && !isHttps(i.album)) add(Section.ALBUM to s.badLink)
    if (i.contact?.tel.orEmpty().isNotBlank() && waNumber(i.contact!!.tel) == null) add(Section.CONTACT to s.badPhone)
  }
  fun isHttps(u: String) = Regex("https://[^\\s/]+\\.[^\\s]+").matches(u.trim())

  /** Web sayfasının okuyacağı biçim: boş alanlar ayıklanmış, törenler tarih sırasında. */
  fun publicJson(i: Invite): String = PublicJson.encodeToString(Invite.serializer(), i.copy(
    a = i.a.trim(), b = i.b.trim(), lead = i.lead.trim(), msg = i.msg.trim(), fam1 = i.fam1.trim(), fam2 = i.fam2.trim(), album = i.album.trim(), cers = i.sorted.map { it.copy(map = it.map.trim().takeIf(::isHttps).orEmpty()) },
    main = i.mainCeremony?.id.orEmpty(), iban = i.iban?.takeIf { it.no.isNotBlank() }, contact = i.contact?.takeIf { it.tel.isNotBlank() }))
  fun status(e: Event): Status = when { !e.open || e.published == null -> Status.DRAFT; e.published != publicJson(e.invite) || e.coverRev != e.coverSent -> Status.CHANGED; else -> Status.LIVE }
  fun link(e: Event, g: Guest? = null) = "$site/${e.code}" + (g?.let { "?g=${it.token}" } ?: "")

  // --- Kapak fotoğrafı ---
  fun cover(e: Event): ImageBitmap? {
    if (!e.invite.cover) return null
    return covers["${e.code}-${e.coverRev}"] ?: platform.files.read(coverFile(e.code))?.let { runCatching { Base64.decode(it).decodeToImageBitmap() }.getOrNull() }
  }
  fun pickCover(code: String) = platform.pickPhoto { bytes ->
    val e = event(code) ?: return@pickPhoto
    val img = bytes?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() }
    if (img == null) { message = s.photoFailed; return@pickPhoto }
    platform.files.write(coverFile(code), Base64.encode(bytes))
    covers["$code-${e.coverRev + 1}"] = img
    change(code) { it.copy(coverRev = it.coverRev + 1, invite = it.invite.copy(cover = true, design = if (design(it.invite.design).slot != null) it.invite.design else "foto-krem")) }
  }
  fun removeCover(code: String) = invite(code) { it.copy(cover = false) }

  // --- Sunucu işleri ---
  private fun failText(f: Fail) = s.fail(f)
  private suspend fun quiet(f: suspend () -> Unit) { try { f() } catch (e: CancellationException) { throw e } catch (_: BackendException) { } }
  private fun work(f: suspend () -> Unit) {
    if (busy) return
    busy = true
    scope.launch { try { f() } catch (e: CancellationException) { throw e } catch (e: BackendException) { onFail(e.fail) } finally { busy = false } }
  }
  private fun onFail(f: Fail) {
    // Oturum sunucuda yoksa (hesap silinmiş) eskisiyle uğraşma; adsız hesap yeniden açılır
    if (f == Fail.SESSION && user.session?.email == null) { backend.forget(); user = user.copy(session = null); store.save(user) }
    message = failText(f)
  }

  fun publish(code: String, then: () -> Unit = {}) {
    val e = event(code) ?: return
    if (missing(e.invite).isNotEmpty()) { message = s.fillMissing; return }
    work {
      val json = publicJson(e.invite); val rev = e.coverRev
      val image = if (e.invite.cover && rev != e.coverSent) platform.files.read(coverFile(code)) else null
      if (json.encodeToByteArray().size > 20_000) { message = s.tooLong; return@work }
      try {
        val uid = backend.publish(user.session, e, json, true, image)
        change(code) { it.copy(published = json, open = true, owner = uid, coverSent = rev, links = e.guests.associate { g -> g.token to g.name }) }
        message = s.publishedOk; then()
      } catch (x: BackendException) { if (x.fail == Fail.DENIED && e.owner != null && e.owner != user.session?.uid) message = s.otherOwner else throw x }
    }
  }
  fun unpublish(code: String) = work {
    val e = event(code) ?: return@work
    backend.publish(user.session, e, e.published ?: publicJson(e.invite), false, null)
    change(code) { it.copy(open = false) }; message = s.unpublishedOk
  }
  fun delete(code: String) = work {
    val e = event(code) ?: return@work
    if (e.published != null || e.syncedAt > 0) backend.deleteEvent(user.session, code, e.published != null)
    drop(listOf(code)); stack.clear(); message = s.deletedOk
  }
  private fun drop(codes: List<String>) { put(user.events.filter { it.code !in codes }); codes.forEach { platform.files.delete(coverFile(it)) } }

  fun refresh(code: String, silent: Boolean = false) {
    val e = event(code) ?: return
    if (e.published == null || refreshing) return
    refreshing = true
    scope.launch {
      try { val r = backend.replies(user.session, code); local(code) { it.copy(replies = r, fetchedAt = now()) } }
      catch (x: CancellationException) { throw x } catch (x: BackendException) { if (!silent) onFail(x.fail) } finally { refreshing = false }
    }
  }
  fun fresh(e: Event) = e.replies.count { it.at > e.seenAt }
  fun seen(code: String) { val e = event(code) ?: return; val last = e.replies.maxOfOrNull { it.at } ?: return; if (last > e.seenAt) local(code) { it.copy(seenAt = last) } }

  // --- Davetliler ---
  fun addGuests(code: String, list: List<Pair<String, String>>): Int {
    val e = event(code) ?: return 0
    val have = e.guests.map { it.name.lowercase() to waNumber(it.phone) }.toMutableSet()
    val add = list.mapNotNull { (n, p) -> val name = n.trim().take(80); if (name.isEmpty() || !have.add(name.lowercase() to waNumber(p))) null else Guest(newCode(20), name, p.trim()) }
    if (add.isNotEmpty()) change(code) { it.copy(guests = it.guests + add) }
    return add.size
  }
  fun adopt(code: String, rid: String) = change(code) { e -> val r = e.replies.first { it.rid == rid }; e.copy(guests = e.guests + Guest(newCode(20), r.name, rid = rid)) }
  /** Davetliyi ve sunucudaki yanıtını siler. */
  fun removePerson(code: String, token: String?, rid: String?) = work {
    if (rid != null) backend.deleteReply(user.session, code, rid)
    change(code) { e -> e.copy(guests = e.guests.filter { it.token != token }, replies = e.replies.filter { it.rid != rid }) }
    back()
  }
  fun inviteText(e: Event, g: Guest?): String = Strings(e.invite.lang == "en").shareText(e.invite, g?.name, link(e, g))

  /** Kişisel bağlantı önce sunucuya yazılır, sonra WhatsApp (numara yoksa paylaşım penceresi) açılır. */
  fun send(code: String, token: String) {
    val e = event(code) ?: return; val g = e.guests.find { it.token == token } ?: return
    if (!e.open) { message = s.publishFirst; return }
    work {
      if (e.links[token] != g.name) { backend.links(user.session, e); change(code) { it.copy(links = e.guests.associate { x -> x.token to x.name }) } }
      val text = inviteText(e, g); val no = waNumber(g.phone)
      if (no != null) { if (!platform.openUrl("https://wa.me/$no?text=" + encode(text))) platform.shareText(text) } else platform.shareText(text)
      guest(code, token) { it.copy(sentAt = now()) }
    }
  }
  fun encode(t: String) = t.encodeToByteArray().joinToString("") { b -> val c = b.toInt() and 0xff; if (c < 128 && (c.toChar().isLetterOrDigit() || c.toChar() in "-._~")) c.toChar().toString() else "%" + c.toString(16).uppercase().padStart(2, '0') }

  fun exportGuests(code: String) {
    val e = event(code) ?: return; val cers = e.invite.sorted
    val rows = listOf(listOf(s.name, s.phone, s.group, s.table) + cers.map { it.name } + listOf(s.adults, s.kids, s.note)) + people(e).map { p ->
      listOf(p.name, p.guest?.phone.orEmpty(), p.guest?.group.orEmpty(), e.tables.find { it.id == p.guest?.table }?.name.orEmpty()) + cers.map { c -> when (p.answer(c.id)) { true -> s.coming; false -> s.notComing; null -> s.waiting } } +
        listOf(if (p.comes) p.adults.toString() else "0", if (p.comes) p.kids.toString() else "0", p.reply?.note.orEmpty())
    }
    platform.shareFile("${s.guestFile}.csv", "text/csv", csv(rows).encodeToByteArray())
  }

  // --- Yedek ---
  fun exportBackup() {
    val c = user.events.filter { it.invite.cover }.mapNotNull { e -> platform.files.read(coverFile(e.code))?.let { e.code to it } }.toMap()
    platform.exportFile("tesrif-yedek.json", "application/json", Backup.export(user.events.map { it.copy(syncedAt = 0) }, c))
  }
  fun importBackup() = platform.importText { text ->
    val b = text?.let(Backup::read)
    if (b == null) { message = s.badBackup; return@importText }
    b.covers.forEach { (code, img) -> if (platform.files.read(coverFile(code)) == null) platform.files.write(coverFile(code), img) }
    val old = user.events.associateBy { it.code }
    put(Backup.merge(user.events, b.events).map { it.copy(syncedAt = old[it.code]?.syncedAt ?: 0) }); schedulePush(); message = s.restored(b.events.size)
  }

  // --- Hesap ve eşitleme (yalnızca e-posta eklenmişse) ---
  private fun schedulePush() {
    if (user.session?.email == null || !ready) return
    push?.cancel(); push = scope.launch { delay(4000); quiet { pushNow() } }
  }
  private suspend fun pushNow() {
    for (e in user.events.filter { it.changedAt > it.syncedAt }) { backend.saveBook(user.session, e); local(e.code) { it.copy(syncedAt = e.changedAt) } }
  }
  private suspend fun pull() {
    val remote = backend.loadBook(user.session).associateBy { it.code }
    val next = user.events.mapNotNull { l ->
      val r = remote[l.code]
      when { r == null -> l.takeIf { it.syncedAt == 0L }; r.changedAt > l.changedAt -> r.copy(replies = l.replies, seenAt = l.seenAt, syncedAt = r.changedAt); else -> l }
    } + remote.values.filter { r -> user.events.none { it.code == r.code } }.map { it.copy(syncedAt = it.changedAt) }
    val stale = next.filter { n -> n.invite.cover && n.published != null && (event(n.code)?.coverRev != n.coverRev || platform.files.read(coverFile(n.code)) == null) }
    put(next)
    for (e in stale) backend.cover(user.session, e.code)?.let { img -> platform.files.write(coverFile(e.code), img); runCatching { Base64.decode(img).decodeToImageBitmap() }.onSuccess { covers["${e.code}-${e.coverRev}"] = it } }
    pushNow()
  }

  fun addEmail(email: String, password: String, done: () -> Unit) = work {
    backend.addEmail(user.session, email.trim(), password); quiet { pushNow() }; message = s.emailAdded; done()
  }
  /** Adsız hesapta yayında davet varken başka hesaba geçilirse o davetler yönetilemez olurdu; önce uyarılır. */
  fun signIn(email: String, password: String, done: () -> Unit) {
    if (user.session != null && user.session?.email == null && user.events.any { it.open && it.owner == user.session?.uid }) { message = s.signInBlocked; return }
    work { backend.signIn(email.trim(), password); pull(); message = s.signedIn; done() }
  }
  fun resetPassword(email: String) = work { try { backend.resetPassword(email.trim(), english) } catch (e: BackendException) { if (e.fail != Fail.BAD_LOGIN) throw e }; message = s.resetSent }
  /** Önce her şey hesaba kaydedilir, sonra telefondan kaldırılır. */
  fun signOut(done: () -> Unit) = work { push?.cancel(); pushNow(); drop(user.events.map { it.code }); backend.forget(); user = user.copy(session = null); store.save(user); message = s.signedOut; done() }
  /** Sunucudaki davetler, yanıtlar, bağlantılar ve hesap silinir; ardından telefondaki veriler. */
  fun deleteEverything(password: String?, done: () -> Unit) = work {
    push?.cancel()
    val ses = user.session
    if (ses != null) {
      if (ses.email != null && password != null) backend.signIn(ses.email, password)
      val books = if (ses.email != null) backend.loadBook(user.session) else emptyList()
      val all = (books + user.events).groupBy { it.code }
      for ((code, list) in all) { val live = list.any { it.published != null && (it.owner == null || it.owner == ses.uid) }; if (live || list.any { it.syncedAt > 0 }) backend.deleteEvent(user.session, code, live) }
      // Eski adsız hesap yeniden giriş yapamadığından silinemeyebilir; geriye verisi olmayan rastgele bir kimlik kalır
      try { backend.deleteAccount(user.session!!) } catch (x: BackendException) { if (x.fail != Fail.OLD_LOGIN || ses.email != null) throw x; backend.forget() }
    }
    drop(user.events.map { it.code }); user = user.copy(session = null, events = emptyList()); store.save(user); stack.clear(); message = s.allDeleted; done()
  }

  suspend fun <T> background(f: () -> T): T = withContext(worker) { f() }

  companion object { private val TR = Strings(false); private val EN = Strings(true) }
}
