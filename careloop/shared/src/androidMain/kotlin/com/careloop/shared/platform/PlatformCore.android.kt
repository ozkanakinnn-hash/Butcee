package com.careloop.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// Bu hedef yalnız testler içindir (Android uygulaması :app modülünü kullanır); bellek içi karşılıklar.
actual object LocalNotifications {
    val scheduled = linkedMapOf<String, Pair<Long, String>>()
    actual fun requestPermission(onResult: (Boolean) -> Unit) = onResult(true)
    actual fun checkAuthorized(onResult: (Boolean) -> Unit) = onResult(true)
    actual fun schedule(id: String, triggerEpochMs: Long, title: String, body: String, data: Map<String, String>) {
        scheduled[id] = triggerEpochMs to title
    }
    actual fun cancelWithPrefix(prefix: String) { scheduled.keys.removeAll { it.startsWith(prefix) } }
    actual fun cancelAll() = scheduled.clear()
}

actual class KeyValueStore actual constructor(name: String) {
    private val m = stores.getOrPut(name) { mutableMapOf() }
    actual fun getString(key: String): String? = m[key] as? String
    actual fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    actual fun getBoolean(key: String, default: Boolean): Boolean = m[key] as? Boolean ?: default
    actual fun putBoolean(key: String, value: Boolean) { m[key] = value }
    actual fun getLong(key: String, default: Long): Long = m[key] as? Long ?: default
    actual fun putLong(key: String, value: Long) { m[key] = value }
    actual fun remove(key: String) { m.remove(key) }
    actual fun clear() = m.clear()
    private companion object { val stores = mutableMapOf<String, MutableMap<String, Any>>() }
}

actual object SecureStore {
    private val m = mutableMapOf<String, String>()
    actual fun get(key: String): String? = m[key]
    actual fun put(key: String, value: String): Boolean { m[key] = value; return true }
    actual fun remove(key: String) { m.remove(key) }
}

actual object Connectivity {
    actual val online: StateFlow<Boolean> = MutableStateFlow(true)
    actual fun start() {}
}

actual object PlatformActions {
    actual fun dial(phone: String): Boolean = false
    actual fun shareText(text: String, title: String): Boolean = false
    actual fun openUrl(url: String): Boolean = false
    actual fun openAppSettings(): Boolean = false
    actual fun copyToClipboard(text: String) {}
}

@Composable
actual fun LocalFileImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {}

actual fun platformQrImage(content: String, sizePx: Int): androidx.compose.ui.graphics.ImageBitmap? = null
