@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package akin.tesrif.platform

import akin.tesrif.data.Files
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.useContents
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Contacts.CNContact
import platform.Contacts.CNContactPhoneNumbersKey
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNPhoneNumber
import platform.ContactsUI.CNContactPickerDelegateProtocol
import platform.ContactsUI.CNContactPickerViewController
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSLocale
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.preferredLanguages
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UIPasteboard
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

private object IosFiles : Files {
  private val dir = NSHomeDirectory() + "/Library/Application Support"
  init { NSFileManager.defaultManager.createDirectoryAtPath(dir, true, null, null) }
  override fun read(name: String): String? = NSString.stringWithContentsOfFile("$dir/$name", NSUTF8StringEncoding, null)
  override fun write(name: String, text: String) { NSString.create(string = text).writeToFile("$dir/$name", true, NSUTF8StringEncoding, null) }
  override fun delete(name: String) { NSFileManager.defaultManager.removeItemAtPath("$dir/$name", null) }
}

private fun ByteArray.data(): NSData = if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
private fun NSData.toBytes(): ByteArray = ByteArray(length.toInt()).also { out -> if (out.isNotEmpty()) out.usePinned { memcpy(it.addressOf(0), bytes, length) } }

object IosPlatform : Platform {
  override val files: Files = IosFiles
  override val appVersion = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""
  override val languageCode get() = (NSLocale.preferredLanguages.firstOrNull() as? String ?: "en").substringBefore('-')
  /** App Store kaydı açılınca Info.plist'teki AppStoreID doldurulur. */
  override val storeUrl: String get() = "https://apps.apple.com/app/id" + (NSBundle.mainBundle.objectForInfoDictionaryKey("AppStoreID") as? String).orEmpty()

  private val light = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
  override fun tick() = light.impactOccurred()

  override fun openUrl(url: String): Boolean {
    val u = NSURL.URLWithString(url) ?: return false
    UIApplication.sharedApplication.openURL(u, emptyMap<Any?, Any>(), null); return true
  }
  override fun copy(text: String) { UIPasteboard.generalPasteboard.string = text }

  fun topController(): UIViewController? {
    val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
    val window = scene?.windows?.firstOrNull { (it as? UIWindow)?.isKeyWindow() == true } as? UIWindow ?: scene?.windows?.firstOrNull() as? UIWindow
    var top = window?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
  }
  private fun show(c: UIViewController) { topController()?.presentViewController(c, true, null) }
  private fun share(items: List<Any>) = show(UIActivityViewController(items, null))

  override fun shareText(text: String) = share(listOf(text))
  override fun shareFile(name: String, mime: String, bytes: ByteArray, text: String) {
    val path = NSTemporaryDirectory() + name
    bytes.data().writeToFile(path, true)
    share(listOfNotNull(NSURL.fileURLWithPath(path), text.ifEmpty { null }))
  }
  override fun encode(image: ImageBitmap, jpeg: Boolean): ByteArray =
    Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(if (jpeg) EncodedImageFormat.JPEG else EncodedImageFormat.PNG, 93)?.bytes ?: ByteArray(0)
  override fun exportFile(name: String, mime: String, text: String) = shareFile(name, mime, text.encodeToByteArray(), "")

  private var delegate: NSObject? = null // delege zayıf tutulduğundan burada saklanır
  override fun importText(onText: (String?) -> Unit) {
    val d = DocDelegate(onText).also { delegate = it }
    show(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON), asCopy = true).also { it.delegate = d })
  }
  override fun pickPhoto(onPhoto: (ByteArray?) -> Unit) {
    val d = PhotoDelegate(onPhoto).also { delegate = it }
    show(PHPickerViewController(PHPickerConfiguration().also { it.filter = PHPickerFilter.imagesFilter; it.selectionLimit = 1 }).also { it.delegate = d })
  }
  override fun pickContacts(onContacts: (List<Pair<String, String>>) -> Unit) {
    val d = ContactDelegate(onContacts).also { delegate = it }
    show(CNContactPickerViewController().also { it.delegate = d; it.displayedPropertyKeys = listOf(CNContactPhoneNumbersKey) })
  }
}

private class DocDelegate(private val done: (String?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
  override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
    val path = (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.path ?: return
    done(NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null))
  }
}
/** Seçici ayrı süreçte çalışır; fotoğraf ve rehber izni gerekmez. */
private class PhotoDelegate(private val done: (ByteArray?) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
  override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
    picker.dismissViewControllerAnimated(true, null)
    val item = (didFinishPicking.firstOrNull() as? PHPickerResult)?.itemProvider ?: return
    item.loadDataRepresentationForTypeIdentifier(UTTypeImage.identifier) { data, _ ->
      val out = data?.let { UIImage.imageWithData(it) }?.let(::jpeg)
      dispatch_async(dispatch_get_main_queue()) { done(out) }
    }
  }
}
private fun jpeg(src: UIImage): ByteArray? {
  val (w, h) = src.size.useContents { width * src.scale to height * src.scale }
  val k = minOf(1.0, 1400.0 / maxOf(w, h))
  val format = UIGraphicsImageRendererFormat().also { it.scale = 1.0; it.opaque = true }
  // drawInRect fotoğrafın yönünü de uygular
  val img = UIGraphicsImageRenderer(size = CGSizeMake(w * k, h * k), format = format).imageWithActions { src.drawInRect(CGRectMake(0.0, 0.0, w * k, h * k)) }
  for (q in listOf(.86, .74, .6, .45, .3)) UIImageJPEGRepresentation(img, q)?.let { if (it.length.toInt() <= 440_000) return it.toBytes() }
  return null
}
private class ContactDelegate(private val done: (List<Pair<String, String>>) -> Unit) : NSObject(), CNContactPickerDelegateProtocol {
  override fun contactPicker(picker: CNContactPickerViewController, didSelectContacts: List<*>) {
    done(didSelectContacts.mapNotNull { x ->
      val c = x as? CNContact ?: return@mapNotNull null
      val name = listOf(c.givenName, c.familyName).filter { it.isNotBlank() }.joinToString(" ").ifEmpty { c.organizationName }
      if (name.isBlank()) null else name to ((c.phoneNumbers.firstOrNull() as? CNLabeledValue)?.value as? CNPhoneNumber)?.stringValue.orEmpty()
    })
  }
}

/** Durum çubuğu ve sistem pencereleri uygulamanın seçili temasını izler. */
@Composable
actual fun SystemBars(dark: Boolean) {
  val style = if (dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
  IosPlatform.topController()?.view?.window?.let { if (it.overrideUserInterfaceStyle != style) it.overrideUserInterfaceStyle = style }
}
