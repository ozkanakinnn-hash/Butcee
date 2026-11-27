package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.DavetimEvent
import com.example.data.model.MemoryItem
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.EditorialCoralAccent
import com.example.util.QrAndMediaUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun memoryTimestampMillis(item: MemoryItem): Long =
    item.createdAt?.toDate()?.time ?: item.updatedAt?.toDate()?.time ?: 0L

internal fun formatMemoryTimeOnly(item: MemoryItem): String {
    val ms = memoryTimestampMillis(item)
    if (ms <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date(ms))
}

internal fun formatMemoryDateTime(item: MemoryItem): String {
    val ms = memoryTimestampMillis(item)
    if (ms <= 0L) return "Az önce"
    return SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("tr", "TR")).format(Date(ms))
}

@Composable
internal fun GalleryLightboxDialog(
    initialItem: MemoryItem,
    activeGallery: List<MemoryItem>,
    event: DavetimEvent?,
    onDismiss: () -> Unit,
    onToggleApproval: (String, String, Boolean) -> Unit,
    onDeleteMemory: (String, String) -> Unit
) {
    val context = LocalContext.current
    var currentIndex by remember(initialItem.id, activeGallery) {
        mutableIntStateOf(activeGallery.indexOfFirst { it.id == initialItem.id }.coerceAtLeast(0))
    }
    val item = activeGallery.getOrNull(currentIndex) ?: initialItem

    var targetScale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lightboxScale"
    )
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val updatedScale = (targetScale * zoomChange).coerceIn(1f, 4f)
        targetScale = updatedScale
        offset = if (updatedScale > 1.05f) {
            Offset(
                x = (offset.x + panChange.x).coerceIn(-600f, 600f),
                y = (offset.y + panChange.y).coerceIn(-600f, 600f)
            )
        } else {
            Offset.Zero
        }
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.86f),
            exit = fadeOut() + scaleOut(targetScale = 0.86f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("gallery_lightbox_dialog")
            ) {
                if (item.mediaType == "VIDEO") {
                    var videoAspectRatio by remember(item.id) { mutableFloatStateOf(16f / 9f) }
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
                        val videoModifier = if (videoAspectRatio >= containerAspect) {
                            Modifier.fillMaxWidth().aspectRatio(videoAspectRatio)
                        } else {
                            Modifier.fillMaxSize().aspectRatio(videoAspectRatio, matchHeightConstraintsFirst = true)
                        }
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    tag = item.localFileUri
                                    setVideoURI(Uri.parse(item.localFileUri))
                                    setOnPreparedListener { mp ->
                                        val w = mp.videoWidth
                                        val h = mp.videoHeight
                                        if (w > 0 && h > 0) {
                                            videoAspectRatio = (w.toFloat() / h.toFloat()).coerceIn(0.4f, 2.5f)
                                        }
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            update = { videoView ->
                                if (videoView.tag != item.localFileUri) {
                                    videoView.tag = item.localFileUri
                                    videoView.setVideoURI(Uri.parse(item.localFileUri))
                                    videoView.start()
                                }
                            },
                            modifier = videoModifier
                        )
                    }
                } else {
                    SubcomposeAsyncImage(
                        model = item.localFileUri,
                        contentDescription = item.fileName,
                        contentScale = ContentScale.Fit,
                        loading = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = EditorialCoralAccent)
                            }
                        },
                        error = {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BrokenImage,
                                    contentDescription = "Medya yüklenemedi",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Medya yüklenemedi", color = Color.White.copy(alpha = 0.8f))
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(item.id) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (targetScale > 1.2f) {
                                            targetScale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            targetScale = 2.5f
                                        }
                                    }
                                )
                            }
                            .graphicsLayer(
                                scaleX = animatedScale,
                                scaleY = animatedScale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                            .transformable(transformState)
                    )
                }

                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("lightbox_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color.White)
                        }
                        Column {
                            Text(
                                text = "${currentIndex + 1} / ${activeGallery.size.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = formatMemoryDateTime(item),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE8C67D)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (event != null) {
                            IconButton(
                                onClick = {
                                    onToggleApproval(event.id, item.id, !item.organizerApproved)
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Verified,
                                    contentDescription = if (item.organizerApproved) "Onayı Kaldır" else "Onayla",
                                    tint = if (item.organizerApproved) Color(0xFF81C784) else Color(0xFFFFD54F)
                                )
                            }
                        }
                        if (item.mediaType != "VIDEO") {
                            IconButton(
                                onClick = {
                                    if (targetScale > 1.2f) {
                                        targetScale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        targetScale = 2.5f
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Yakınlaştır", tint = Color.White)
                            }
                        }
                        IconButton(onClick = {
                            if (event != null) {
                                QrAndMediaUtils.createAndShareZip(context, event, listOf(item))
                            }
                        }) {
                            Icon(Icons.Filled.Download, contentDescription = "İndir", tint = Color.White)
                        }
                        IconButton(onClick = {
                            if (event != null) {
                                onDeleteMemory(event.id, item.id)
                                onDismiss()
                            }
                        }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = Color(0xFFFF8A80))
                        }
                    }
                }

                // Navigation arrows
                if (activeGallery.size > 1) {
                    if (currentIndex > 0) {
                        IconButton(
                            onClick = { currentIndex-- },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("lightbox_prev_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Önceki Anı",
                                tint = Color.White
                            )
                        }
                    }
                    if (currentIndex < activeGallery.lastIndex) {
                        IconButton(
                            onClick = { currentIndex++ },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("lightbox_next_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Sonraki Anı",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Bottom metadata overlay
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.guestName?.takeIf { it.isNotBlank() } ?: "Misafir Anısı",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Surface(
                                color = if (item.organizerApproved) SageSuccess.copy(alpha = 0.28f) else EditorialCoralAccent.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (item.organizerApproved) Color(0xFF81C784) else Color(0xFFFFD54F),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (item.organizerApproved) "Onaylı" else "Onay Bekliyor",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (!item.guestMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.guestMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE0D6CA)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "AI Kategori: ${item.aiCategory}" +
                                (if (item.bestShotFlag) " • ⭐ En İyi Kare" else "") +
                                (if (item.blurryFlag) " • Bulanık Uyarı" else ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFE8C67D)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MemorySlideshowDialog(
    event: DavetimEvent,
    photos: List<MemoryItem>,
    onDismiss: () -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var secondsPerSlide by remember { mutableIntStateOf(3) }

    LaunchedEffect(isPlaying, secondsPerSlide, photos.size) {
        if (isPlaying && photos.isNotEmpty()) {
            while (true) {
                delay(secondsPerSlide * 1000L)
                currentIndex = (currentIndex + 1) % photos.size
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1A120E))
        ) {
            if (photos.isEmpty()) {
                Text(
                    "Slayt gösterisi için albümde en az 1 fotoğraf bulunmalıdır.",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center
                )
            } else {
                val safeItem = photos[currentIndex % photos.size]
                AnimatedContent(
                    targetState = safeItem,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "slideshow"
                ) { item ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        SubcomposeAsyncImage(
                            model = item.localFileUri,
                            contentDescription = item.fileName,
                            contentScale = ContentScale.Fit,
                            loading = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = EditorialCoralAccent)
                                }
                            },
                            error = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.BrokenImage,
                                        contentDescription = "Medya yüklenemedi",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${event.hostNames} • ${currentIndex + 1}/${photos.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE8C67D)
                                )
                                if (!item.guestName.isNullOrBlank()) {
                                    Text(
                                        text = "Paylaşan: ${item.guestName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { isPlaying = !isPlaying },
                                        colors = ButtonDefaults.buttonColors(containerColor = EditorialCoralAccent)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isPlaying) "Duraklat" else "Oynat")
                                    }
                                    listOf(2, 3, 5).forEach { sec ->
                                        FilterChip(
                                            selected = secondsPerSlide == sec,
                                            onClick = { secondsPerSlide = sec },
                                            label = { Text("${sec}sn") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color.White)
            }
        }
    }
}
