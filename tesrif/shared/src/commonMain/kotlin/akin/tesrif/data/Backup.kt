package akin.tesrif.data

import akin.tesrif.model.Event
import kotlinx.serialization.Serializable

/** Yedek dosyası: bütün davetler ve kapak fotoğrafları. Oturum bilgisi yedeğe girmez. Geri yükleme birleştirir, silmez. */
object Backup {
  @Serializable private data class File(val format: String, val version: Int, val events: List<Event>, val covers: Map<String, String> = emptyMap())
  private const val FORMAT = "tesrif-backup"
  const val MAX = 20_000_000

  fun export(events: List<Event>, covers: Map<String, String>): String = AppJson.encodeToString(File.serializer(), File(FORMAT, 1, events, covers))

  class Restored(val events: List<Event>, val covers: Map<String, String>)

  /** Dosya geçersizse null. */
  fun read(text: String): Restored? {
    if (text.length > MAX) return null
    val f = runCatching { AppJson.decodeFromString(File.serializer(), text) }.getOrNull()?.takeIf { it.format == FORMAT && it.version == 1 } ?: return null
    return Restored(f.events.filter { CODE.matches(it.code) }, f.covers.filterKeys { CODE.matches(it) })
  }

  /** Aynı davet iki yerde varsa son değişeni kalır. */
  fun merge(a: List<Event>, b: List<Event>): List<Event> = (a + b).groupBy { it.code }.map { (_, v) -> v.maxBy { it.changedAt } }

  private val CODE = Regex("[A-Za-z0-9]{10}")
}
