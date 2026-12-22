package akin.tesrif.platform

import akin.tesrif.data.Files
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** İşletim sistemine özgü işler. Android ve iOS ayrı ayrı uygular; testlerde sahtesi kullanılır. */
interface Platform {
  val files: Files
  val appVersion: String
  val languageCode: String
  val storeUrl: String
  fun tick()
  /** Açılamazsa false. */
  fun openUrl(url: String): Boolean
  fun copy(text: String)
  fun shareText(text: String)
  fun shareFile(name: String, mime: String, bytes: ByteArray, text: String = "")
  fun encode(image: ImageBitmap, jpeg: Boolean): ByteArray
  fun exportFile(name: String, mime: String, text: String)
  /** Kullanıcı vazgeçerse geri çağrı yapılmaz; dosya okunamazsa null gelir. */
  fun importText(onText: (String?) -> Unit)
  /** Seçilen fotoğraf: yönü düzeltilmiş, en uzun kenarı 1400 pikseli ve 440 KB'ı aşmayan JPEG. Okunamazsa null. */
  fun pickPhoto(onPhoto: (ByteArray?) -> Unit)
  /** Rehberden yalnızca kullanıcının seçtiği kişiler (ad, telefon); rehber izni istenmez. */
  fun pickContacts(onContacts: (List<Pair<String, String>>) -> Unit)
}

/** Durum çubuğu simgelerini temaya uydurur. */
@Composable expect fun SystemBars(dark: Boolean)
