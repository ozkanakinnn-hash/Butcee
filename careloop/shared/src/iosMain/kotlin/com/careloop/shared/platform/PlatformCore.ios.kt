@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.careloop.shared.platform

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.cinterop.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import platform.CoreFoundation.*
import platform.Foundation.*
import platform.Network.*
import platform.Security.*
import platform.UIKit.*
import platform.UserNotifications.*
import platform.CoreImage.filterWithName
import platform.CoreImage.createCGImage
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

actual object LocalNotifications {
    // Paket kimliği olmayan süreçte (birim testi) bildirim merkezi açılamaz ve süreci sonlandırır
    private val center: UNUserNotificationCenter?
        get() = if (platform.Foundation.NSBundle.mainBundle.bundleIdentifier == null) null
        else UNUserNotificationCenter.currentNotificationCenter()

    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        val c = center ?: return onResult(false)
        c.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge) { granted, _ ->
            dispatch_async(dispatch_get_main_queue()) { onResult(granted) }
        }
    }

    actual fun checkAuthorized(onResult: (Boolean) -> Unit) {
        val c = center ?: return onResult(false)
        c.getNotificationSettingsWithCompletionHandler { s ->
            val ok = s?.authorizationStatus == UNAuthorizationStatusAuthorized || s?.authorizationStatus == UNAuthorizationStatusProvisional
            dispatch_async(dispatch_get_main_queue()) { onResult(ok) }
        }
    }

    actual fun schedule(id: String, triggerEpochMs: Long, title: String, body: String, data: Map<String, String>) {
        val seconds = (triggerEpochMs - NSDate().timeIntervalSince1970.times(1000).toLong()) / 1000.0
        if (seconds < 1.0) return
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
            setSound(UNNotificationSound.defaultSound)
            setUserInfo(data.mapKeys { it.key as Any? }.mapValues { it.value as Any? })
            setThreadIdentifier(id.substringBefore('_'))
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds, repeats = false)
        center?.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), null)
    }

    actual fun cancelWithPrefix(prefix: String) {
        val c = center ?: return
        c.getPendingNotificationRequestsWithCompletionHandler { list ->
            val ids = list.orEmpty().mapNotNull { (it as? UNNotificationRequest)?.identifier }.filter { it.startsWith(prefix) }
            if (ids.isNotEmpty()) c.removePendingNotificationRequestsWithIdentifiers(ids)
        }
        c.getDeliveredNotificationsWithCompletionHandler { list ->
            val ids = list.orEmpty().mapNotNull { (it as? UNNotification)?.request?.identifier }.filter { it.startsWith(prefix) }
            if (ids.isNotEmpty()) c.removeDeliveredNotificationsWithIdentifiers(ids)
        }
    }

    actual fun cancelAll() {
        center?.removeAllPendingNotificationRequests()
        center?.removeAllDeliveredNotifications()
    }
}

actual class KeyValueStore actual constructor(name: String) {
    private val d = NSUserDefaults(suiteName = "careloop.$name")
    actual fun getString(key: String): String? = d.stringForKey(key)
    actual fun putString(key: String, value: String?) { if (value == null) d.removeObjectForKey(key) else d.setObject(value, key) }
    actual fun getBoolean(key: String, default: Boolean): Boolean = if (d.objectForKey(key) == null) default else d.boolForKey(key)
    actual fun putBoolean(key: String, value: Boolean) = d.setBool(value, key)
    actual fun getLong(key: String, default: Long): Long = if (d.objectForKey(key) == null) default else d.integerForKey(key)
    actual fun putLong(key: String, value: Long) = d.setInteger(value, key)
    actual fun remove(key: String) = d.removeObjectForKey(key)
    actual fun clear() { d.dictionaryRepresentation().keys.forEach { k -> (k as? String)?.let { d.removeObjectForKey(it) } } }
}

