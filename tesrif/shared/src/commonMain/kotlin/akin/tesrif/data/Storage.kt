package akin.tesrif.data

import akin.tesrif.model.UserState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Uygulamanın özel klasöründeki dosyalar. write atomik olmalı (yarım dosya bırakmaz). */
interface Files {
  fun read(name: String): String?
  fun write(name: String, text: String)
  fun delete(name: String)
}

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = false; coerceInputValues = true }
/** Davet sayfasına giden veri: varsayılanlar da yazılır, web tarafı eksik alanla uğraşmaz. */
val PublicJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

class UserStore(private val files: Files, scope: CoroutineScope) {
  private val pending = Channel<UserState>(Channel.CONFLATED)

  init { scope.launch { for (s in pending) runCatching { files.write(FILE, AppJson.encodeToString(UserState.serializer(), s)) } } }

  fun load(): UserState {
    val text = files.read(FILE) ?: return UserState()
    return runCatching { AppJson.decodeFromString(UserState.serializer(), text) }.getOrElse {
      files.write("$FILE.bozuk", text) // veriyi silme, kenara koy
      UserState()
    }
  }

  fun save(state: UserState) { pending.trySend(state) }

  companion object { const val FILE = "user.json" }
}

/** Kapak fotoğrafı (base64 JPEG) davet başına ayrı dosyadadır; user.json küçük kalır. */
fun coverFile(code: String) = "cover-$code.txt"
