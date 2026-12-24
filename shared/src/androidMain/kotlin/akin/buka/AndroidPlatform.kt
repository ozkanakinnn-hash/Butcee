package akin.buka

import akin.buka.platform.Platform
import akin.buka.platform.Sfx
import akin.buka.platform.Shop
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.provider.Settings
import java.io.File
import java.util.Locale

class AndroidPlatform(private val context: Context, override val shop: Shop? = null) : Platform {
  override val language get() = Locale.getDefault().language
  override val reduceMotion get() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

  override fun read(name: String): String? = runCatching { File(context.filesDir, name).takeIf { it.exists() }?.readText() }.getOrNull()
  override fun write(name: String, text: String) { val f = File(context.filesDir, name); val tmp = File(context.filesDir, "$name.tmp"); tmp.writeText(text); if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() } }

  private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
  private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attrs).build()
  private val ids = HashMap<Sfx, Int>(); private var looping = 0

  override fun loadSound(sfx: Sfx, wav: ByteArray) { val f = File(context.cacheDir, "${sfx.file}.wav"); f.writeBytes(wav); ids[sfx] = pool.load(f.path, 1) }
  override fun play(sfx: Sfx) { ids[sfx]?.let { pool.play(it, .9f, .9f, 1, 0, 1f) } }
  override fun loop(sfx: Sfx, on: Boolean) {
    if (looping != 0) { pool.stop(looping); looping = 0 }
    if (on) ids[sfx]?.let { looping = pool.play(it, .55f, .55f, 1, -1, 1f) }
  }
  override fun stopAll() = loop(Sfx.MARKER, false)
  override fun openUrl(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}
