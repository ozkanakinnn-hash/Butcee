package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.DavetimHeartsLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCoverImage
import com.example.ui.components.KvkkAiConsentDialog
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.util.QrAndMediaUtils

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
    onToggleMemoryApproval: (String, String, Boolean) -> Unit = { _, _, _ -> },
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
    var approvalFilter by remember { mutableStateOf("Tümü") } // Tümü, Onaylı, Bekleyen
    var uploaderFilter by remember { mutableStateOf<String?>(null) }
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

    lightboxItem?.let { initialItem ->
        val activeGallery = lightboxList.ifEmpty { memories }
        GalleryLightboxDialog(
            initialItem = initialItem,
            activeGallery = activeGallery,
            event = event,
            onDismiss = { lightboxItem = null },
            onToggleApproval = onToggleMemoryApproval,
            onDeleteMemory = onDeleteMemory
        )
    }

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
                    approvalFilter = approvalFilter,
                    onApprovalFilterChange = { approvalFilter = it },
                    uploaderFilter = uploaderFilter,
                    onUploaderFilterChange = { uploaderFilter = it },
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
                    onToggleMemoryApproval = onToggleMemoryApproval,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrganizerGalleryContent(
    event: DavetimEvent,
    memoriesState: UiState<List<MemoryItem>>,
    memories: List<MemoryItem>,
    filterMode: String,
    onFilterChange: (String) -> Unit,
    approvalFilter: String,
    onApprovalFilterChange: (String) -> Unit,
    uploaderFilter: String?,
    onUploaderFilterChange: (String?) -> Unit,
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
    onToggleMemoryApproval: (String, String, Boolean) -> Unit,
    onDeleteSelected: () -> Unit,
    onGoToGuestUpload: () -> Unit
) {
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)

    val dynamicCategories = remember(memories) {
        val aiCats = memories.map { it.aiCategory }.distinct().filter { it != "Genel" }
        listOf("Tümü", "Fotoğraflar", "Videolar", "En İyi Kareler", "Bulanıklar") + aiCats
    }
    val uploaders = remember(memories) {
        memories.mapNotNull { it.guestName?.trim()?.takeIf { n -> n.isNotBlank() } }.distinct()
    }

    val filteredSorted = remember(memories, filterMode, approvalFilter, uploaderFilter, sortNewestFirst) {
        val base = memories
            .filter { item ->
                when (filterMode) {
                    "Tümü" -> true
                    "Fotoğraflar" -> item.mediaType == "PHOTO"
                    "Videolar" -> item.mediaType == "VIDEO"
                    "En İyi Kareler" -> item.bestShotFlag
                    "Bulanıklar" -> item.blurryFlag
                    else -> item.aiCategory == filterMode
                }
            }
            .filter { item ->
                when (approvalFilter) {
                    "Onaylı" -> item.organizerApproved
                    "Bekleyen" -> !item.organizerApproved
                    else -> true
                }
            }
            .filter { item ->
                uploaderFilter == null || item.guestName.equals(uploaderFilter, ignoreCase = true)
            }
        if (sortNewestFirst) {
            base.sortedWith(compareByDescending<MemoryItem> { memoryTimestampMillis(it) }.thenBy { it.id })
        } else {
            base.sortedWith(compareBy<MemoryItem> { memoryTimestampMillis(it) }.thenBy { it.id })
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Event Theme-Harmonized Header Banner
        Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ChampagneBorder),
            modifier = Modifier.fillMaxWidth().height(74.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                EventCoverImage(
                    coverImageUri = event.coverImageUri,
                    preset = preset,
                    contentDescription = event.hostNames,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.80f), Color.Black.copy(alpha = 0.42f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${preset.badgeEmoji} ${event.hostNames} Anı Galerisi",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${memories.count { it.mediaType == "PHOTO" }} Fotoğraf • ${memories.count { it.mediaType == "VIDEO" }} Video",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE8C67D)
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (sortNewestFirst) "En Yeni" else "En Eski",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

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

        // Approval & Uploader filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(listOf("Tümü", "Onaylı", "Bekleyen")) { status ->
                FilterChip(
                    selected = approvalFilter == status,
                    onClick = { onApprovalFilterChange(status) },
                    leadingIcon = if (status != "Tümü") {
                        { Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    label = { Text(status, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepGold,
                        selectedLabelColor = Color.White
                    )
                )
            }
            items(uploaders) { guestName ->
                FilterChip(
                    selected = uploaderFilter == guestName,
                    onClick = {
                        onUploaderFilterChange(if (uploaderFilter == guestName) null else guestName)
                    },
                    label = { Text("Yükleyen: $guestName", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EspressoDark,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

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
                            "Filtreleri temizleyerek tüm paylaşılan anıları görüntüleyebilirsiniz."
                        },
                        actionLabel = if (memories.isEmpty()) "Fotoğraf Yükle" else "Tümünü Göster",
                        onAction = {
                            if (memories.isEmpty()) onGoToGuestUpload()
                            else {
                                onFilterChange("Tümü")
                                onApprovalFilterChange("Tümü")
                                onUploaderFilterChange(null)
                            }
                        }
                    )
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        modifier = Modifier.fillMaxSize().testTag("shared_photo_grid")
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "${filteredSorted.size} Anı (${if (sortNewestFirst) "Yeniden Eskiye" else "Eskiden Yeniye"})",
                                style = MaterialTheme.typography.labelMedium,
                                color = TaupeMuted,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }

                        itemsIndexed(filteredSorted, key = { _, it -> it.id }) { index, item ->
                            val isSelected = item.id in selectedIds
                            val timeStr = formatMemoryTimeOnly(item)
                            val cardAspect = when (index % 3) {
                                0 -> 0.85f
                                1 -> 1.15f
                                else -> 1f
                            }

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) WarmGold else ChampagneBorder
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(cardAspect)
                                    .clip(RoundedCornerShape(16.dp))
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
                                                .size(34.dp)
                                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                                .padding(6.dp)
                                        )
                                    }

                                    // Approval & AI best shot badges
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (item.bestShotFlag) {
                                            Icon(
                                                Icons.Filled.Star,
                                                contentDescription = "En İyi Kare",
                                                tint = Color(0xFFFFD54F),
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                                    .padding(2.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onToggleMemoryApproval(event.id, item.id, !item.organizerApproved)
                                            },
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (item.organizerApproved) SageSuccess.copy(alpha = 0.85f)
                                                    else Color(0xFFB8781A).copy(alpha = 0.88f)
                                                )
                                        ) {
                                            Icon(
                                                Icons.Filled.Verified,
                                                contentDescription = if (item.organizerApproved) "Onaylı" else "Onayla",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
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
                                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                                    )
                                                )
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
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
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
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
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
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
                            label = { Text(guest.fullName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                        EventCoverImage(
                            coverImageUri = event.coverImageUri,
                            preset = preset,
                            contentDescription = event.hostNames,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DavetimHeartsLogo(size = 24.dp, tint = Color(0xFFE8C67D))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (qrMode == 1 && selectedGuest != null) selectedGuest.fullName else event.hostNames,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = PlayfairDisplayFamily),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (qrMode == 1 && selectedGuest != null) {
                                "${event.hostNames} • ${selectedGuest.partySize} Kişi • ${RsvpStatus.fromRaw(selectedGuest.rsvpStatus).labelTr}" +
                                    (selectedGuest.tableNumber?.takeIf { it.isNotBlank() }?.let { " • Masa $it" } ?: "")
                            } else {
                                "Bu dinamik QR kodu davetiyenizde, masa kartlarında veya giriş alanında paylaşabilirsiniz."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaupeMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Etkinlik QR Kodu",
                            modifier = Modifier
                                .size(220.dp)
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
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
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
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Branded Event Welcome Banner
                Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                    EventCoverImage(
                        coverImageUri = event.coverImageUri,
                        preset = preset,
                        contentDescription = event.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DavetimHeartsLogo(size = 24.dp, tint = Color(0xFFE8C67D))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = event.title.ifBlank { "${event.hostNames} ${event.eventType}" },
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = PlayfairDisplayFamily),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Bu güzel günden fotoğraf ve videolarını paylaş",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF3E2C7),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = ChampagneSurface,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Uygulama indirmeniz veya hesap açmanız gerekmez",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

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
                            shape = RoundedCornerShape(20.dp),
                            color = ChampagneSurface.copy(alpha = 0.72f),
                            border = BorderStroke(1.8.dp, WarmGold),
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
                                modifier = Modifier.padding(vertical = 26.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(WarmGold),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (selectedUris.isEmpty()) "Fotoğraf veya Video Ekle"
                                    else "${selectedUris.size} dosya yüklemeye hazır",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EspressoDark
                                )
                                Text(
                                    text = "Birden fazla fotoğraf & video seçebilirsiniz (maks. 10)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeMuted,
                                    textAlign = TextAlign.Center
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
                            label = { Text("Hatıra Mesajınız") },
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
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("guest_upload_submit_button")
                        ) {
                            Text("Anıları Albüme Gönder", style = MaterialTheme.typography.titleMedium)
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
                    }
                }
            }
        }
    }
}
