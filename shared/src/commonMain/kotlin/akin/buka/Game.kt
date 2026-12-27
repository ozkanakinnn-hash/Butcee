package akin.buka

import akin.buka.model.ArtJson
import akin.buka.model.BukaArt
import akin.buka.model.Level
import akin.buka.model.LevelBook
import akin.buka.model.LogoArt
import akin.buka.platform.Platform
import akin.buka.platform.Sfx
import akin.buka.platform.ShopListener
import akin.buka.platform.ShopNote
import akin.buka.resources.Res
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable

/** Kayıt: biten resimler ve çocuğun seçtiği renkler (bölge sırası → renk). Alan adı değiştirme, yeni alana varsayılan ver. */
@Serializable data class Progress(val sound: Boolean = true, val done: Map<String, Map<Int, String>> = emptyMap(), val full: Boolean = false)

/** İlk bu kadar resim herkese açık; gerisi tek ödemeli Tam Sürüm ile açılır. Yayından sonra azaltma: açık resim kilitlenmez. */
const val FREE = 10

class Art(val book: LevelBook, val buka: BukaArt, val logo: LogoArt)

sealed interface Screen {
  data object Home : Screen
  data object Album : Screen
  /** Çocuğun gördüğü ara ekran: fiyat ve satın alma yok, yalnızca "bir büyüğünü çağır". */
  data object More : Screen
  /** Albümün sonundaki "Büyükler için": doğrudan ebeveyn kapısı (satın alana da açık). */
  data object Gate : Screen
  /** Ebeveyn kapısından geçince: Tam Sürüm. */
  data object Offer : Screen
  data class Play(val index: Int, val round: Int = 0) : Screen
}

class Game(val platform: Platform, val art: Art) {
  val text = Strings(platform.language == "tr")
  val levels: List<Level> get() = art.book.levels
  var screen by mutableStateOf<Screen>(Screen.Home)
  var progress by mutableStateOf(load()); private set

  private fun load() = runCatching { platform.read(FILE)?.let { ArtJson.decodeFromString<Progress>(it) } }.getOrNull() ?: Progress()
  private fun save(p: Progress) { progress = p; platform.write(FILE, ArtJson.encodeToString(Progress.serializer(), p)) }

  fun name(l: Level) = if (text.tr) l.tr else l.en
  fun colorName(id: String) = art.book.colors.getValue(id).let { if (text.tr) it.tr else it.en }

  fun sfx(s: Sfx) { if (progress.sound) platform.play(s) }
  private var stroke: Sfx? = null
  /** Süren çizim sesi: [Sfx.PEN], [Sfx.MARKER] ya da null (sus). Aynı ses yeniden başlatılmaz. */
  fun stroke(s: Sfx?) { val next = s.takeIf { progress.sound }; if (next == stroke) return; stroke?.let { platform.loop(it, false) }; stroke = next; next?.let { platform.loop(it, true) } }

  fun toggleSound() { save(progress.copy(sound = !progress.sound)); if (progress.sound) sfx(Sfx.TAP) else { stroke = null; platform.stopAll() } }
  fun finish(l: Level, colors: Map<Int, String>) = save(progress.copy(done = progress.done + (l.id to colors)))

  /** Bir kez boyanan resim her durumda açık kalır. */
  fun isOpen(i: Int) = i < FREE || progress.full || levels[i].id in progress.done
  fun open(i: Int, round: Int = 0) { screen = if (isOpen(i)) Screen.Play(i, round) else Screen.More }
  /** Oyna düğmesi: ilk açık ve bitmemiş resim; kalmadıysa albüm. */
  /** Albüm, sıradaki boyanmamış açık resmin biraz üstünden açılır (100 resmi baştan kaydırmak gerekmesin). */
  val albumStart: Int get() = (levels.indices.firstOrNull { isOpen(it) && levels[it].id !in progress.done } ?: 0).let { (it - 2).coerceAtLeast(0) }
  fun playNext() { val i = levels.indices.firstOrNull { isOpen(it) && levels[it].id !in progress.done }; screen = if (i == null) Screen.Album else Screen.Play(i) }
  fun after(index: Int) { if (index + 1 < levels.size) open(index + 1) else screen = Screen.Album }

  // --- Tam Sürüm
  var price by mutableStateOf<String?>(null); private set
  var busy by mutableStateOf(false); private set
  var note by mutableStateOf<ShopNote?>(null); private set
  /** Ebeveyn kapısının sorusu; küçük çocuk çarpma bilmez. */
  var gate by mutableStateOf(question()); private set
  private fun question() = (6..9).random() to (3..9).random()
  fun openGate() { gate = question(); screen = Screen.Gate }
  /** Doğruysa Tam Sürüm ekranı açılır, yanlışsa soru değişir. */
  fun answer(n: Int): Boolean { val ok = n == gate.first * gate.second; gate = question(); if (ok) { note = null; screen = Screen.Offer; if (price == null) platform.shop?.refresh() }; return ok }
  fun buy() { val shop = platform.shop; if (busy) return; if (shop == null) { note = ShopNote.FAILED; return }; note = null; if (price == null) shop.refresh() else { busy = true; shop.buy() } }
  fun restore() { val shop = platform.shop; if (busy) return; if (shop == null) { note = ShopNote.FAILED; return }; note = null; busy = true; shop.restore() }

  init {
    platform.shop?.start(object : ShopListener {
      override fun onPrice(price: String) { this@Game.price = price; if (note == ShopNote.FAILED) note = null }
      override fun onOwned() { busy = false; note = null; if (!progress.full) save(progress.copy(full = true)) }
      override fun onEnded(note: ShopNote) { busy = false; this@Game.note = note.takeIf { it != ShopNote.CANCELLED } }
    })
  }

  companion object {
    private const val FILE = "ilerleme.json"
    suspend fun loadArt(): Art {
      suspend fun text(f: String) = Res.readBytes("files/$f").decodeToString()
      return Art(ArtJson.decodeFromString(text("seviyeler.json")), ArtJson.decodeFromString(text("buka.json")), ArtJson.decodeFromString(text("logo.json")))
    }
    suspend fun loadSounds(p: Platform) = Sfx.entries.forEach { p.loadSound(it, Res.readBytes("files/ses/${it.file}.wav")) }
  }
}
