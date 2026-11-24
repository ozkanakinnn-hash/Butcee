package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DavetimEvent
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenGuestInvitationDialog
import com.example.ui.components.InvitationCardPreview
import com.example.ui.components.VenueMapCard
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.ThemeFilterTags
import com.example.ui.theme.WarmGold
import com.example.ui.theme.invitationFontOptions
import com.example.util.QrAndMediaUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val invitationMessagePresets = listOf(
    "Klasik" to "Bu özel ve mutlu günümüzde siz değerli sevdiklerimizi de aramızda görmekten büyük onur duyarız.",
    "Romantik" to "Birlikte attığımız bu güzel adımda mutluluğumuzu paylaşmanız bizim için en kıymetli hediye olacak.",
    "Samimi" to "Sevgi, müzik ve unutulmaz anılarla dolu bu özel kutlamada neşemize ortak olmanızı bekliyoruz!",
    "Nişan & Söz" to "Mutluluğa giden yolda ilk sözümüzü verirken sizlerin de yanımızda olmasından büyük sevinç duyarız.",
    "Kutlama & Parti" to "Enerjisi yüksek, sürprizlerle dolu bu özel günde seni de aramızda görmek için sabırsızlanıyoruz!"
)

private val invitationColorPalette = listOf(
    "#C4964C", // Şampanya Altın
    "#B5716B", // Pudra Gül
    "#E8C67D", // Işıltılı Varak
    "#8C1D35", // Kadife Bordo
    "#FF6B57", // Color Pop Mercan
    "#6D9BC3", // Little Wonder Mavi
    "#EC4096", // Party Mode Fuşya
    "#1A2B4C", // Gece Laciverti
    "#4B7F52", // Adaçayı Yeşili
    "#7A553A"  // Bronz Kahve
)

