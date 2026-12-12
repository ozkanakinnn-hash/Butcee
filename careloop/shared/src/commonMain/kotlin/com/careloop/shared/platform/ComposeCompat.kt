package com.careloop.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/** iOS'ta sistem geri tuşu yoktur; geri dönüş ekrandaki geri düğmeleriyle yapılır. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {}

/** Coil AsyncImage yerine: yalnız uygulama klasöründeki yerel dosyalar gösterilir (ağdan resim yüklenmez). */
@Composable
fun AsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val path = model?.toString().orEmpty()
    if (path.isNotBlank() && !path.startsWith("http")) LocalFileImage(path, contentDescription, modifier, contentScale)
}

/** Android Toast yerine basit geri bildirim: iOS'ta paylaşılan anlık mesaj akışına yazar. */
object Toast {
    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1
    fun makeText(context: Context, text: String, duration: Int): Shown { UserMessages.post(text); return Shown }
    object Shown { fun show() {} }
}

object UserMessages {
    val messages = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    fun post(text: String) { messages.tryEmit(text) }
}
