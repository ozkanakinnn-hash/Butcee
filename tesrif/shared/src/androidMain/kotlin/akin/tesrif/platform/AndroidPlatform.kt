package akin.tesrif.platform

import akin.tesrif.data.Backup
import akin.tesrif.data.Files
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.ContactsContract
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalView
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

class AndroidFiles(context: Context) : Files {
  private val dir = context.filesDir
  override fun read(name: String): String? = runCatching { File(dir, name).takeIf { it.exists() }?.readText() }.getOrNull()
  override fun write(name: String, text: String) {
    val tmp = File(dir, "$name.tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(File(dir, name))) { File(dir, name).writeText(text); tmp.delete() }
  }
  override fun delete(name: String) { File(dir, name).delete() }
}

/** Ekran döndüğünde Activity değişir; [attach] yenisini bağlar. */
class AndroidPlatform(private val context: Context, override val appVersion: String) : Platform {
  private var activity: Activity? = null
  private var create: ((String, String) -> Unit)? = null
  private var open: (() -> Unit)? = null
  private var photo: (() -> Unit)? = null
  private var contacts: (() -> Unit)? = null
  private var pendingText: String? = null
  private var onText: ((String?) -> Unit)? = null
  private var onPhoto: ((ByteArray?) -> Unit)? = null
  private var onContacts: ((List<Pair<String, String>>) -> Unit)? = null

  override val files: Files = AndroidFiles(context)
  override val languageCode: String get() = Locale.getDefault().language
  override val storeUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"

  fun attach(a: ComponentActivity) {
    activity = a
    val out = a.registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      val text = pendingText; pendingText = null
      if (uri != null && text != null) runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } }
    }
    val doc = a.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> val done = onText; onText = null; if (uri != null) done?.invoke(bytes(uri, Backup.MAX)?.toString(Charsets.UTF_8)) }
    val pic = a.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> val done = onPhoto; onPhoto = null; if (uri != null) done?.invoke(runCatching { jpeg(uri) }.getOrNull()) }
    val who = a.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> val done = onContacts; onContacts = null; r.data?.data?.let(::contact)?.let { done?.invoke(listOf(it)) } }
    create = { name, _ -> runCatching { out.launch(name) } }
    open = { runCatching { doc.launch(arrayOf("application/json", "text/*", "application/octet-stream")) } }
    photo = { runCatching { pic.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    contacts = { runCatching { who.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } }
  }
  fun detach(a: Activity) { if (activity === a) { activity = null; create = null; open = null; photo = null; contacts = null } }

  private fun bytes(uri: Uri, max: Int): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
      val out = ByteArrayOutputStream(); val buf = ByteArray(16384)
      while (true) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > max) return null }
      out.toByteArray()
    }
  }.getOrNull()

  /** Seçilen satırı okumak için geçici izin yeterlidir; rehber izni istenmez. */
  private fun contact(uri: Uri): Pair<String, String>? = runCatching {
    context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { if (it.moveToFirst()) it.getString(0).orEmpty() to it.getString(1).orEmpty() else null }
  }.getOrNull()

  private fun jpeg(uri: Uri): ByteArray? {
    val raw = bytes(uri, 60_000_000) ?: return null
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(raw, 0, raw.size, o)
    if (o.outWidth <= 0) return null
    val full = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = generateSequence(1) { it * 2 }.first { maxOf(o.outWidth, o.outHeight) / (it * 2) < MAX_EDGE } }) ?: return null
    val turn = when (ExifInterface(raw.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
    val k = minOf(1f, MAX_EDGE / maxOf(full.width, full.height).toFloat())
    val img = Bitmap.createBitmap(full, 0, 0, full.width, full.height, Matrix().apply { postScale(k, k); postRotate(turn) }, true)
    for (q in intArrayOf(86, 78, 68, 56, 44, 30)) { val b = ByteArrayOutputStream().also { img.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray(); if (b.size <= MAX_PHOTO) return b }
    return null
  }

  override fun tick() { activity?.window?.decorView?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }
  private fun launch(i: Intent): Boolean = try { activity?.startActivity(i) != null } catch (_: ActivityNotFoundException) { false }
  override fun openUrl(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
  override fun copy(text: String) { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Teşrif", text)) }
  override fun shareText(text: String) { launch(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }

  override fun shareFile(name: String, mime: String, bytes: ByteArray, text: String) {
    runCatching {
      val f = File(File(context.cacheDir, "shared").apply { mkdirs() }, name); f.writeBytes(bytes)
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
      val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      if (text.isNotEmpty()) send.putExtra(Intent.EXTRA_TEXT, text)
      send.clipData = ClipData.newRawUri(null, uri)
      launch(Intent.createChooser(send, null))
    }
  }
  override fun encode(image: ImageBitmap, jpeg: Boolean): ByteArray {
    val src = image.asAndroidBitmap().let { if (android.os.Build.VERSION.SDK_INT >= 26 && it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
    return ByteArrayOutputStream().also { src.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 93, it) }.toByteArray()
  }

  override fun exportFile(name: String, mime: String, text: String) { pendingText = text; create?.invoke(name, mime) }
  override fun importText(onText: (String?) -> Unit) { this.onText = onText; open?.invoke() }
  override fun pickPhoto(onPhoto: (ByteArray?) -> Unit) { this.onPhoto = onPhoto; photo?.invoke() }
  override fun pickContacts(onContacts: (List<Pair<String, String>>) -> Unit) { this.onContacts = onContacts; contacts?.invoke() }

  private companion object { const val MAX_EDGE = 1400; const val MAX_PHOTO = 440_000 }
}

@Composable
actual fun SystemBars(dark: Boolean) {
  val view = LocalView.current
  SideEffect {
    val window = (view.context as? Activity)?.window ?: return@SideEffect
    WindowCompat.getInsetsController(window, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
  }
}
