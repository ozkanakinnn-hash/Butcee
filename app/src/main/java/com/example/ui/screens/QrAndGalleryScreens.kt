package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KvkkAiConsentDialog
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.BlushRose
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.util.QrAndMediaUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoriesHubScreen(
    event: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    memoriesState: UiState<List<MemoryItem>>,
    uploadProgress: Float?,
    uploadSuccessMessage: String?,
    analyzingIds: Set<String>,
    kvkkAiConsent: Boolean,
    onBack: (() -> Unit)? = null,
    onToggleAlbumOpen: (String, Boolean) -> Unit,
    onUploadMedia: (List<Uri>, guestName: String?, guestMessage: String?) -> Unit,
    onClearUploadSuccess: () -> Unit,
    onGrantKvkkAndAnalyze: (String, List<MemoryItem>) -> Unit,
    onAnalyzePhotos: (String, List<MemoryItem>) -> Unit,
    onDeleteMemory: (String, String) -> Unit,
    onOpenVoiceBook: () -> Unit,
    onShareResult: (String) -> Unit
) {
    val context = LocalContext.current
    var activeTabIndex by remember { mutableIntStateOf(0) } // 0 = Galeri, 1 = QR Kod, 2 = Misafir Yükleme
    var filterMode by remember { mutableStateOf("Tümü") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lightboxItem by remember { mutableStateOf<MemoryItem?>(null) }
    var showKvkkDialog by remember { mutableStateOf(false) }
    var showSlideshow by remember { mutableStateOf(false) }
    var preselectedGuestName by remember { mutableStateOf<String?>(null) }

    var sortNewestFirst by remember { mutableStateOf(true) }
    var lightboxList by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }

    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()

    if (showKvkkDialog && event != null) {
        KvkkAiConsentDialog(
            onAccept = {
                showKvkkDialog = false
                onGrantKvkkAndAnalyze(event.id, memories)
            },
            onDismiss = { showKvkkDialog = false }
        )
    }

    // Expandable & Zoomable Lightbox Viewer with Next/Previous navigation
    lightboxItem?.let { initialItem ->
        val activeGallery = lightboxList.ifEmpty { memories }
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
            onDismissRequest = { lightboxItem = null },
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
                    AsyncImage(
                        model = item.localFileUri,
                        contentDescription = item.fileName,
                        contentScale = ContentScale.Fit,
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

                    // Top bar with Close, Index + Date, Zoom, Download, Delete
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { lightboxItem = null },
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
                        Row {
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
                                    lightboxItem = null
                                }
                            }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = Color(0xFFFF8A80))
                            }
                        }
                    }

                    // Previous / Next gallery navigation arrows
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
                                    contentDescription = "Önceki Fotoğraf",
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
                                    contentDescription = "Sonraki Fotoğraf",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    // Bottom Metadata Overlay
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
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
                                Text(
                                    text = if (targetScale > 1.05f) "${String.format(Locale.US, "%.1f", targetScale)}x" else "Çift dokunarak büyüt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD6C3A8)
                                )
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

    // Memory Slideshow Player
    if (showSlideshow && event != null) {
        val photoItems = memories.filter { it.mediaType == "PHOTO" }
        MemorySlideshowDialog(
            event = event,
            photos = photoItems,
            onDismiss = { showSlideshow = false }
        )
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("Anılar ve QR Albüm") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenVoiceBook) {
                        Icon(Icons.Filled.Mic, contentDescription = "Sesli Anı Defteri", tint = DeepGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        }
    ) { padding ->
        if (event == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = "Aktif Organizasyon Bulunamadı",
                    subtitle = "QR kod oluşturmak ve anı albümü yönetmek için önce bir organizasyon ekleyin."
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                listOf("Galeri (${memories.size})", "QR Kodun", "Misafir Yükle").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = activeTabIndex == idx,
                        onClick = { activeTabIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                        modifier = Modifier.testTag("memories_segment_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            when (activeTabIndex) {
                0 -> OrganizerGalleryContent(
                    event = event,
                    memoriesState = memoriesState,
                    memories = memories,
                    filterMode = filterMode,
                    onFilterChange = { filterMode = it },
                    sortNewestFirst = sortNewestFirst,
                    onToggleSortOrder = { sortNewestFirst = !sortNewestFirst },
                    selectedIds = selectedIds,
                    onToggleSelect = { id ->
                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                    },
                    onClearSelection = { selectedIds = emptySet() },
                    analyzing = analyzingIds.isNotEmpty(),
                    onAnalyzeClick = {
                        if (kvkkAiConsent) onAnalyzePhotos(event.id, memories)
                        else showKvkkDialog = true
                    },
                    onSlideshowClick = { showSlideshow = true },
                    onZipExportClick = {
                        val targets = if (selectedIds.isNotEmpty()) memories.filter { it.id in selectedIds } else memories
                        QrAndMediaUtils.createAndShareZip(context, event, targets)
                            .onSuccess { onShareResult("ZIP arşivi hazırlandı (${targets.size} dosya).") }
                            .onFailure { onShareResult(it.message ?: "ZIP oluşturulamadı.") }
                    },
                    onOpenLightbox = { item, orderedList ->
                        lightboxList = orderedList
                        lightboxItem = item
                    },
                    onDeleteSelected = {
                        selectedIds.forEach { id -> onDeleteMemory(event.id, id) }
                        selectedIds = emptySet()
                    },
                    onGoToGuestUpload = { activeTabIndex = 2 }
                )
                1 -> QrCodeCardContent(
                    event = event,
                    guests = guests,
                    onToggleAlbumOpen = { open -> onToggleAlbumOpen(event.id, open) },
                    onOpenGuestPortal = { guestName ->
                        preselectedGuestName = guestName
                        activeTabIndex = 2
                    },
                    onCopySuccess = { onShareResult("Davetiye bağlantısı panoya kopyalandı.") }
                )
                2 -> GuestUploadPortalContent(
                    event = event,
                    preselectedGuestName = preselectedGuestName,
                    uploadProgress = uploadProgress,
                    uploadSuccessMessage = uploadSuccessMessage,
                    onClearSuccess = onClearUploadSuccess,
                    onUpload = onUploadMedia
                )
            }
        }
    }
}

