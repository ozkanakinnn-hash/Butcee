package akin.buka

import akin.buka.model.ArtJson
import akin.buka.model.LevelBook
import akin.buka.platform.Platform
import akin.buka.platform.Sfx
import akin.buka.platform.Shop
import akin.buka.platform.ShopListener
import androidx.compose.ui.geometry.Offset
import java.io.File

class FakeShop : Shop {
  lateinit var listener: ShopListener; val calls = ArrayList<String>()
  override fun start(listener: ShopListener) { this.listener = listener }
  override fun refresh() { calls += "refresh" }
  override fun buy() { calls += "buy" }
  override fun restore() { calls += "restore" }
}

class FakePlatform(override val language: String = "tr", override val reduceMotion: Boolean = false, override val shop: FakeShop = FakeShop()) : Platform {
  val files = HashMap<String, String>(); val played = ArrayList<Sfx>(); var looping = false; val loops = ArrayList<Sfx>()
  override fun read(name: String) = files[name]
  override fun write(name: String, text: String) { files[name] = text }
  override fun loadSound(sfx: Sfx, wav: ByteArray) {}
  override fun play(sfx: Sfx) { played += sfx }
  override fun loop(sfx: Sfx, on: Boolean) { looping = on; if (on) loops += sfx }
  override fun stopAll() { looping = false }
  val opened = ArrayList<String>()
  override fun openUrl(url: String) { opened += url }
}

private val dir = File("../shared/src/commonMain/composeResources/files")
fun file(name: String) = File(dir, name).readText()
val book: LevelBook by lazy { ArtJson.decodeFromString(file("seviyeler.json")) }
val art by lazy { Art(book, ArtJson.decodeFromString(file("buka.json")), ArtJson.decodeFromString(file("logo.json"))) }

/** Çocuğun karalaması gibi: alanı satır satır gezen parmak yolu. */
fun scribble(gap: Float = 70f): List<Pair<Offset, Offset>> = generateSequence(40f) { it + gap }.takeWhile { it < 1000f }.map { Offset(20f, it) to Offset(980f, it) }.toList()

/** Robolectric'te içerik sağlayıcı kendiliğinden başlamaz; yazı tipleri için gerekli. */
fun initResources() {
  @Suppress("UNCHECKED_CAST")
  val c = Class.forName("org.jetbrains.compose.resources.AndroidContextProvider") as Class<android.content.ContentProvider>
  org.robolectric.Robolectric.buildContentProvider(c).create(android.content.pm.ProviderInfo().apply { authority = "akin.ai6.resources.AndroidContextProvider" })
}
