// PORT-MANUAL: QR iOS CoreImage ile; zxing yok.
package com.careloop.shared.family

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Aile daveti bağlantısı ve QR içeriği. Yalnız tek kullanımlık, süreli, tahmin edilemez davet kodunu taşır;
 * hasta adı, e-posta veya sağlık verisi asla eklenmez. Kodun geçerliliği (süre, iptal, tek kullanım)
 * sunucuda Firestore kurallarıyla doğrulanır.
 */
object InviteLinks {
    private const val SCHEME = "careloop"
    private const val HOST = "invite"
    private val CODE_REGEX = Regex("^[A-Z0-9_\\-]{8,32}$")

    fun buildLink(code: String): String = "$SCHEME://$HOST?code=${percentEncode(code.trim().uppercase())}"

    /** Bağlantı, QR içeriği ya da çıplak koddan geçerli biçimli kodu çıkarır; değilse null. */
    fun parseCode(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 200) return null
        val candidate = if (text.startsWith("$SCHEME://", ignoreCase = true)) {
            val afterHost = text.substringAfter("://")
            if (!afterHost.startsWith("$HOST?", ignoreCase = true) && !afterHost.startsWith("$HOST/?", ignoreCase = true)) return null
            afterHost.substringAfter('?').split('&')
                .firstOrNull { it.startsWith("code=", ignoreCase = true) }
                ?.substringAfter('=')
                ?.let { percentDecode(it) }
                .orEmpty()
        } else text
        val code = candidate.trim().uppercase()
        return code.takeIf { CODE_REGEX.matches(it) }
    }

    fun encodeQr(content: String, sizePx: Int = 512): androidx.compose.ui.graphics.ImageBitmap? =
        runCatching { com.careloop.shared.platform.platformQrImage(content, sizePx) }.getOrNull()
}

/** Bağlantıyla açılan davet kodu; Aile ekranı alır ve kabul penceresini önceden doldurur. */
object PendingInvite {
    private val _code = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = _code
    fun offer(raw: String?) { InviteLinks.parseCode(raw)?.let { _code.value = it } }
    fun consume() { _code.value = null }
}

/** QR her zaman siyah-beyaz çizilir (koyu temada da okunabilir). */
@Composable
fun InviteQrImage(content: String, description: String, size: Dp = 200.dp) {
    val bitmap = remember(content) { InviteLinks.encodeQr(content) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(size).semantics { contentDescription = description }
        )
    }
}

private fun percentEncode(v: String): String = buildString {
    v.encodeToByteArray().forEach { b ->
        val c = b.toInt().toChar()
        if (c.isLetterOrDigit() && b >= 0 || c in "-_.~") append(c) else append('%' + (b.toInt() and 0xff).toString(16).uppercase().padStart(2, '0'))
    }
}

private fun percentDecode(v: String): String {
    val out = ArrayList<Byte>()
    var i = 0
    while (i < v.length) {
        val c = v[i]
        if (c == '%' && i + 2 < v.length + 0 && i + 2 <= v.length - 1) {
            val n = v.substring(i + 1, i + 3).toIntOrNull(16)
            if (n != null) { out.add(n.toByte()); i += 3; continue }
        }
        if (c == '+') out.add(' '.code.toByte()) else c.toString().encodeToByteArray().forEach { out.add(it) }
        i++
    }
    return out.toByteArray().decodeToString()
}