private val textPlacementOptions = listOf(
    "top" to "Üstte",
    "center" to "Ortada",
    "bottom" to "Altta"
)

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvitationStudioScreen(
    event: DavetimEvent?,
    onBack: () -> Unit,
    onSaveDesign: (
        eventId: String,
        title: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        textPlacement: String,
        eventProgram: String?
    ) -> Unit,
    onOpenAiDesigner: () -> Unit,
    onCreateEventClick: () -> Unit
) {
    val context = LocalContext.current

    if (event == null) {
        Scaffold(
            containerColor = CreamBackground,
            topBar = {
                TopAppBar(
                    title = { Text("Davetiye Tasarlama Stüdyosu") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Aktif Organizasyon Bulunamadı",
                    subtitle = "Davetiye tasarlamak için önce bir organizasyon oluşturun.",
                    actionLabel = "Organizasyon Oluştur",
                    onAction = onCreateEventClick
                )
            }
        }
        return
    }

    var title by remember(event.id, event.title) { mutableStateOf(event.title) }
    var hostNames by remember(event.id, event.hostNames) { mutableStateOf(event.hostNames) }
    var eventDate by remember(event.id, event.eventDate) { mutableStateOf(event.eventDate) }
    var eventDateMillis by remember(event.id, event.eventDateMillis) { mutableLongStateOf(event.eventDateMillis) }
    var startTime by remember(event.id, event.startTime) { mutableStateOf(event.startTime) }
    var venueName by remember(event.id, event.venueName) { mutableStateOf(event.venueName) }
    var address by remember(event.id, event.address) { mutableStateOf(event.address.orEmpty()) }
    var mapsUrl by remember(event.id, event.mapsUrl) { mutableStateOf(event.mapsUrl.orEmpty()) }
    var invitationMessage by remember(event.id, event.invitationMessage) {
        mutableStateOf(event.invitationMessage.orEmpty())
    }
    var eventProgram by remember(event.id, event.eventProgram) {
        mutableStateOf(event.eventProgram.orEmpty())
    }
    var contactInfo by remember(event.id, event.contactInfo) {
        mutableStateOf(event.contactInfo.orEmpty())
    }
    var rsvpDeadline by remember(event.id, event.rsvpDeadline) {
        mutableStateOf(event.rsvpDeadline.orEmpty())
    }
    var templateCategory by remember(event.id, event.templateCategory) {
        mutableStateOf(event.templateCategory)
    }
    var accentColorHex by remember(event.id, event.accentColorHex) {
        mutableStateOf(event.accentColorHex)
    }
    var hexInput by remember(event.id, event.accentColorHex) {
        mutableStateOf(event.accentColorHex)
    }
    var coverImageUri by remember(event.id, event.coverImageUri) {
        mutableStateOf(event.coverImageUri)
    }
    var fontStyleKey by remember(event.id, event.fontStyleKey) {
        mutableStateOf(event.fontStyleKey)
    }
    var textPlacement by remember(event.id, event.textPlacement) {
        mutableStateOf(event.textPlacement)
    }

    var selectedFilterTag by remember { mutableStateOf(ThemeFilterTags.ALL) }
    var showOnlyCategoryThemes by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }
    var previewRsvp by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy", Locale("tr", "TR")) }
    val filteredThemes = remember(event.eventType, selectedFilterTag, showOnlyCategoryThemes) {
        DavetimThemeCatalog.filterPresets(
            eventType = if (showOnlyCategoryThemes) event.eventType else null,
            selectedTag = selectedFilterTag
        )
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val copied = QrAndMediaUtils.copyPickedMediaToAppStorage(context, uri, event.id)
            if (copied != null) {
                coverImageUri = copied.first
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = if (eventDateMillis > 0L) eventDateMillis else System.currentTimeMillis() + 30L * 86_400_000L
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        eventDateMillis = millis
                        eventDate = dateFormat.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("Seç") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("İptal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val livePreviewEvent = event.copy(
        title = title.ifBlank { event.title },
        hostNames = hostNames.ifBlank { event.hostNames },
        eventDate = eventDate.ifBlank { event.eventDate },
        eventDateMillis = eventDateMillis,
        startTime = startTime.ifBlank { event.startTime },
        venueName = venueName.ifBlank { event.venueName },
        address = address.ifBlank { null },
        mapsUrl = mapsUrl.ifBlank { null },
        invitationMessage = invitationMessage.ifBlank { null },
        contactInfo = contactInfo.ifBlank { null },
        rsvpDeadline = rsvpDeadline.ifBlank { null },
        templateCategory = templateCategory,
        accentColorHex = accentColorHex,
        coverImageUri = coverImageUri,
        fontStyleKey = fontStyleKey,
        textPlacement = textPlacement,
        eventProgram = eventProgram.ifBlank { null }
    )

    if (showFullPreview) {
        FullScreenGuestInvitationDialog(
            event = livePreviewEvent,
            rsvpSelection = previewRsvp,
            onRsvpSelect = { previewRsvp = it },
            onDismiss = { showFullPreview = false }
        )
    }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Davetiye Tasarım Stüdyosu", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${event.eventType} • Canlı Düzenleyici",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepGold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = { showFullPreview = true }) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Tam Ekran Önizle", tint = DeepGold)
                    }
                    IconButton(onClick = { QrAndMediaUtils.shareInvitationText(context, livePreviewEvent) }) {
                        Icon(Icons.Filled.Share, contentDescription = "Paylaş", tint = DeepGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Instant Live Invitation Preview
            InvitationCardPreview(event = livePreviewEvent)

            // Action & Share Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showFullPreview = true },
                    colors = ButtonDefaults.buttonColors(containerColor = EspressoDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_fullscreen_preview_button")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tam Ekran", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { QrAndMediaUtils.shareInvitationText(context, livePreviewEvent, "com.whatsapp") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_whatsapp_button")
                ) {
                    Text("WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenAiDesigner,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_ai_designer_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DeepGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Yaz", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            OutlinedButton(
                onClick = { QrAndMediaUtils.shareInvitationText(context, livePreviewEvent, null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_other_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tüm Uygulamalarla Davetiyeyi Paylaş")
            }

            // Theme Library with 11 Style Filters
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tema Koleksiyonu", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                        FilterChip(
                            selected = showOnlyCategoryThemes,
                            onClick = { showOnlyCategoryThemes = !showOnlyCategoryThemes },
                            label = {
                                Text(
                                    text = if (showOnlyCategoryThemes) event.eventType else "Tüm Temalar",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneSurface,
                                selectedLabelColor = DeepGold
                            )
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ThemeFilterTags.chips) { tag ->
                            FilterChip(
                                selected = selectedFilterTag == tag,
                                onClick = { selectedFilterTag = tag },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WarmGold,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredThemes, key = { it.id }) { preset ->
                            val selected = templateCategory.equals(preset.name, ignoreCase = true) ||
                                templateCategory.equals(preset.id, ignoreCase = true)
                            Card(
                                modifier = Modifier
                                    .width(156.dp)
                                    .height(132.dp)
                                    .clickable {
                                        templateCategory = preset.name
                                        accentColorHex = preset.accentHex
                                        hexInput = preset.accentHex
                                        coverImageUri = preset.coverUriKey
                                        fontStyleKey = preset.defaultFontKey
                                        textPlacement = preset.defaultPlacement
                                    }
                                    .testTag("template_card_${preset.id}"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) WarmGold else ChampagneBorder
                                )
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = painterResource(id = preset.coverDrawableRes),
                                        contentDescription = preset.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                                                )
                                            )
                                    )
                                    if (selected) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Seçili",
                                            tint = Color(0xFFE8C67D),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                                    ) {
                                        Text(
                                            text = "${preset.badgeEmoji} ${preset.name}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preset.artConceptTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFEBDAC6),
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

            // Typography & Text Placement Studio Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.FormatSize, contentDescription = null, tint = DeepGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tipografi ve Metin Yerleşimi", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(invitationFontOptions, key = { it.key }) { opt ->
                            val isChosen = fontStyleKey == opt.key
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isChosen) ChampagneSurface else CreamBackground,
                                border = BorderStroke(if (isChosen) 2.dp else 1.dp, if (isChosen) WarmGold else ChampagneBorder),
                                modifier = Modifier
                                    .clickable { fontStyleKey = opt.key }
                                    .testTag("font_option_${opt.key}")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = opt.family),
                                        color = EspressoDark
                                    )
                                    Text(
                                        text = opt.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TaupeMuted
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.VerticalAlignCenter, contentDescription = null, tint = DeepGold, modifier = Modifier.size(18.dp))
                        Text("Metin Konumu:", style = MaterialTheme.typography.labelLarge, color = EspressoDark)
                        textPlacementOptions.forEach { (key, label) ->
                            FilterChip(
                                selected = textPlacement == key,
                                onClick = { textPlacement = key },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WarmGold,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("placement_option_$key")
                            )
                        }
                    }
                }
            }

            // Color Customization Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = DeepGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vurgu & Çerçeve Rengi", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(invitationColorPalette) { hex ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            val isChosen = accentColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        accentColorHex = hex
                                        hexInput = hex
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            if (isChosen) 3.dp else 1.dp,
                                            if (isChosen) EspressoDark else Color.White,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isChosen) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Seçili renk",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val isValidHex = HEX_COLOR_REGEX.matches(hexInput.trim())
                    val activePreviewColor = try {
                        Color(android.graphics.Color.parseColor(accentColorHex))
                    } catch (_: Exception) {
                        WarmGold
                    }
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { typed ->
                            val normalized = if (typed.isNotEmpty() && !typed.startsWith("#")) "#$typed" else typed
                            hexInput = normalized.take(7)
                            if (HEX_COLOR_REGEX.matches(hexInput)) {
                                accentColorHex = hexInput.uppercase(Locale.US)
                            }
                        },
                        label = { Text("Özel Renk Kodu (#RRGGBB)") },
                        placeholder = { Text("#C4964C") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(activePreviewColor)
                                    .border(1.dp, ChampagneBorder, CircleShape)
                            )
                        },
                        supportingText = if (hexInput.isNotBlank() && !isValidHex) {
                            { Text("Örnek format: #C4964C", color = ErrorCrimson) }
                        } else null,
                        isError = hexInput.isNotBlank() && !isValidHex,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_hex_input")
                    )
                }
            }

            // Cover Photo Studio Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Arka Plan & Kapak Fotoğrafı", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_cover_image_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kendi Fotoğrafını Yükle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!coverImageUri.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { coverImageUri = null },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                                modifier = Modifier.height(48.dp).testTag("remove_cover_image_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sıfırla", color = ErrorCrimson)
                            }
                        }
                    }

                    Text("Sanat Yönetimi Fotoğraf Koleksiyonu", style = MaterialTheme.typography.labelLarge, color = TaupeMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(DavetimThemeCatalog.allCoverPhotos, key = { it.first }) { (uriKey, pair) ->
                            val (label, drawableRes) = pair
                            val isSelected = coverImageUri == uriKey
                            Card(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { coverImageUri = uriKey }
                                    .testTag("cover_preset_${uriKey.substringAfterLast("/")}"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    if (isSelected) 2.5.dp else 1.dp,
                                    if (isSelected) WarmGold else ChampagneBorder
                                )
                            ) {
                                Column {
                                    Image(
                                        painter = painterResource(id = drawableRes),
                                        contentDescription = label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(76.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = EspressoDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Texts & Details
            Text("Davetiye Metinleri ve Program", style = MaterialTheme.typography.titleMedium, color = EspressoDark)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Organizasyon Başlığı *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_title_input")
            )
            OutlinedTextField(
                value = hostNames,
                onValueChange = { hostNames = it },
                label = { Text("İsimler / Sahipler *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_hosts_input")
            )

            Text("Hazır Davet Sözü Önerileri", style = MaterialTheme.typography.labelLarge, color = TaupeMuted)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(invitationMessagePresets) { (label, text) ->
                    FilterChip(
                        selected = invitationMessage.trim() == text,
                        onClick = { invitationMessage = text },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarmGold,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            OutlinedTextField(
                value = invitationMessage,
                onValueChange = { invitationMessage = it },
                label = { Text("Davet Metni") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("edit_message_input")
            )

            OutlinedTextField(
                value = eventProgram,
                onValueChange = { eventProgram = it },
                label = { Text("Etkinlik Akışı / Program (Opsiyonel)") },
                placeholder = { Text("Örn: 19:00 Kokteyl • 20:00 Nikâh • 21:30 Dans") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("edit_program_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = eventDate,
                    onValueChange = { eventDate = it },
                    label = { Text("Tarih *") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Takvimden Tarih Seç", tint = DeepGold)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("edit_date_input")
                )
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Saat *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("edit_time_input")
                )
            }

            OutlinedTextField(
                value = venueName,
                onValueChange = { venueName = it },
                label = { Text("Mekân *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_venue_input")
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Açık Adres") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mapsUrl,
                onValueChange = { mapsUrl = it },
                label = { Text("Google Maps Konum URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            VenueMapCard(
                venueName = venueName,
                address = address,
                mapsUrl = mapsUrl,
                allowMapPinSelection = true,
                onOpenExternalMaps = { QrAndMediaUtils.openGoogleMapsDirections(context, livePreviewEvent) },
                onLocationPicked = { _, _, resolvedAddr, pickedUrl ->
                    mapsUrl = pickedUrl
                    if (address.isBlank() && !resolvedAddr.isNullOrBlank()) {
                        address = resolvedAddr
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = rsvpDeadline,
                    onValueChange = { rsvpDeadline = it },
                    label = { Text("LCV Son Tarih") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = contactInfo,
                    onValueChange = { contactInfo = it },
                    label = { Text("İletişim") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!validationError.isNullOrBlank()) {
                Text(validationError!!, color = ErrorCrimson, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    if (title.isBlank() || hostNames.isBlank() || venueName.isBlank()) {
                        validationError = "Başlık, isimler ve mekân adı boş bırakılamaz."
                        return@Button
                    }
                    validationError = null
                    onSaveDesign(
                        event.id,
                        title,
                        hostNames,
                        eventDate,
                        eventDateMillis,
                        startTime,
                        venueName,
                        address.ifBlank { null },
                        mapsUrl.ifBlank { null },
                        invitationMessage.ifBlank { null },
                        contactInfo.ifBlank { null },
                        rsvpDeadline.ifBlank { null },
                        templateCategory,
                        accentColorHex,
                        coverImageUri,
                        fontStyleKey,
                        textPlacement,
                        eventProgram.ifBlank { null }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_invitation_button")
            ) {
                Text("Değişiklikleri Kaydet", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