actual object SecureStore {
    private const val SERVICE = "com.ozkanakin.careloop.secure"

    private fun cfString(v: String): CFTypeRef? = CFBridgingRetain(NSString.create(string = v))

    /** Anahtar Zinciri sorgusu; dönen sözlük ve içindeki CF nesneleri çağıran tarafından serbest bırakılır. */
    private fun query(key: String, extra: Map<CFStringRef?, CFTypeRef?> = emptyMap()): Pair<CFMutableDictionaryRef?, List<CFTypeRef?>> {
        val dict = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        val owned = mutableListOf<CFTypeRef?>()
        fun put(k: CFStringRef?, v: CFTypeRef?) { CFDictionaryAddValue(dict, k, v) }
        put(kSecClass, kSecClassGenericPassword)
        cfString(SERVICE).also { owned += it; put(kSecAttrService, it) }
        cfString(key).also { owned += it; put(kSecAttrAccount, it) }
        extra.forEach { (k, v) -> put(k, v) }
        return dict to owned
    }

    private fun release(q: Pair<CFMutableDictionaryRef?, List<CFTypeRef?>>) {
        q.second.forEach { it?.let(::CFRelease) }
        q.first?.let(::CFRelease)
    }

    actual fun get(key: String): String? = memScoped {
        val q = query(key, mapOf(kSecReturnData to kCFBooleanTrue, kSecMatchLimit to kSecMatchLimitOne))
        val out = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(q.first, out.ptr)
        release(q)
        if (status != errSecSuccess) return null
        val data = CFBridgingRelease(out.value) as? NSData ?: return null
        NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
    }

    actual fun put(key: String, value: String): Boolean {
        remove(key)
        val bytes = NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding) ?: return false
        val cfData = CFBridgingRetain(bytes)
        val q = query(key, mapOf(kSecValueData to cfData, kSecAttrAccessible to kSecAttrAccessibleWhenUnlockedThisDeviceOnly))
        val status = SecItemAdd(q.first, null)
        release(q)
        cfData?.let(::CFRelease)
        return status == errSecSuccess
    }

    actual fun remove(key: String) {
        val q = query(key)
        SecItemDelete(q.first)
        release(q)
    }
}

actual object Connectivity {
    private val _online = MutableStateFlow(true)
    actual val online: StateFlow<Boolean> = _online
    private var started = false

    actual fun start() {
        if (started) return
        started = true
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            _online.value = nw_path_get_status(path) == nw_path_status_satisfied
        }
        nw_path_monitor_set_queue(monitor, dispatch_queue_create("careloop.net", null))
        nw_path_monitor_start(monitor)
    }
}

actual object PlatformActions {
    private fun open(url: String): Boolean {
        val u = NSURL.URLWithString(url) ?: return false
        if (!UIApplication.sharedApplication.canOpenURL(u)) return false
        UIApplication.sharedApplication.openURL(u, emptyMap<Any?, Any?>(), null)
        return true
    }

    actual fun dial(phone: String): Boolean = open("tel:" + phone.filter { it.isDigit() || it == '+' })

    actual fun shareText(text: String, title: String): Boolean {
        val root = topController() ?: return false
        val vc = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        vc.popoverPresentationController?.sourceView = root.view
        root.presentViewController(vc, animated = true, completion = null)
        return true
    }

    actual fun openUrl(url: String): Boolean = if (url.startsWith("https://") || url.startsWith("tel:")) open(url) else false

    actual fun openAppSettings(): Boolean = open(UIApplicationOpenSettingsURLString)

    actual fun copyToClipboard(text: String) { UIPasteboard.generalPasteboard.string = text }

    fun topController(): UIViewController? {
        val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
        var vc = scene?.keyWindow?.rootViewController ?: return null
        while (vc.presentedViewController != null) vc = vc.presentedViewController!!
        return vc
    }
}

@Composable
actual fun LocalFileImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    val bitmap = remember(path) {
        runCatching {
            val clean = path.removePrefix("file://")
            val data = NSData.dataWithContentsOfFile(clean) ?: return@runCatching null
            val bytes = ByteArray(data.length.toInt())
            if (bytes.isNotEmpty()) bytes.usePinned { platform.posix.memcpy(it.addressOf(0), data.bytes, data.length) }
            org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) Image(bitmap = bitmap, contentDescription = contentDescription, modifier = modifier, contentScale = contentScale)
}

actual fun platformQrImage(content: String, sizePx: Int): androidx.compose.ui.graphics.ImageBitmap? {
    val data = NSString.create(string = content).dataUsingEncoding(NSUTF8StringEncoding) ?: return null
    val filter = platform.CoreImage.CIFilter.filterWithName("CIQRCodeGenerator") ?: return null
    filter.setValue(data, forKey = "inputMessage")
    filter.setValue("M", forKey = "inputCorrectionLevel")
    val output = filter.outputImage ?: return null
    val extent = platform.CoreGraphics.CGRectGetWidth(output.extent)
    val scale = (sizePx / extent).coerceAtLeast(1.0)
    val scaled = output.imageByApplyingTransform(platform.CoreGraphics.CGAffineTransformMakeScale(scale, scale))
    val ctx = platform.CoreImage.CIContext.contextWithOptions(null)
    val cg = ctx.createCGImage(scaled, fromRect = scaled.extent) ?: return null
    val png = UIImagePNGRepresentation(UIImage.imageWithCGImage(cg)) ?: return null
    platform.CoreGraphics.CGImageRelease(cg)
    val bytes = ByteArray(png.length.toInt())
    bytes.usePinned { platform.posix.memcpy(it.addressOf(0), png.bytes, png.length) }
    return org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}
