package akin.tesrif.data

import akin.tesrif.model.Event
import akin.tesrif.model.Reply
import akin.tesrif.model.Session
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** files/firebase.json; kurulum iş akışı doldurur. Web anahtarı gizli değildir, erişimi web/firestore.rules sınırlar. */
@Serializable data class FirebaseConfig(val projectId: String = "", val apiKey: String = "", val site: String = "") {
  val ready get() = projectId.isNotEmpty() && apiKey.isNotEmpty()
  val url get() = site.ifEmpty { "https://$projectId.web.app" }.trimEnd('/')
}
data class Endpoints(
  val auth: String = "https://identitytoolkit.googleapis.com", val token: String = "https://securetoken.googleapis.com", val firestore: String = "https://firestore.googleapis.com",
)

enum class Fail { OFFLINE, NOT_READY, SESSION, DENIED, EMAIL_TAKEN, BAD_EMAIL, WEAK_PASSWORD, BAD_LOGIN, TOO_MANY, OLD_LOGIN, OTHER }
class BackendException(val fail: Fail, detail: String = "") : Exception("$fail $detail")

/**
 * Firebase ile REST üzerinden konuşur (SDK yok): adsız hesap + isteğe bağlı e-posta, davetler, kişisel bağlantılar, yanıtlar, özel defter.
 * Sunucu saati `at` alanına yazılır; kurallar başka saate izin vermez.
 */
class Backend(private val http: HttpClient, val config: FirebaseConfig, private val at: Endpoints = Endpoints(), private val now: () -> Long, private val onSession: (Session?) -> Unit) {
  private var idToken: String? = null
  private var expires = 0L
  private val lock = Mutex()
  private val docs get() = "projects/${config.projectId}/databases/(default)/documents"