private fun memoryTimestampMillis(item: MemoryItem): Long =
    item.createdAt?.toDate()?.time ?: item.updatedAt?.toDate()?.time ?: 0L

private fun formatMemoryDateHeader(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Tarih Belirtilmemiş"
    val calItem = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    val calToday = Calendar.getInstance()
    val calYesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        calItem.get(Calendar.YEAR) == calToday.get(Calendar.YEAR) &&
            calItem.get(Calendar.DAY_OF_YEAR) == calToday.get(Calendar.DAY_OF_YEAR) -> "Bugün"
        calItem.get(Calendar.YEAR) == calYesterday.get(Calendar.YEAR) &&
            calItem.get(Calendar.DAY_OF_YEAR) == calYesterday.get(Calendar.DAY_OF_YEAR) -> "Dün"
        else -> SimpleDateFormat("dd MMMM yyyy", Locale("tr", "TR")).format(Date(timestampMillis))
    }
}

private fun formatMemoryTimeOnly(item: MemoryItem): String {
    val ms = memoryTimestampMillis(item)
    if (ms <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date(ms))
}

private fun formatMemoryDateTime(item: MemoryItem): String {
    val ms = memoryTimestampMillis(item)
    if (ms <= 0L) return "Az önce"
    return SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("tr", "TR")).format(Date(ms))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrganizerGalleryContent(
    event: DavetimEvent,
    memoriesState: UiState<List<MemoryItem>>,
    memories: List<MemoryItem>,
    filterMode: String,
    onFilterChange: (String) -> Unit,
    sortNewestFirst: Boolean,
    onToggleSortOrder: () -> Unit,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    analyzing: Boolean,
    onAnalyzeClick: () -> Unit,
    onSlideshowClick: () -> Unit,
    onZipExportClick: () -> Unit,
    onOpenLightbox: (MemoryItem, List<MemoryItem>) -> Unit,
    onDeleteSelected: () -> Unit,
    onGoToGuestUpload: () -> Unit
) {
    val dynamicCategories = remember(memories) {
        val aiCats = memories.map { it.aiCategory }.distinct().filter { it != "Genel" }
        listOf("Tümü", "Fotoğraflar", "Videolar", "En İyi Kareler", "Bulanıklar") + aiCats
    }

    val filteredSorted = remember(memories, filterMode, sortNewestFirst) {
        val base = when (filterMode) {
            "Tümü" -> memories
            "Fotoğraflar" -> memories.filter { it.mediaType == "PHOTO" }
            "Videolar" -> memories.filter { it.mediaType == "VIDEO" }
            "En İyi Kareler" -> memories.filter { it.bestShotFlag }
            "Bulanıklar" -> memories.filter { it.blurryFlag }
            else -> memories.filter { it.aiCategory == filterMode }
        }
        if (sortNewestFirst) {
            base.sortedWith(compareByDescending<MemoryItem> { memoryTimestampMillis(it) }.thenBy { it.id })
        } else {
            base.sortedWith(compareBy<MemoryItem> { memoryTimestampMillis(it) }.thenBy { it.id })
        }
    }

    val groupedByDate = remember(filteredSorted) {
        filteredSorted.groupBy { item -> formatMemoryDateHeader(memoryTimestampMillis(item)) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Action Bar: AI Smart Album, Slideshow, ZIP Download
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onAnalyzeClick,
                enabled = !analyzing && memories.any { it.mediaType == "PHOTO" },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("gallery_ai_analyze_button")
            ) {
                if (analyzing) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = DeepGold)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DeepGold, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Grupla", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onSlideshowClick,
                enabled = memories.any { it.mediaType == "PHOTO" },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("gallery_slideshow_button")
            ) {
                Icon(Icons.Filled.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Slayt", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onZipExportClick,
                enabled = memories.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("gallery_zip_button")
            ) {
                Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (selectedIds.isNotEmpty()) "ZIP (${selectedIds.size})" else "ZIP İndir", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (selectedIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selectedIds.size} öğe seçili", style = MaterialTheme.typography.labelLarge, color = DeepGold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onClearSelection) { Text("Temizle") }
                    OutlinedButton(onClick = onDeleteSelected) {
                        Text("Seçilenleri Sil", color = ErrorCrimson)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = true,
                onClick = onToggleSortOrder,
                leadingIcon = {
                    Icon(
                        Icons.Filled.SwapVert,
                        contentDescription = "Tarih Sıralaması",
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(if (sortNewestFirst) "En Yeni" else "En Eski") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChampagneSurface,
                    selectedLabelColor = EspressoDark,
                    selectedLeadingIconColor = DeepGold
                ),
                modifier = Modifier.testTag("gallery_sort_toggle")
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(dynamicCategories) { cat ->
                    FilterChip(
                        selected = filterMode == cat,
                        onClick = { onFilterChange(cat) },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmGold,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        when (memoriesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = WarmGold)
                }
            }
            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = "Galeri Yüklenemedi",
                    subtitle = memoriesState.message
                )
            }
            is UiState.Success -> {
                if (filteredSorted.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.PhotoLibrary,
                        title = if (memories.isEmpty()) "Albümde Henüz Anı Yok" else "Seçili Filtrede Anı Yok",
                        subtitle = if (memories.isEmpty()) {
                            "Misafirleriniz QR kodu okutarak fotoğraf ve video yüklediğinde tarih sırasıyla burada toplanır."
                        } else {
                            "Farklı bir kategori seçerek tüm paylaşılan anıları görebilirsiniz."
                        },
                        actionLabel = if (memories.isEmpty()) "Fotoğraf Yükle" else "Tümünü Göster",
                        onAction = {
                            if (memories.isEmpty()) onGoToGuestUpload()
                            else onFilterChange("Tümü")
                        }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        modifier = Modifier.fillMaxSize().testTag("shared_photo_grid")
                    ) {
                        groupedByDate.forEach { (dateHeader, dayItems) ->
                            item(
                                key = "header_$dateHeader",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarToday,
                                            contentDescription = null,
                                            tint = DeepGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = dateHeader,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = EspressoDark
                                        )
                                    }
                                    Text(
                                        text = "${dayItems.size} anı",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TaupeMuted
                                    )
                                }
                            }

                            items(dayItems, key = { it.id }) { item ->
                                val isSelected = item.id in selectedIds
                                val timeStr = formatMemoryTimeOnly(item)
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) WarmGold else ChampagneBorder
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp),
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) onToggleSelect(item.id)
                                                else onOpenLightbox(item, filteredSorted)
                                            },
                                            onLongClick = { onToggleSelect(item.id) }
                                        )
                                        .testTag("gallery_grid_item_${item.id}")
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        AsyncImage(
                                            model = item.localFileUri,
                                            contentDescription = item.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (item.mediaType == "VIDEO") {
                                            Icon(
                                                Icons.Filled.Videocam,
                                                contentDescription = "Video",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .size(30.dp)
                                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                                    .padding(4.dp)
                                            )
                                        }
                                        if (item.bestShotFlag) {
                                            Icon(
                                                Icons.Filled.Star,
                                                contentDescription = "En İyi Kare",
                                                tint = Color(0xFFFFD54F),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .minimumInteractiveComponentSize()
                                                .clickable { onToggleSelect(item.id) }
                                                .padding(6.dp),
                                            contentAlignment = Alignment.TopEnd
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) WarmGold else Color.Black.copy(alpha = 0.42f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        Icons.Filled.CheckCircle,
                                                        contentDescription = "Seçili",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }

                                        val caption = listOfNotNull(
                                            item.guestName?.takeIf { it.isNotBlank() },
                                            timeStr.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")

                                        if (caption.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .align(Alignment.BottomCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                                        )
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = caption,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrCodeCardContent(
    event: DavetimEvent,
    guests: List<Guest>,
    onToggleAlbumOpen: (Boolean) -> Unit,
    onOpenGuestPortal: (guestName: String?) -> Unit,
    onCopySuccess: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var qrMode by remember { mutableIntStateOf(0) } // 0 = Genel Etkinlik QR, 1 = Davetliye Özel QR
    var selectedGuestId by remember(guests) { mutableStateOf(guests.firstOrNull()?.id) }
    val selectedGuest = guests.firstOrNull { it.id == selectedGuestId } ?: guests.firstOrNull()

    val activeUrl = remember(event.shareToken, qrMode, selectedGuest?.id) {
        if (qrMode == 1 && selectedGuest != null) {
            QrAndMediaUtils.buildGuestInvitationUrl(event.shareToken, selectedGuest.id)
        } else {
            QrAndMediaUtils.buildEventGuestUrl(event.shareToken)
        }
    }
    val qrBitmap = remember(activeUrl) { QrAndMediaUtils.generateQrBitmap(activeUrl, 680) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth()
        ) {
            SegmentedButton(
                selected = qrMode == 0,
                onClick = { qrMode = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("qr_mode_event")
            ) { Text("Etkinlik Genel QR") }
            SegmentedButton(
                selected = qrMode == 1,
                onClick = { qrMode = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("qr_mode_per_guest")
            ) { Text("Davetliye Özel (${guests.size})") }
        }

        if (qrMode == 1) {
            if (guests.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Group,
                    title = "Kayıtlı Misafir Bulunamadı",
                    subtitle = "Her davetli için benzersiz QR davetiye linki üretmek üzere önce Misafir Listem ekranından misafir ekleyin."
                )
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(guests, key = { it.id }) { guest ->
                        val isSel = selectedGuest?.id == guest.id
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedGuestId = guest.id },
                            label = {
                                Text(
                                    text = guest.fullName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarmGold,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("qr_guest_chip_${guest.id}")
                        )
                    }
                }
            }
        }

        if (qrMode == 0 || selectedGuest != null) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.5.dp, ChampagneBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (qrMode == 1 && selectedGuest != null) selectedGuest.fullName else event.hostNames,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFamily),
                        color = EspressoDark,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (qrMode == 1 && selectedGuest != null) {
                            "${event.hostNames} • ${selectedGuest.partySize} Kişi • ${RsvpStatus.fromRaw(selectedGuest.rsvpStatus).labelTr}" +
                                (selectedGuest.tableNumber?.takeIf { it.isNotBlank() }?.let { " • Masa $it" } ?: "")
                        } else {
                            "Bu QR kodu davetiyenizde, masa kartlarında veya giriş alanında paylaşabilirsiniz."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Etkinlik QR Kodu",
                        modifier = Modifier
                            .size(230.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, ChampagneBorder, RoundedCornerShape(18.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = activeUrl,
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(activeUrl))
                                onCopySuccess()
                            },
                            modifier = Modifier.testTag("copy_qr_link_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Linki Kopyala", tint = DeepGold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val guestTarget = if (qrMode == 1) selectedGuest else null
                    val printable = if (guestTarget != null) {
                        QrAndMediaUtils.generatePrintableGuestQrCard(event, guestTarget)
                    } else {
                        QrAndMediaUtils.generatePrintableQrCard(event)
                    }
                    val fname = if (guestTarget != null) {
                        "davetim_qr_${event.shareToken}_${guestTarget.id}.png"
                    } else {
                        "davetim_qr_${event.shareToken}.png"
                    }
                    val shareTitle = if (guestTarget != null) {
                        "${guestTarget.fullName} - Kişiye Özel QR Davetiye"
                    } else {
                        "${event.hostNames} Masa QR Kartı"
                    }
                    QrAndMediaUtils.saveAndShareBitmap(
                        context = context,
                        bitmap = printable,
                        fileName = fname,
                        shareTitle = shareTitle
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("download_qr_card_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (qrMode == 1 && selectedGuest != null) "Kişiye Özel QR Kartı Paylaş" else "Basılı QR Kartı İndir / Paylaş")
            }

            OutlinedButton(
                onClick = {
                    val guestTarget = if (qrMode == 1) selectedGuest else null
                    val shareMsg = if (guestTarget != null) {
                        "Sayın ${guestTarget.fullName}, ${event.hostNames} ${event.eventType} organizasyonumuza özel davetiye ve anı paylaşım bağlantınız: $activeUrl"
                    } else {
                        "Anılarınızı bizimle paylaşmak için bağlantıya dokunun (uygulama indirmenize gerek yok): $activeUrl"
                    }
                    QrAndMediaUtils.shareTextReport(
                        context,
                        if (guestTarget != null) "${guestTarget.fullName} - Kişisel Davetiye Linki" else "${event.hostNames} Anı Yükleme Bağlantısı",
                        shareMsg
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("share_qr_link_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (qrMode == 1 && selectedGuest != null) "Kişisel Davetiye Linkini Gönder" else "Bağlantıyı Paylaş")
            }

            OutlinedButton(
                onClick = { onOpenGuestPortal(if (qrMode == 1) selectedGuest?.fullName else null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (qrMode == 1 && selectedGuest != null) "${selectedGuest.fullName} Adına Fotoğraf Yükle"
                    else "Misafir Yükleme Ekranını Aç"
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (event.albumOpen) Icons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (event.albumOpen) SageSuccess else ErrorCrimson
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (event.albumOpen) "Albüm Erişimi Açık" else "Albüm Erişimi Kapalı",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Misafirlerin fotoğraf ve video yüklemesini yönetin.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaupeMuted
                        )
                    }
                }
                Switch(
                    checked = event.albumOpen,
                    onCheckedChange = onToggleAlbumOpen
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun GuestUploadPortalContent(
    event: DavetimEvent,
    preselectedGuestName: String?,
    uploadProgress: Float?,
    uploadSuccessMessage: String?,
    onClearSuccess: () -> Unit,
    onUpload: (List<Uri>, guestName: String?, guestMessage: String?) -> Unit
) {
    var guestName by remember(preselectedGuestName) { mutableStateOf(preselectedGuestName.orEmpty()) }
    var guestMessage by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val multiMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
            onClearSuccess()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Anını Bizimle Paylaş 💕",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFamily),
                    color = EspressoDark,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${event.hostNames} • Bu özel günde çektiğin fotoğraf ve videoları uygulama indirmeden yükleyebilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TaupeMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (!event.albumOpen) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Bu organizasyonun fotoğraf yükleme erişimi organizatör tarafından geçici olarak kapatılmıştır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorCrimson,
                            modifier = Modifier.padding(14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ChampagneSurface.copy(alpha = 0.65f),
                        border = BorderStroke(1.5.dp, WarmGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                multiMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                            .testTag("guest_pick_media_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 24.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = DeepGold, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (selectedUris.isEmpty()) "Fotoğraf veya Video Seç (Max 10 adet)"
                                else "${selectedUris.size} dosya seçildi",
                                style = MaterialTheme.typography.titleMedium,
                                color = EspressoDark
                            )
                            Text(
                                text = "Galeriden toplu seçim yapabilirsiniz",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TaupeMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it },
                        label = { Text("Adınız (İsteğe Bağlı)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = guestMessage,
                        onValueChange = { guestMessage = it },
                        label = { Text("Çifte / Organizatöre Mesajınız") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (uploadProgress != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            color = WarmGold,
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Yükleniyor... %${(uploadProgress * 100).toInt()}", style = MaterialTheme.typography.labelMedium)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onUpload(selectedUris, guestName.ifBlank { null }, guestMessage.ifBlank { null })
                            selectedUris = emptyList()
                        },
                        enabled = selectedUris.isNotEmpty() && uploadProgress == null,
                        colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("guest_upload_submit_button")
                    ) {
                        Text("Yükle", style = MaterialTheme.typography.titleMedium)
                    }

                    if (!uploadSuccessMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = SageContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$uploadSuccessMessage ❤️",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SageSuccess,
                                modifier = Modifier.padding(14.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Gizlilik Notu: Yüklediğiniz fotoğraf ve videolar yalnızca bu organizasyonun albümünde saklanır ve organizatör tarafından görüntülenir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TaupeMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun MemorySlideshowDialog(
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
                        AsyncImage(
                            model = item.localFileUri,
                            contentDescription = item.fileName,
                            contentScale = ContentScale.Fit,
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
                                        colors = ButtonDefaults.buttonColors(containerColor = WarmGold)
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
