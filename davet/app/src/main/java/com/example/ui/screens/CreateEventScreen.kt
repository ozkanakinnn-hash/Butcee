package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.InvitationCardPreview
import com.example.ui.components.VenueMapCard
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.ThemeFilterTags
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.DavetimPreferences
import com.example.util.QrAndMediaUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEventScreen(
    initialEventType: String = "Düğün",
    onBack: () -> Unit,
    onCreateSubmit: (
        title: String,
        eventType: String,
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
    ) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val resolvedInitialType = remember(initialEventType) {
        DavetimCatalog.eventTypes.firstOrNull { it.equals(initialEventType, ignoreCase = true) } ?: "Düğün"
    }

    val savedDraft = remember {
        DavetimPreferences.loadCreateDraft(context)?.takeIf {
            it.hostNames.isNotBlank() || it.title.isNotBlank() || it.venueName.isNotBlank() ||
                it.address.isNotBlank() || it.eventProgram.isNotBlank()
        }
    }
    val draftMatchesInitial = savedDraft != null &&
        savedDraft.eventType.equals(resolvedInitialType, ignoreCase = true)

    var eventType by remember(resolvedInitialType) { mutableStateOf(resolvedInitialType) }
    var selectedPreset by remember(resolvedInitialType) {
        mutableStateOf(DavetimThemeCatalog.defaultPresetForCategory(resolvedInitialType))
    }
    var selectedFilterTag by remember(resolvedInitialType) { mutableStateOf(ThemeFilterTags.ALL) }
    var hostNames by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.hostNames.orEmpty() else "") }
    var title by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.title.orEmpty() else "") }
    var eventDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 86_400_000L) }
    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy", Locale("tr", "TR")) }
    var eventDate by remember { mutableStateOf(dateFormat.format(Date(eventDateMillis))) }
    var showDatePicker by remember { mutableStateOf(false) }

    var startTime by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.startTime.orEmpty().ifBlank { "19:00" } else "19:00") }
    var venueName by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.venueName.orEmpty() else "") }
    var address by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.address.orEmpty() else "") }
    var mapsUrl by remember { mutableStateOf("") }
    var messageEditedByUser by remember {
        mutableStateOf(draftMatchesInitial && !savedDraft?.invitationMessage.isNullOrBlank())
    }
    var invitationMessage by remember(resolvedInitialType) {
        mutableStateOf(
            if (draftMatchesInitial && !savedDraft?.invitationMessage.isNullOrBlank()) {
                savedDraft!!.invitationMessage
            } else {
                DavetimThemeCatalog.defaultMessageForCategory(resolvedInitialType)
            }
        )
    }
    var eventProgram by remember { mutableStateOf(if (draftMatchesInitial) savedDraft?.eventProgram.orEmpty() else "") }
    var contactInfo by remember { mutableStateOf("") }
    var rsvpDeadline by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingDraftToOffer by remember {
        mutableStateOf(if (!draftMatchesInitial) savedDraft else null)
    }
    var showRestoredNotice by remember { mutableStateOf(draftMatchesInitial) }

    val atmosphere = categoryAtmosphereFor(eventType, extras.isDark)

    LaunchedEffect(eventType, title, hostNames, venueName, address, invitationMessage, startTime, eventProgram) {
        val hasContent = hostNames.isNotBlank() || title.isNotBlank() ||
            venueName.isNotBlank() || address.isNotBlank() || eventProgram.isNotBlank() || messageEditedByUser
        if (hasContent) {
            DavetimPreferences.saveCreateDraft(
                context,
                DavetimPreferences.CreateEventDraft(
                    eventType = eventType,
                    title = title,
                    hostNames = hostNames,
                    venueName = venueName,
                    address = address,
                    invitationMessage = if (messageEditedByUser) invitationMessage else "",
                    startTime = startTime,
                    eventProgram = eventProgram
                )
            )
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.coralAccent,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = extras.coralAccent
    )

    val filteredPresets = remember(eventType, selectedFilterTag) {
        DavetimThemeCatalog.filterPresets(eventType, selectedFilterTag)
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = eventDateMillis)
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

    val previewHosts = hostNames.ifBlank { "İsimler Buraya Gelecek" }
    val liveDraftEvent = DavetimEvent(
        id = "draft",
        title = title.ifBlank {
            if (hostNames.isNotBlank()) "$hostNames $eventType" else "$eventType Taslağı"
        },
        eventType = eventType,
        hostNames = previewHosts,
        eventDate = eventDate,
        eventDateMillis = eventDateMillis,
        startTime = startTime,
        venueName = venueName.ifBlank { "Belirlenecek Mekân" },
        address = address.ifBlank { null },
        mapsUrl = mapsUrl.ifBlank { null },
        invitationMessage = invitationMessage.ifBlank { null },
        contactInfo = contactInfo.ifBlank { null },
        rsvpDeadline = rsvpDeadline.ifBlank { null },
        templateCategory = selectedPreset.name,
        accentColorHex = selectedPreset.accentHex,
        coverImageUri = selectedPreset.coverUriKey,
        fontStyleKey = selectedPreset.defaultFontKey,
        textPlacement = selectedPreset.defaultPlacement,
        eventProgram = eventProgram.ifBlank { null }
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Yeni Organizasyon",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "$eventType • ${atmosphere.moodLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = atmosphere.primaryAccent
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Step Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StepPill(number = "01", label = "Tür", active = true, accent = atmosphere.primaryAccent, modifier = Modifier.weight(1f))
                StepPill(number = "02", label = "Tema", active = true, accent = extras.coralAccent, modifier = Modifier.weight(1f))
                StepPill(number = "03", label = "Detaylar", active = hostNames.isNotBlank() || venueName.isNotBlank(), accent = extras.sageText, modifier = Modifier.weight(1f))
            }

            if (showRestoredNotice) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = atmosphere.softContainer,
                    border = BorderStroke(0.9.dp, atmosphere.borderTint),
                    modifier = Modifier.fillMaxWidth().testTag("create_draft_restored_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Önceki organizasyon taslağınız geri yüklendi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = atmosphere.onSoftContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            DavetimPreferences.clearCreateDraft(context)
                            hostNames = ""
                            title = ""
                            venueName = ""
                            address = ""
                            eventProgram = ""
                            startTime = "19:00"
                            messageEditedByUser = false
                            invitationMessage = DavetimThemeCatalog.defaultMessageForCategory(eventType)
                            showRestoredNotice = false
                        }) {
                            Text("Temizle", color = extras.crimsonText)
                        }
                    }
                }
            } else if (pendingDraftToOffer != null) {
                val offer = pendingDraftToOffer!!
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(0.9.dp, extras.coralAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${offer.eventType} için yarım kalan taslak (${offer.hostNames.ifBlank { offer.venueName }}) var.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            eventType = DavetimCatalog.eventTypes.firstOrNull {
                                it.equals(offer.eventType, ignoreCase = true)
                            } ?: offer.eventType
                            selectedPreset = DavetimThemeCatalog.defaultPresetForCategory(eventType)
                            hostNames = offer.hostNames
                            title = offer.title
                            venueName = offer.venueName
                            address = offer.address
                            eventProgram = offer.eventProgram
                            startTime = offer.startTime.ifBlank { "19:00" }
                            if (offer.invitationMessage.isNotBlank()) {
                                messageEditedByUser = true
                                invitationMessage = offer.invitationMessage
                            }
                            pendingDraftToOffer = null
                            showRestoredNotice = true
                        }) {
                            Text("Yükle", color = extras.coralAccent, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            DavetimPreferences.clearCreateDraft(context)
                            pendingDraftToOffer = null
                        }) {
                            Text("Sil", color = extras.crimsonText)
                        }
                    }
                }
            }

            // Step 1: Category Selector
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "01. etkinlik türü",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GreatVibesFamily,
                            fontSize = 20.sp
                        ),
                        color = atmosphere.primaryAccent
                    )
                    Text(
                        text = "Etkinlik Türünü Seçin",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Seçiminize göre tema koleksiyonu, fotoğraf atmosferi ve davetiye dili otomatik güncellenir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DavetimCatalog.eventTypes.forEach { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = {
                                    eventType = type
                                    selectedPreset = DavetimThemeCatalog.defaultPresetForCategory(type)
                                    selectedFilterTag = ThemeFilterTags.ALL
                                    if (!messageEditedByUser) {
                                        invitationMessage = DavetimThemeCatalog.defaultMessageForCategory(type)
                                    }
                                },
                                label = { Text(type) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }

            // Step 2: Visual Theme Collection
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "02. tema koleksiyonu",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GreatVibesFamily,
                                    fontSize = 20.sp
                                ),
                                color = extras.coralAccent
                            )
                            Text(
                                text = "Etkinliğe Özel Taslaklar",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = atmosphere.softContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = selectedPreset.artConceptTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = atmosphere.primaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ThemeFilterTags.chips) { tag ->
                            FilterChip(
                                selected = selectedFilterTag == tag,
                                onClick = { selectedFilterTag = tag },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = atmosphere.primaryAccent,
                                    selectedLabelColor = Color.White,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredPresets, key = { it.id }) { preset ->
                            val chosen = preset.id == selectedPreset.id
                            Surface(
                                modifier = Modifier
                                    .width(172.dp)
                                    .height(148.dp)
                                    .clickable { selectedPreset = preset }
                                    .testTag("create_theme_${preset.id}"),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (chosen) 2.2.dp else 0.9.dp,
                                    color = if (chosen) extras.coralAccent else extras.cardBorder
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
                                    if (chosen) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Seçili",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(22.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "${preset.badgeEmoji} ${preset.name}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFEFE4DC),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Preview Snapshot
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Canlı Davetiye Önizlemesi",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                InvitationCardPreview(event = liveDraftEvent)
            }

            // Step 3: Event & Venue Details
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "03. detaylar & mekân",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = GreatVibesFamily,
                            fontSize = 20.sp
                        ),
                        color = extras.coralAccent
                    )
                    Text(
                        text = "Etkinlik ve Mekân Bilgileri",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = hostNames,
                        onValueChange = { hostNames = it },
                        label = { Text("Organizasyon Sahipleri / İsimler *") },
                        placeholder = { Text("Örn: Elif & Mert") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("create_host_names_input")
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Davet Başlığı") },
                        placeholder = { Text("Örn: Elif & Mert $eventType") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("create_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            border = BorderStroke(1.dp, extras.cardBorder),
                            modifier = Modifier.weight(1.4f).height(56.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = extras.coralAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = eventDate,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text("Saat *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = venueName,
                        onValueChange = { venueName = it },
                        label = { Text("Mekân Adı *") },
                        placeholder = { Text("Örn: Saklı Bahçe Davet Alanı") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("create_venue_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Açık Adres") },
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = mapsUrl,
                        onValueChange = { mapsUrl = it },
                        label = { Text("Google Maps Konum Bağlantısı (Opsiyonel)") },
                        placeholder = { Text("https://maps.google.com/...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    VenueMapCard(
                        venueName = venueName,
                        address = address,
                        mapsUrl = mapsUrl,
                        allowMapPinSelection = true,
                        onOpenExternalMaps = {
                            QrAndMediaUtils.openGoogleMapsDirections(context, liveDraftEvent)
                        },
                        onLocationPicked = { _, _, resolvedAddr, pickedUrl ->
                            mapsUrl = pickedUrl
                            if (address.isBlank() && !resolvedAddr.isNullOrBlank()) {
                                address = resolvedAddr
                            }
                        }
                    )

                    OutlinedTextField(
                        value = invitationMessage,
                        onValueChange = {
                            messageEditedByUser = true
                            invitationMessage = it
                        },
                        label = { Text("Davet Mesajı") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = eventProgram,
                        onValueChange = { eventProgram = it },
                        label = { Text("Etkinlik Akışı / Program (Opsiyonel)") },
                        placeholder = { Text("Örn: 19:00 Karşılama • 20:00 Kutlama • 21:00 Akşam Yemeği") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = contactInfo,
                            onValueChange = { contactInfo = it },
                            label = { Text("İletişim") },
                            placeholder = { Text("05xx...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rsvpDeadline,
                            onValueChange = { rsvpDeadline = it },
                            label = { Text("LCV Son Tarih") },
                            placeholder = { Text("1 Haziran") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!validationError.isNullOrBlank()) {
                Text(validationError!!, color = extras.crimsonText, style = MaterialTheme.typography.bodyMedium)
            }

            EditorialPrimaryButton(
                onClick = {
                    if (hostNames.isBlank() || venueName.isBlank()) {
                        validationError = "Lütfen organizasyon sahipleri ve mekân adı alanlarını doldurun."
                        return@EditorialPrimaryButton
                    }
                    val finalTitle = title.ifBlank { "$hostNames $eventType" }
                    DavetimPreferences.clearCreateDraft(context)
                    onCreateSubmit(
                        finalTitle,
                        eventType,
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
                        selectedPreset.name,
                        selectedPreset.accentHex,
                        selectedPreset.coverUriKey,
                        selectedPreset.defaultFontKey,
                        selectedPreset.defaultPlacement,
                        eventProgram.ifBlank { null }
                    )
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_event_submit_button")
            ) {
                Text("Organizasyonu & Davetiyeyi Oluştur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StepPill(
    number: String,
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val extras = DavetimThemeExtras.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, if (active) accent.copy(alpha = 0.55f) else extras.cardBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
