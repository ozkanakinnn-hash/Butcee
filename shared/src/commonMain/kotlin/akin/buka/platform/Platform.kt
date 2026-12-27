package akin.buka.platform

enum class Sfx(val file: String) { TAP("dokun"), BOING("boing"), LINE("cizgi"), REGION("bolge"), WIN("bitti"), PEN("kalem"), MARKER("boya") }

/** İşletim sistemine özgü işler. Testlerde sahtesi kullanılır. Ağ erişimi bilerek yoktur. */
interface Platform {
  /** Türkçe cihazda "tr", geri kalan her yerde "en". */
  val language: String
  val reduceMotion: Boolean
  /** Satın alma yoksa null (ör. mağazası henüz bağlanmamış sürüm). */
  val shop: Shop? get() = null
  fun read(name: String): String?
  fun write(name: String, text: String)
  fun loadSound(sfx: Sfx, wav: ByteArray)
  fun play(sfx: Sfx)
  /** Kalem ([Sfx.PEN]) ve boya ([Sfx.MARKER]) sesi: parmak hareket ettikçe döner. Düzeyi dosyanın içindedir (tools/sesler.py). */
  fun loop(sfx: Sfx, on: Boolean)
  fun stopAll()
  /** Web sayfasını tarayıcıda açar. Yalnızca ebeveyn kapısının arkasından çağrılır (App Store 1.3). */
  fun openUrl(url: String)
}
