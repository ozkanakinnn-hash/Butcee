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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.ai.AiVideoStoryboardResult
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.RsvpStatus
import com.example.data.model.UiState
import com.example.ui.components.DavetimHeartsLogo
import com.example.ui.components.DavetimUtilityBarActions
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCoverImage
import com.example.ui.components.KvkkAiConsentDialog
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.AttendedEventSummary
import com.example.util.GalleryIntelligenceUtils
import com.example.util.QrAndMediaUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AttendedMemoriesScreen(
    attendedEvents: List<AttendedEventSummary>,
    selectedAttendedId: String?,
    ownEvents: List<DavetimEvent>,
    activeOwnEvent: DavetimEvent?,
    guestsState: UiState<List<Guest>>,
    memoriesState: UiState<List<MemoryItem>>,
    analyzingIds: Set<String>,
    kvkkAiConsent: Boolean,
    uploadProgress: Float?,
    uploadSuccessMessage: String?,
    onSelectAttendedEvent: (String) -> Unit,
    onSelectOwnEvent: (String) -> Unit,
    onJoinAttendedEvent: (
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        venueName: String,
        shareTokenOrLink: String
    ) -> Unit,
    onRemoveAttendedEvent: (String) -> Unit,
    onToggleAlbumOpen: (String, Boolean) -> Unit,
    onUploadMediaForEvent: (DavetimEvent, List<Uri>, guestName: String?, guestMessage: String?) -> Unit,
    onToggleMemoryApproval: (String, String, Boolean) -> Unit,
    onGrantKvkkAndAnalyze: (String, List<MemoryItem>) -> Unit,
    onAnalyzePhotos: (String, List<MemoryItem>) -> Unit,
    onDeleteMemory: (String, String) -> Unit,
    onClearUploadSuccess: () -> Unit,
    onOpenVoiceBook: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onShareResult: (String) -> Unit,
    storyboardState: UiState<AiVideoStoryboardResult>? = null,
    onGenerateVideoStoryboard: (DavetimEvent, List<MemoryItem>, String) -> Unit = { _, _, _ -> },
    onSaveVideoToAlbum: (DavetimEvent, File, String) -> Unit = { _, _, _ -> },
    onClearVideoStoryboard: () -> Unit = {},
    unreadAlertCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val guests = (guestsState as? UiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()

    var showJoinDialog by remember { mutableStateOf(false) }
    var useOwnEventsSource by remember(attendedEvents.isEmpty(), ownEvents.isNotEmpty()) {
        mutableStateOf(attendedEvents.isEmpty() && ownEvents.isNotEmpty())
    }
    // 0 = Galeri, 1 = Anı Yükle, 2 = QR & Paylaş
    var portalMode by remember(useOwnEventsSource) {
        mutableIntStateOf(if (useOwnEventsSource) 0 else 1)
    }
    var preselectedGuestName by remember { mutableStateOf<String?>(null) }

    var filterMode by remember { mutableStateOf("Tümü") }
    var approvalFilter by remember { mutableStateOf("Tümü") }
    var uploaderFilter by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lightboxItem by remember { mutableStateOf<MemoryItem?>(null) }
    var lightboxList by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var showKvkkDialog by remember { mutableStateOf(false) }
    var showSlideshow by remember { mutableStateOf(false) }
    var showAiVideoDialog by remember { mutableStateOf(false) }
    var sortNewestFirst by remember { mutableStateOf(true) }

    val selectedAttended = attendedEvents.firstOrNull { it.id == selectedAttendedId }
        ?: attendedEvents.firstOrNull()

    val selectedEventForDisplay: DavetimEvent? = if (useOwnEventsSource) {
        activeOwnEvent ?: ownEvents.firstOrNull()
    } else {
        selectedAttended?.let { att ->
            val matchedOwn = ownEvents.firstOrNull { it.shareToken.equals(att.shareToken, ignoreCase = true) }
            matchedOwn ?: DavetimEvent(
                id = att.id,
                title = att.title,
                eventType = att.eventType,
                hostNames = att.hostNames,
                eventDate = att.eventDate,
                venueName = att.venueName,
                shareToken = att.shareToken,
                coverImageUri = att.coverImageUri ?: DavetimThemeCatalog.defaultPresetForCategory(att.eventType).coverUriKey,
                albumOpen = true
            )
        }
    }

    val isManagedOwnEvent = selectedEventForDisplay != null &&
        ownEvents.any { it.id == selectedEventForDisplay.id }

    if (showKvkkDialog && selectedEventForDisplay != null && isManagedOwnEvent) {
        KvkkAiConsentDialog(
            onAccept = {
                showKvkkDialog = false
                onGrantKvkkAndAnalyze(selectedEventForDisplay.id, memories)
            },
            onDismiss = { showKvkkDialog = false }
        )
    }

    lightboxItem?.let { initialItem ->
        val activeGallery = lightboxList.ifEmpty { memories }
        GalleryLightboxDialog(
            initialItem = initialItem,
            activeGallery = activeGallery,
            event = selectedEventForDisplay,
            onDismiss = { lightboxItem = null },
            onToggleApproval = onToggleMemoryApproval,
            onDeleteMemory = onDeleteMemory
        )
    }

    if (showSlideshow && selectedEventForDisplay != null && isManagedOwnEvent) {
        val photoItems = memories.filter { it.mediaType == "PHOTO" }
        MemorySlideshowDialog(
            event = selectedEventForDisplay,
            photos = photoItems,
            onDismiss = { showSlideshow = false }
        )
    }

    if (showAiVideoDialog && selectedEventForDisplay != null && isManagedOwnEvent) {
        val photoItems = memories.filter { it.mediaType == "PHOTO" }
        AiMemoryVideoDialog(
            event = selectedEventForDisplay,
            photos = photoItems,
            preselectedIds = selectedIds,
            storyboardState = storyboardState,
            onGenerateAiStoryboard = { selected, styleHint ->
                onGenerateVideoStoryboard(selectedEventForDisplay, selected, styleHint)
            },
            onSaveVideoToAlbum = onSaveVideoToAlbum,
            onClearStoryboard = onClearVideoStoryboard,
            onNotifyMessage = onShareResult,
            onDismiss = { showAiVideoDialog = false }
        )
    }

    if (showJoinDialog) {
        JoinAttendedEventDialog(
            onDismiss = { showJoinDialog = false },
            onJoin = { title, type, hosts, date, venue, tokenOrLink ->
                onJoinAttendedEvent(title, type, hosts, date, venue, tokenOrLink)
                useOwnEventsSource = false
                portalMode = 1
                showJoinDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        // Reference-inspired Editorial Header ("Anılarını Sakla" + Script Accent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "anılarını sakla",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GreatVibesFamily,
                        fontSize = 22.sp
                    ),
                    color = extras.coralAccent
                )
                Text(
                    text = "Anılar & Galeri",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onOpenVoiceBook) {
                    Icon(Icons.Filled.Mic, contentDescription = "Sesli Anı Defteri", tint = extras.coralAccent)
                }
                DavetimUtilityBarActions(
                    onOpenProfile = onOpenProfile,
                    onOpenSettings = onOpenSettings,
                    unreadAlertCount = unreadAlertCount,
                    onOpenNotifications = onOpenNotifications
                )
            }
        }

        // Event Selector Card (Attended & Own Events + Join via Code)
        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Etkinlik Seçimi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Katıldığın (${attendedEvents.size}) • Kendi (${ownEvents.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showJoinDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp).testTag("join_attended_event_button")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Etkinliğe Katıl", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (attendedEvents.isNotEmpty() || ownEvents.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ownEvents, key = { "own_${it.id}" }) { own ->
                            val selected = useOwnEventsSource && activeOwnEvent?.id == own.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    useOwnEventsSource = true
                                    onSelectOwnEvent(own.id)
                                },
                                label = { Text("${own.hostNames} (${own.eventType})", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                        items(attendedEvents, key = { it.id }) { att ->
                            val selected = !useOwnEventsSource && selectedAttended?.id == att.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    useOwnEventsSource = false
                                    onSelectAttendedEvent(att.id)
                                },
                                label = { Text("Katıldım: ${att.hostNames}", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedEventForDisplay == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.QrCodeScanner,
                    title = "Henüz Anı Albümü Seçilmedi",
                    subtitle = "Katıldığınız bir düğün, nişan veya kutlamanın davet kodu ile bağlanın ya da kendi etkinliğinizi oluşturun.",
                    actionLabel = "Davet Kodu ile Katıl",
                    onAction = { showJoinDialog = true }
                )
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                listOf("Galeri", "Anı Yükle", "QR & Paylaş").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = portalMode == idx,
                        onClick = { portalMode = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = extras.coralAccent,
                            activeContentColor = Color.White
                        )
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!useOwnEventsSource && selectedAttended != null) {
                IconButton(
                    onClick = { onRemoveAttendedEvent(selectedAttended.id) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Katıldığım etkinlikten çıkar",
                        tint = extras.crimsonText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (portalMode) {
            0 -> {
                if (isManagedOwnEvent) {
                    OrganizerGalleryContent(
                        event = selectedEventForDisplay,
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
                            if (kvkkAiConsent) onAnalyzePhotos(selectedEventForDisplay.id, memories)
                            else showKvkkDialog = true
                        },
                        onSlideshowClick = { showSlideshow = true },
                        onAiVideoClick = { showAiVideoDialog = true },
                        onZipExportClick = {
                            val targets = if (selectedIds.isNotEmpty()) memories.filter { it.id in selectedIds } else memories
                            QrAndMediaUtils.createAndShareZip(context, selectedEventForDisplay, targets)
                                .onSuccess { onShareResult("ZIP arşivi hazırlandı (${targets.size} dosya).") }
                                .onFailure { onShareResult(it.message ?: "ZIP oluşturulamadı.") }
                        },
                        onOpenLightbox = { item, orderedList ->
                            lightboxList = orderedList
                            lightboxItem = item
                        },
                        onToggleMemoryApproval = onToggleMemoryApproval,
                        onDeleteSelected = {
                            selectedIds.forEach { id -> onDeleteMemory(selectedEventForDisplay.id, id) }
                            selectedIds = emptySet()
                        },
                        onGoToGuestUpload = { portalMode = 1 }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Filled.PhotoLibrary,
                            title = "${selectedEventForDisplay.hostNames} Anı Portalı",
                            subtitle = "Katıldığınız bu etkinliğe Anı Yükle sekmesinden fotoğraf veya video gönderebilirsiniz; seçtikleriniz cihazınızın anı klasörüne de yedeklenir.",
                            actionLabel = "Anı Yüklemeye Git",
                            onAction = { portalMode = 1 }
                        )
                    }
                }
            }
            1 -> GuestUploadPortalContent(
                event = selectedEventForDisplay,
                preselectedGuestName = preselectedGuestName,
                uploadProgress = uploadProgress,
                uploadSuccessMessage = uploadSuccessMessage,
                onClearSuccess = onClearUploadSuccess,
                onUpload = { uris, guestName, guestMsg ->
                    val matchingOwn = ownEvents.firstOrNull {
                        it.id == selectedEventForDisplay.id ||
                            it.shareToken.equals(selectedEventForDisplay.shareToken, ignoreCase = true)
                    }
                    if (matchingOwn != null) {
                        onUploadMediaForEvent(matchingOwn, uris, guestName, guestMsg)
                    } else {
                        var savedCount = 0
                        uris.forEach { uri ->
                            if (QrAndMediaUtils.copyPickedMediaToAppStorage(context, uri, selectedEventForDisplay.id) != null) {
                                savedCount++
                            }
                        }
                        if (savedCount > 0) {
                            onShareResult("$savedCount anı \"${selectedEventForDisplay.hostNames}\" etkinliği için kaydedildi.")
                        } else {
                            onShareResult("Seçilen dosyalar okunamadı.")
                        }
                    }
                }
            )
            else -> QrCodeCardContent(
                event = selectedEventForDisplay,
                guests = if (isManagedOwnEvent) guests else emptyList(),
                onToggleAlbumOpen = { open ->
                    if (isManagedOwnEvent) onToggleAlbumOpen(selectedEventForDisplay.id, open)
                },
                onOpenGuestPortal = { guestName ->
                    preselectedGuestName = guestName
                    portalMode = 1
                },
                onCopySuccess = { onShareResult("Davetiye bağlantısı panoya kopyalandı.") }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JoinAttendedEventDialog(
    onDismiss: () -> Unit,
    onJoin: (
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        venueName: String,
        shareTokenOrLink: String
    ) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    var inviteCodeOrLink by remember { mutableStateOf("") }
    var hostNames by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("Düğün") }
    var eventDate by remember { mutableStateOf("") }
    var venueName by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                "Katıldığım Etkinliğe Bağlan",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = PlayfairDisplayFamily)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Size gönderilen DAVETİM bağlantısını veya kodunu girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inviteCodeOrLink,
                    onValueChange = {
                        inviteCodeOrLink = it
                        errorMsg = null
                    },
                    label = { Text("Davet Kodu veya Bağlantısı *") },
                    placeholder = { Text("https://davetim.app/davet/...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("join_event_token_input")
                )
                OutlinedTextField(
                    value = hostNames,
                    onValueChange = {
                        hostNames = it
                        errorMsg = null
                    },
                    label = { Text("Davet Sahibi / İsimler *") },
                    placeholder = { Text("Örn: Selin & Mert") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("join_event_hosts_input")
                )
                Text("Etkinlik Türü", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DavetimCatalog.eventTypes.take(6).forEach { type ->
                        FilterChip(
                            selected = eventType == type,
                            onClick = { eventType = type },
                            label = { Text(type, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = eventDate,
                    onValueChange = { eventDate = it },
                    label = { Text("Tarih (Opsiyonel)") },
                    placeholder = { Text("Örn: 22 Ağustos 2026") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = venueName,
                    onValueChange = { venueName = it },
                    label = { Text("Mekân (Opsiyonel)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = extras.crimsonText, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (inviteCodeOrLink.isBlank() || hostNames.isBlank()) {
                        errorMsg = "Lütfen davet kodu/linki ve davet sahibi adını girin."
                        return@Button
                    }
                    onJoin(
                        "$hostNames $eventType",
                        eventType,
                        hostNames,
                        eventDate.ifBlank { "Yakında" },
                        venueName.ifBlank { "Etkinlik Mekânı" },
                        inviteCodeOrLink
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_join_attended_button")
            ) {
                Text("Etkinliği Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun PhotoGalleryTabScreen(
    event: DavetimEvent?,
    memoriesState: UiState<List<MemoryItem>>,
    analyzingIds: Set<String>,
    kvkkAiConsent: Boolean,
    onUploadMedia: (List<Uri>, guestName: String?, guestMessage: String?) -> Unit,
    onToggleMemoryApproval: (String, String, Boolean) -> Unit,
    onGrantKvkkAndAnalyze: (String, List<MemoryItem>) -> Unit,
    onAnalyzePhotos: (String, List<MemoryItem>) -> Unit,
    onDeleteMemory: (String, String) -> Unit,
    onCreateEvent: () -> Unit,
    onGoToMemoriesTab: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onShareResult: (String) -> Unit,
    storyboardState: UiState<AiVideoStoryboardResult>? = null,
    onGenerateVideoStoryboard: (DavetimEvent, List<MemoryItem>, String) -> Unit = { _, _, _ -> },
    onSaveVideoToAlbum: (DavetimEvent, File, String) -> Unit = { _, _, _ -> },
    onClearVideoStoryboard: () -> Unit = {},
    unreadAlertCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors

    var filterMode by remember { mutableStateOf("Tümü") }
    var approvalFilter by remember { mutableStateOf("Tümü") }
    var uploaderFilter by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lightboxItem by remember { mutableStateOf<MemoryItem?>(null) }
    var lightboxList by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var showKvkkDialog by remember { mutableStateOf(false) }
    var showSlideshow by remember { mutableStateOf(false) }
    var showAiVideoDialog by remember { mutableStateOf(false) }
    var sortNewestFirst by remember { mutableStateOf(true) }

    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()

    val quickMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty() && event != null) {
            onUploadMedia(uris, "Organizatör", null)
        }
    }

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

    if (showAiVideoDialog && event != null) {
        val photoItems = memories.filter { it.mediaType == "PHOTO" }
        AiMemoryVideoDialog(
            event = event,
            photos = photoItems,
            preselectedIds = selectedIds,
            storyboardState = storyboardState,
            onGenerateAiStoryboard = { selected, styleHint ->
                onGenerateVideoStoryboard(event, selected, styleHint)
            },
            onSaveVideoToAlbum = onSaveVideoToAlbum,
            onClearStoryboard = onClearVideoStoryboard,
            onNotifyMessage = onShareResult,
            onDismiss = { showAiVideoDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "anılarını sakla",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GreatVibesFamily,
                        fontSize = 22.sp
                    ),
                    color = extras.coralAccent
                )
                Text(
                    text = "Fotoğraf Galerisi",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (event != null) {
                    IconButton(
                        onClick = {
                            quickMediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.testTag("photos_quick_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Fotoğraf Ekle",
                            tint = extras.coralAccent
                        )
                    }
                }
                DavetimUtilityBarActions(
                    onOpenProfile = onOpenProfile,
                    onOpenSettings = onOpenSettings,
                    unreadAlertCount = unreadAlertCount,
                    onOpenNotifications = onOpenNotifications
                )
            }
        }

        if (event == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = "Aktif Fotoğraf Albümü Yok",
                    subtitle = "Paylaşılan fotoğraf galerisi oluşturmak ve yönetmek için önce yeni bir etkinlik oluşturun.",
                    actionLabel = "Etkinlik Oluştur",
                    onAction = onCreateEvent
                )
            }
            return
        }

        OrganizerGalleryContent(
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
            onAiVideoClick = { showAiVideoDialog = true },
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
            onGoToGuestUpload = onGoToMemoriesTab
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
    onAiVideoClick: () -> Unit = {},
    onZipExportClick: () -> Unit,
    onOpenLightbox: (MemoryItem, List<MemoryItem>) -> Unit,
    onToggleMemoryApproval: (String, String, Boolean) -> Unit,
    onDeleteSelected: () -> Unit,
    onGoToGuestUpload: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
    val atmosphere = categoryAtmosphereFor(event.eventType, extras.isDark)

    var mediaTypeFilter by remember { mutableStateOf("Tümü") } // Tümü, Fotoğraflar, Videolar
    var groupBySessions by remember { mutableStateOf(false) }

    val duplicateIds = remember(memories) {
        GalleryIntelligenceUtils.findDuplicateCandidateIds(memories)
    }
    val aiAndQualityCategories = remember(memories) {
        val aiCats = memories.map { it.aiCategory }.distinct().filter { it != "Genel" }
        listOf("Tümü", "En İyi Kareler", "Bulanıklar") + aiCats
    }
    val uploaders = remember(memories) {
        memories.mapNotNull { it.guestName?.trim()?.takeIf { n -> n.isNotBlank() } }.distinct()
    }

    val filteredSorted = remember(memories, mediaTypeFilter, filterMode, approvalFilter, uploaderFilter, sortNewestFirst) {
        val base = memories
            .filter { item ->
                when (mediaTypeFilter) {
                    "Fotoğraflar" -> item.mediaType == "PHOTO"
                    "Videolar" -> item.mediaType == "VIDEO"
                    else -> true
                }
            }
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
        // Subtle editorial summary strip
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = atmosphere.softContainer,
            border = BorderStroke(0.9.dp, atmosphere.borderTint),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${preset.badgeEmoji} ${event.hostNames}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = atmosphere.onSoftContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${memories.count { it.mediaType == "PHOTO" }} Fotoğraf • ${memories.count { it.mediaType == "VIDEO" }} Video",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.8.dp, extras.cardBorder),
                    modifier = Modifier.clickable(onClick = onToggleSortOrder).testTag("gallery_sort_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.SwapVert, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (sortNewestFirst) "En Yeni" else "En Eski",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Gallery Tools in spacious FlowRow so button labels never clip
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onAnalyzeClick,
                enabled = !analyzing && memories.any { it.mediaType == "PHOTO" },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, extras.cardBorder),
                modifier = Modifier.testTag("gallery_ai_analyze_button")
            ) {
                if (analyzing) {
                    CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = extras.coralAccent)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(15.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Grupla", maxLines = 1)
            }
            OutlinedButton(
                onClick = onSlideshowClick,
                enabled = memories.any { it.mediaType == "PHOTO" },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, extras.cardBorder),
                modifier = Modifier.testTag("gallery_slideshow_button")
            ) {
                Icon(Icons.Filled.Slideshow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Slayt", maxLines = 1)
            }
            OutlinedButton(
                onClick = onAiVideoClick,
                enabled = memories.any { it.mediaType == "PHOTO" },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, extras.coralAccent.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("gallery_ai_video_button")
            ) {
                Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Video", color = extras.coralAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Button(
                onClick = onZipExportClick,
                enabled = memories.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("gallery_zip_button")
            ) {
                Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (selectedIds.isNotEmpty()) "ZIP (${selectedIds.size})" else "ZIP İndir", maxLines = 1)
            }
        }

        if (selectedIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selectedIds.size} öğe seçili", style = MaterialTheme.typography.labelLarge, color = extras.coralAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onClearSelection, shape = RoundedCornerShape(999.dp)) { Text("Temizle") }
                    OutlinedButton(onClick = onDeleteSelected, shape = RoundedCornerShape(999.dp)) {
                        Text("Seçilenleri Sil", color = extras.crimsonText)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 1: Media Type & Smart Session Grouping
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(listOf("Tümü", "Fotoğraflar", "Videolar")) { mediaTypeOpt ->
                FilterChip(
                    selected = mediaTypeFilter == mediaTypeOpt,
                    onClick = { mediaTypeFilter = mediaTypeOpt },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(mediaTypeOpt) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = extras.coralAccent,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = null
                )
            }
            item {
                FilterChip(
                    selected = groupBySessions,
                    onClick = { groupBySessions = !groupBySessions },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = { Text("Zaman Grupları") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = extras.coralDeep,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = null,
                    modifier = Modifier.testTag("gallery_session_group_chip")
                )
            }
        }

        // Row 2: AI Categories, Approval & Uploaders
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(aiAndQualityCategories) { cat ->
                FilterChip(
                    selected = filterMode == cat,
                    onClick = { onFilterChange(cat) },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = extras.coralDeep,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
            items(listOf("Tümü", "Onaylı", "Bekleyen")) { status ->
                FilterChip(
                    selected = approvalFilter == status,
                    onClick = { onApprovalFilterChange(status) },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = if (status != "Tümü") {
                        { Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    label = { Text(status, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = atmosphere.primaryAccent,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
            items(uploaders) { guestName ->
                FilterChip(
                    selected = uploaderFilter == guestName,
                    onClick = {
                        onUploaderFilterChange(if (uploaderFilter == guestName) null else guestName)
                    },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text("Yükleyen: $guestName", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = extras.coralAccent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (memoriesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = extras.coralAccent)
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
                            "Misafirleriniz Anı Yükle sekmesinden veya QR kod ile fotoğraf ve video yüklediğinde Pinterest tarzı galeri burada oluşur."
                        } else {
                            "Filtreleri temizleyerek tüm paylaşılan anıları görüntüleyebilirsiniz."
                        },
                        actionLabel = if (memories.isEmpty()) "Anı Yüklemeye Git" else "Tümünü Göster",
                        onAction = {
                            if (memories.isEmpty()) onGoToGuestUpload()
                            else {
                                mediaTypeFilter = "Tümü"
                                onFilterChange("Tümü")
                                onApprovalFilterChange("Tümü")
                                onUploaderFilterChange(null)
                            }
                        }
                    )
                } else {
                    val sessionGroups = remember(filteredSorted, groupBySessions, sortNewestFirst) {
                        if (!groupBySessions) emptyList()
                        else {
                            val raw = GalleryIntelligenceUtils.groupMemoriesIntoSessions(filteredSorted)
                            if (sortNewestFirst) raw else raw.reversed()
                        }
                    }

                    // Clean Pinterest-style 2-column Staggered Masonry Grid with real media aspect ratios
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        verticalItemSpacing = 12.dp,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 36.dp),
                        modifier = Modifier.fillMaxSize().testTag("shared_photo_grid")
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            val dupSuffix = if (duplicateIds.isNotEmpty()) " • ${duplicateIds.size} benzer" else ""
                            Text(
                                text = "${filteredSorted.size} Anı • ${if (groupBySessions) "${sessionGroups.size} zaman oturumu" else if (sortNewestFirst) "Yeniden Eskiye" else "Eskiden Yeniye"}$dupSuffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }

                        if (groupBySessions && sessionGroups.isNotEmpty()) {
                            sessionGroups.forEach { group ->
                                item(
                                    key = "session_header_${group.id}",
                                    span = StaggeredGridItemSpan.FullLine
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = atmosphere.softContainer,
                                        border = BorderStroke(0.8.dp, atmosphere.borderTint),
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = group.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = PlayfairDisplayFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = atmosphere.onSoftContainer
                                                )
                                                Text(
                                                    text = group.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (group.bestCount > 0) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Text(
                                                        text = "★ ${group.bestCount} Seçkin",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = extras.coralAccent,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                items(group.items, key = { it.id }) { item ->
                                    MemoryGridCardItem(
                                        item = item,
                                        isSelected = item.id in selectedIds,
                                        isDuplicateCandidate = item.id in duplicateIds,
                                        hasActiveSelection = selectedIds.isNotEmpty(),
                                        onToggleSelect = { onToggleSelect(item.id) },
                                        onOpenLightbox = { onOpenLightbox(item, filteredSorted) }
                                    )
                                }
                            }
                        } else {
                            items(filteredSorted, key = { it.id }) { item ->
                                MemoryGridCardItem(
                                    item = item,
                                    isSelected = item.id in selectedIds,
                                    isDuplicateCandidate = item.id in duplicateIds,
                                    hasActiveSelection = selectedIds.isNotEmpty(),
                                    onToggleSelect = { onToggleSelect(item.id) },
                                    onOpenLightbox = { onOpenLightbox(item, filteredSorted) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoryGridCardItem(
    item: MemoryItem,
    isSelected: Boolean,
    isDuplicateCandidate: Boolean,
    hasActiveSelection: Boolean,
    onToggleSelect: () -> Unit,
    onOpenLightbox: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val cardAspect by produceState(
        initialValue = if (item.mediaType == "VIDEO") 16f / 9f else 0.85f,
        item.id,
        item.localFileUri
    ) {
        value = withContext(Dispatchers.IO) {
            QrAndMediaUtils.resolveMediaAspectRatio(context, item.localFileUri, item.mediaType)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        border = if (isSelected) BorderStroke(2.8.dp, extras.coralAccent) else BorderStroke(0.6.dp, extras.cardBorder),
        shadowElevation = if (isSelected) 5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(cardAspect)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = {
                    if (hasActiveSelection) onToggleSelect()
                    else onOpenLightbox()
                },
                onLongClick = onToggleSelect
            )
            .testTag("gallery_grid_item_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SubcomposeAsyncImage(
                model = item.localFileUri,
                contentDescription = item.fileName,
                contentScale = ContentScale.Crop,
                loading = {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = extras.coralAccent
                        )
                    }
                },
                error = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BrokenImage,
                            contentDescription = "Medya yüklenemedi",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Medya yüklenemedi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (item.mediaType == "VIDEO") {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (item.bestShotFlag) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "En İyi Kare",
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (isDuplicateCandidate) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Benzer",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            if (hasActiveSelection || isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .clickable { onToggleSelect() }
                        .padding(8.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) extras.coralAccent else Color.Black.copy(alpha = 0.35f)),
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
    val extras = DavetimThemeExtras.colors
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
    var qrMode by remember { mutableIntStateOf(0) }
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
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = extras.coralAccent,
                    activeContentColor = Color.White
                ),
                modifier = Modifier.testTag("qr_mode_event")
            ) { Text("Etkinlik Genel QR") }
            SegmentedButton(
                selected = qrMode == 1,
                onClick = { qrMode = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = extras.coralAccent,
                    activeContentColor = Color.White
                ),
                modifier = Modifier.testTag("qr_mode_per_guest")
            ) { Text("Davetliye Özel (${guests.size})") }
        }

        if (qrMode == 1) {
            if (guests.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Group,
                    title = "Kayıtlı Misafir Bulunamadı",
                    subtitle = "Her davetli için benzersiz QR davetiye linki üretmek üzere Misafir Listem ekranından misafir ekleyebilirsiniz."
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
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("qr_guest_chip_${guest.id}")
                        )
                    }
                }
            }
        }

        if (qrMode == 0 || selectedGuest != null) {
            EditorialCard(
                shape = RoundedCornerShape(26.dp),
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
                            DavetimHeartsLogo(size = 24.dp, tint = Color(0xFFF6C6B8))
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Etkinlik QR Kodu",
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, extras.cardBorder, RoundedCornerShape(18.dp))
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
                                color = extras.coralAccent,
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
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Linki Kopyala", tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            EditorialPrimaryButton(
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
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("download_qr_card_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (qrMode == 1 && selectedGuest != null) "Kişiye Özel QR Kartı Paylaş" else "Basılı QR Kartı İndir / Paylaş")
            }

            EditorialSecondaryButton(
                onClick = {
                    val guestTarget = if (qrMode == 1) selectedGuest else null
                    val shareMsg = if (guestTarget != null) {
                        "Sayın ${guestTarget.fullName}, ${event.hostNames} ${event.eventType} organizasyonumuza özel davetiye ve anı paylaşım bağlantınız: $activeUrl"
                    } else {
                        "Anılarınızı bizimle paylaşmak için bağlantıya dokunun: $activeUrl"
                    }
                    QrAndMediaUtils.shareTextReport(
                        context,
                        if (guestTarget != null) "${guestTarget.fullName} - Kişisel Davetiye Linki" else "${event.hostNames} Anı Yükleme Bağlantısı",
                        shareMsg
                    )
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("share_qr_link_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = extras.coralAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (qrMode == 1 && selectedGuest != null) "Kişisel Davetiye Linkini Gönder" else "Bağlantıyı Paylaş")
            }

            EditorialSecondaryButton(
                onClick = { onOpenGuestPortal(if (qrMode == 1) selectedGuest?.fullName else null) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = extras.coralAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (qrMode == 1 && selectedGuest != null) "${selectedGuest.fullName} Adına Fotoğraf Yükle"
                    else "Anı Yükleme Ekranını Aç"
                )
            }
        }

        EditorialCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (event.albumOpen) Icons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (event.albumOpen) extras.sageText else extras.crimsonText
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (event.albumOpen) "Albüm Erişimi Açık" else "Albüm Erişimi Kapalı",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Misafirlerin fotoğraf ve video yüklemesini yönetin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = event.albumOpen,
                    onCheckedChange = onToggleAlbumOpen,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = extras.coralAccent)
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
    val extras = DavetimThemeExtras.colors
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
    var guestName by remember(preselectedGuestName) { mutableStateOf(preselectedGuestName.orEmpty()) }
    var guestMessage by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var lastUploadedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
            onClearSuccess()
        }
    }

    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
            onClearSuccess()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.coralAccent,
        cursorColor = extras.coralAccent
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EditorialCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.fillMaxWidth().height(172.dp)) {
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
                                    listOf(Color.Black.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.84f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "anı paylaşım portalı",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GreatVibesFamily,
                                fontSize = 22.sp
                            ),
                            color = Color(0xFFF6C6B8)
                        )
                        Text(
                            text = event.title.ifBlank { "${event.hostNames} ${event.eventType}" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Bu güzel günden fotoğraf ve videolarını paylaş",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFEBE0D8),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${event.eventDate} • ${event.venueName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = extras.coralAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!event.albumOpen) {
                        Surface(
                            color = extras.crimsonContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Bu organizasyonun fotoğraf yükleme erişimi organizatör tarafından geçici olarak kapatılmıştır.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extras.crimsonText,
                                modifier = Modifier.padding(14.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // Separate prominent Photo Upload & Video Upload buttons matching the spec
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditorialPrimaryButton(
                                onClick = {
                                    multiPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f).testTag("guest_pick_media_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fotoğraf Yükle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            EditorialSecondaryButton(
                                onClick = {
                                    multiVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f).testTag("guest_pick_video_button")
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Video Yükle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, extras.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    multiPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (selectedUris.isEmpty()) "Uygulama içi misafir portalı • Ekstra giriş gerekmez"
                                    else "${selectedUris.size} medya yüklemeye hazır",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "JPG, PNG, WEBP veya MP4 • Maks. 10 dosya (dosya başı maks. 100 MB)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    color = extras.sageContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "SHA-256 tekrar koruması & format doğrulaması",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.sageText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = guestName,
                            onValueChange = { guestName = it },
                            label = { Text("Adınız (İsteğe Bağlı)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = guestMessage,
                            onValueChange = { guestMessage = it },
                            label = { Text("Hatıra Mesajınız") },
                            minLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (uploadProgress != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { uploadProgress },
                                color = extras.coralAccent,
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Yükleniyor... %${(uploadProgress * 100).toInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        EditorialPrimaryButton(
                            onClick = {
                                lastUploadedUris = selectedUris
                                onUpload(selectedUris, guestName.ifBlank { null }, guestMessage.ifBlank { null })
                                selectedUris = emptyList()
                            },
                            enabled = selectedUris.isNotEmpty() && uploadProgress == null,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("guest_upload_submit_button")
                        ) {
                            Text("Anıları Albüme Gönder", style = MaterialTheme.typography.titleMedium)
                        }

                        if (selectedUris.isEmpty() && lastUploadedUris.isNotEmpty() && uploadSuccessMessage.isNullOrBlank() && uploadProgress == null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            EditorialSecondaryButton(
                                onClick = {
                                    onUpload(lastUploadedUris, guestName.ifBlank { null }, guestMessage.ifBlank { null })
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().testTag("guest_upload_retry_button")
                            ) {
                                Text("Son Seçilenleri Tekrar Yükle (${lastUploadedUris.size})", color = extras.coralAccent)
                            }
                        }

                        if (!uploadSuccessMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                color = extras.sageContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "$uploadSuccessMessage",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extras.sageText,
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
