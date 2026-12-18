package com.careloop.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Android Context yerine geçen işaretçi: ortak kodda yalnızca imzaları korumak için taşınır. */
open class Context

val LocalContext = staticCompositionLocalOf { Context() }

/** Yerel bildirimler (iOS: UNUserNotificationCenter). Kimlikler önekle gruplanır (ör. "med_<id>_"). */
expect object LocalNotifications {
    fun requestPermission(onResult: (Boolean) -> Unit)
    fun checkAuthorized(onResult: (Boolean) -> Unit)
    fun schedule(id: String, triggerEpochMs: Long, title: String, body: String, data: Map<String, String>)
    fun cancelWithPrefix(prefix: String)
    fun cancelAll()
}

/** Basit anahtar-değer deposu (iOS: NSUserDefaults). Hassas veri için SecureStore kullanılır. */
expect class KeyValueStore(name: String) {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getLong(key: String, default: Long): Long
    fun putLong(key: String, value: Long)
    fun remove(key: String)
    fun clear()
}

/** Cihazda şifreli saklama (iOS: Anahtar Zinciri, yalnız bu cihaz). */
expect object SecureStore {
    fun get(key: String): String?
    fun put(key: String, value: String): Boolean
    fun remove(key: String)
}

/** Ağ bağlantısı (iOS: NWPathMonitor). */
expect object Connectivity {
    val online: StateFlow<Boolean>
    fun start()
}

/** Sistem eylemleri. Başarısızsa false döner. */
expect object PlatformActions {
    fun dial(phone: String): Boolean
    fun shareText(text: String, title: String): Boolean
    fun openUrl(url: String): Boolean
    fun openAppSettings(): Boolean
    fun copyToClipboard(text: String)
}

/** Yerel dosyadan (uygulama klasörü) resim gösterir. */
@Composable
expect fun LocalFileImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale)

/** Swift tarafında yazılan yerel ekranlar ve SDK'lar için köprü (iOS uygulaması açılışta kaydeder). */
interface HostBridge {
    /** Fotoğraf seçer, uygulama klasörüne kopyalar ve dosya yolunu döner (iptalde null). */
    fun pickImage(onResult: (String?) -> Unit)
    /** Kamerayla barkod/QR okur: (ham değer, biçim) ya da (null, hata). */
    fun scanBarcode(onResult: (String?, String?) -> Unit)
    /** Google ile giriş: (idToken, accessToken, hata). */
    fun googleSignIn(onResult: (String?, String?, String?) -> Unit)
    fun googleSignOut()
    /** Apple ile giriş: (idToken, ham nonce, ad soyad, hata). */
    fun appleSignIn(onResult: (String?, String?, String?, String?) -> Unit)
    /** FCM kaydı jetonu (APNs eşlemesi Swift'te). */
    fun fcmToken(onResult: (String?) -> Unit)
    fun deleteFcmToken()
    /** HTML raporu PDF'e çevirip uygulamanın geçici klasörüne yazar; dosya yolunu döner. */
    fun renderPdf(html: String, fileName: String, onResult: (String?) -> Unit)
    /** Dosyayı paylaşım sayfasıyla paylaşır (kullanıcı isteğiyle). */
    fun shareFile(path: String, title: String, onResult: (Boolean) -> Unit)
    /** Firebase AI Logic (Gemini) ile yanıt üretir: roller "user"/"model". (metin, hata kodu) */
    fun aiGenerate(model: String, systemInstruction: String, roles: List<String>, texts: List<String>, onResult: (String?, String?) -> Unit)
    /** StoreKit ürünleri: her satır "id␟ad␟fiyat␟month|year␟denemeGünü" (␟ = U+001F). */
    fun storeProducts(ids: List<String>, onResult: (List<String>) -> Unit)
    /** Satın alma: (imzalı işlem JWS, hata: "cancelled" | "pending" | ileti). */
    fun storePurchase(productId: String, onResult: (String?, String?) -> Unit)
    /** Geçerli abonelikler: her satır "ürünId␟JWS". */
    fun storeEntitlements(onResult: (List<String>) -> Unit)
    /** App Store ile eşitle (Satın Alımları Geri Yükle). */
    fun storeSync(onResult: (Boolean) -> Unit)
}

object Host {
    var bridge: HostBridge? = null
    private val _pendingDeepLink = MutableStateFlow<String?>(null)
    val pendingDeepLink: StateFlow<String?> = _pendingDeepLink
    /** iOS: bildirim dokunuşu ya da davet bağlantısı. */
    fun offerDeepLink(url: String?) { _pendingDeepLink.value = url }
    fun consumeDeepLink() { _pendingDeepLink.value = null }
}

suspend fun HostBridge.pickImageAwait(): String? = suspendCancellableCoroutine { c -> pickImage { c.resume(it) } }
suspend fun HostBridge.renderPdfAwait(html: String, fileName: String): String? =
    suspendCancellableCoroutine { c -> renderPdf(html, fileName) { c.resume(it) } }
suspend fun HostBridge.shareFileAwait(path: String, title: String): Boolean =
    suspendCancellableCoroutine { c -> shareFile(path, title) { c.resume(it) } }

/** Siyah-beyaz QR resmi (iOS: CoreImage CIQRCodeGenerator, hata düzeltme M). */
expect fun platformQrImage(content: String, sizePx: Int): androidx.compose.ui.graphics.ImageBitmap?