  private suspend fun call(method: HttpMethod, url: String, body: JsonElement? = null, token: String? = null, locale: String? = null): JsonObject {
    if (!config.ready) throw BackendException(Fail.NOT_READY)
    val res = try {
      http.request(url) {
        this.method = method
        if (token != null) header("Authorization", "Bearer $token")
        if (locale != null) header("X-Firebase-Locale", locale)
        if (body != null) { contentType(ContentType.Application.Json); setBody(body.toString()) }
      }.let { it.status to it.bodyAsText() }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { throw BackendException(Fail.OFFLINE, e.message.orEmpty()) }
    val json = runCatching { AppJson.parseToJsonElement(res.second).jsonObject }.getOrElse { JsonObject(emptyMap()) }
    if (res.first.isSuccess()) return json
    val msg = json["error"]?.let { it as? JsonObject }?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty()
    throw BackendException(when {
      msg.startsWith("EMAIL_EXISTS") -> Fail.EMAIL_TAKEN
      msg.startsWith("INVALID_EMAIL") || msg.startsWith("MISSING_EMAIL") -> Fail.BAD_EMAIL
      msg.startsWith("WEAK_PASSWORD") || msg.startsWith("MISSING_PASSWORD") -> Fail.WEAK_PASSWORD
      msg.startsWith("INVALID_LOGIN") || msg.startsWith("EMAIL_NOT_FOUND") || msg.startsWith("INVALID_PASSWORD") -> Fail.BAD_LOGIN
      msg.startsWith("TOO_MANY") || res.first.value == 429 -> Fail.TOO_MANY
      msg.startsWith("CREDENTIAL_TOO_OLD") -> Fail.OLD_LOGIN
      msg.startsWith("TOKEN_EXPIRED") || msg.startsWith("USER_NOT_FOUND") || msg.startsWith("INVALID_REFRESH_TOKEN") || msg.startsWith("USER_DISABLED") || msg.startsWith("INVALID_ID_TOKEN") || res.first.value == 401 -> Fail.SESSION
      res.first.value == 403 -> Fail.DENIED
      res.first.value >= 500 -> Fail.OFFLINE
      else -> Fail.OTHER
    }, "${res.first.value} $msg")
  }

  // --- Oturum ---
  private fun account(action: String) = "${at.auth}/v1/accounts:$action?key=${config.apiKey}"
  private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull

  private fun accept(j: JsonObject, email: String?): Session {
    idToken = j.str("idToken"); expires = now() + ((j.str("expiresIn")?.toLongOrNull() ?: 3600) - 300) * 1000
    return Session(j.str("localId")!!, j.str("refreshToken")!!, email).also(onSession)
  }

  /** Geçerli jeton; oturum yoksa adsız hesap açar. */
  private suspend fun token(session: Session?): Pair<String, String> = lock.withLock {
    val s = session ?: known
    if (s == null) { val n = accept(call(HttpMethod.Post, account("signUp"), buildJsonObject { put("returnSecureToken", true) }), null); known = n; return@withLock n.uid to idToken!! }
    known = s
    val t = idToken
    if (t != null && now() < expires) return@withLock s.uid to t
    val j = call(HttpMethod.Post, "${at.token}/v1/token?key=${config.apiKey}", buildJsonObject { put("grant_type", "refresh_token"); put("refresh_token", s.refresh) })
    idToken = j.str("id_token"); expires = now() + ((j.str("expires_in")?.toLongOrNull() ?: 3600) - 300) * 1000
    j.str("refresh_token")?.takeIf { it != s.refresh }?.let { r -> known = s.copy(refresh = r).also(onSession) }
    s.uid to idToken!!
  }
  private var known: Session? = null

  suspend fun open(session: Session?): String = token(session).first

  suspend fun addEmail(session: Session?, email: String, password: String): Session {
    val (_, t) = token(session)
    val j = call(HttpMethod.Post, account("update"), buildJsonObject { put("idToken", t); put("email", email); put("password", password); put("returnSecureToken", true) })
    return accept(j, email).also { known = it }
  }
  suspend fun signIn(email: String, password: String): Session =
    accept(call(HttpMethod.Post, account("signInWithPassword"), buildJsonObject { put("email", email); put("password", password); put("returnSecureToken", true) }), email).also { known = it }
  suspend fun resetPassword(email: String, english: Boolean) {
    call(HttpMethod.Post, account("sendOobCode"), buildJsonObject { put("requestType", "PASSWORD_RESET"); put("email", email) }, locale = if (english) "en" else "tr")
  }
  suspend fun deleteAccount(session: Session) {
    val (_, t) = token(session)
    call(HttpMethod.Post, account("delete"), buildJsonObject { put("idToken", t) })
    forget()
  }
  fun forget() { idToken = null; expires = 0; known = null }

  // --- Firestore ---
  private fun value(v: Any): JsonObject = buildJsonObject { when (v) { is Boolean -> put("booleanValue", v); is Bytes -> put("bytesValue", v.base64); else -> put("stringValue", v.toString()) } }
  private class Bytes(val base64: String)

  private fun update(path: String, fields: Map<String, Any>, stamped: Boolean = true) = buildJsonObject {
    putJsonObject("update") { put("name", "$docs/$path"); putJsonObject("fields") { fields.forEach { (k, v) -> put(k, value(v)) } } }
    if (stamped) putJsonArray("updateTransforms") { add(buildJsonObject { put("fieldPath", "at"); put("setToServerValue", "REQUEST_TIME") }) }
  }
  private fun remove(name: String) = buildJsonObject { put("delete", name) }

  private suspend fun commit(token: String, writes: List<JsonObject>) = writes.chunked(200).forEach { part ->
    call(HttpMethod.Post, "${at.firestore}/v1/$docs:commit", buildJsonObject { put("writes", buildJsonArray { part.forEach { add(it) } }) }, token)
  }

  private suspend fun list(token: String, path: String): List<JsonObject> {
    val out = ArrayList<JsonObject>(); var page: String? = null
    do {
      val j = call(HttpMethod.Get, "${at.firestore}/v1/$docs/$path?pageSize=300" + (page?.let { "&pageToken=$it" } ?: ""), token = token)
      j["documents"]?.jsonArray?.forEach { out += it.jsonObject }
      page = j.str("nextPageToken")
    } while (page != null)
    return out
  }
  private fun JsonObject.field(k: String): JsonPrimitive? = this["fields"]?.jsonObject?.get(k)?.jsonObject?.values?.firstOrNull()?.jsonPrimitive

  /** Daveti, sonra kapağı ve kişisel bağlantıları yazar. Sıra önemli: kurallar önce davetin var olmasını ister. */
  suspend fun publish(session: Session?, e: Event, json: String, open: Boolean, cover: String?): String {
    val (uid, t) = token(session)
    commit(t, listOf(update("invites/${e.code}", mapOf("owner" to uid, "json" to json, "open" to open, "rsvp" to e.invite.rsvp))))
    if (cover != null) commit(t, listOf(update("invites/${e.code}/media/cover", mapOf("jpg" to Bytes(cover)), stamped = false)))
    links(session, e)
    return uid
  }
  /** Yeni ya da adı değişmiş kişisel bağlantıları yazar, listeden çıkanları siler. */
  suspend fun links(session: Session?, e: Event) {
    val (_, t) = token(session)
    val fresh = e.guests.filter { e.links[it.token] != it.name }.map { update("invites/${e.code}/links/${it.token}", mapOf("name" to it.name), stamped = false) }
    val gone = (e.links.keys - e.guests.map { it.token }.toSet()).map { remove("$docs/invites/${e.code}/links/$it") }
    commit(t, fresh + gone)
  }

  /** Özel defter: davetliler, yapılacaklar, bütçe, masalar. Yalnızca hesabın sahibi okur. */
  suspend fun saveBook(session: Session?, e: Event) {
    val (uid, t) = token(session)
    val json = AppJson.encodeToString(Event.serializer(), e.copy(replies = emptyList()))
    if (json.length > 850_000) throw BackendException(Fail.OTHER, "defter büyük")
    commit(t, listOf(update("users/$uid/events/${e.code}", mapOf("json" to json))))
  }
  suspend fun loadBook(session: Session?): List<Event> {
    val (uid, t) = token(session)
    return list(t, "users/$uid/events").mapNotNull { d -> d.field("json")?.contentOrNull?.let { runCatching { AppJson.decodeFromString(Event.serializer(), it) }.getOrNull() } }
  }
  suspend fun cover(session: Session?, code: String): String? {
    val (_, t) = token(session)
    return try { call(HttpMethod.Get, "${at.firestore}/v1/$docs/invites/$code/media/cover", token = t).field("jpg")?.contentOrNull } catch (e: BackendException) { if (e.fail == Fail.OFFLINE) throw e else null }
  }

  @Serializable private data class Body(val a: Map<String, Boolean> = emptyMap(), val n: Int = 0, val k: Int = 0, val note: String = "", val g: String? = null)
  @OptIn(ExperimentalTime::class)
  suspend fun replies(session: Session?, code: String): List<Reply> {
    val (_, t) = token(session)
    return list(t, "invites/$code/replies").mapNotNull { d ->
      val b = runCatching { AppJson.decodeFromString(Body.serializer(), d.field("json")!!.contentOrNull!!) }.getOrNull() ?: return@mapNotNull null
      Reply(d.str("name")!!.substringAfterLast('/'), d.field("name")?.contentOrNull.orEmpty(), b.a, b.n.coerceIn(0, 50), b.k.coerceIn(0, 50), b.note.take(600), b.g,
        d.field("at")?.contentOrNull?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() } ?: 0)
    }
  }
  suspend fun deleteReply(session: Session?, code: String, rid: String) { val (_, t) = token(session); commit(t, listOf(remove("$docs/invites/$code/replies/$rid"))) }

  /** Alt belgeler önce: davet silinirse kurallar sahibini tanıyamaz. */
  suspend fun deleteEvent(session: Session?, code: String, published: Boolean) {
    val (uid, t) = token(session)
    if (published) {
      val inner = list(t, "invites/$code/replies") + list(t, "invites/$code/links")
      commit(t, inner.map { remove(it.str("name")!!) } + remove("$docs/invites/$code/media/cover"))
      commit(t, listOf(remove("$docs/invites/$code")))
    }
    commit(t, listOf(remove("$docs/users/$uid/events/$code")))
  }

  companion object {
    fun client() = HttpClient { expectSuccess = false; install(HttpTimeout) { requestTimeoutMillis = 25_000; connectTimeoutMillis = 12_000 } }
  }
}
