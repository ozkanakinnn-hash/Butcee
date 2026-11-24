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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEventScreen(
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
    var eventType by remember { mutableStateOf("Düğün") }
    var selectedPreset by remember { mutableStateOf(DavetimThemeCatalog.defaultPresetForCategory("Düğün")) }
    var selectedFilterTag by remember { mutableStateOf(ThemeFilterTags.ALL) }
    var hostNames by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var eventDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 86_400_000L) }
    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy", Locale("tr", "TR")) }
    var eventDate by remember { mutableStateOf(dateFormat.format(Date(eventDateMillis))) }
    var showDatePicker by remember { mutableStateOf(false) }

    var startTime by remember { mutableStateOf("19:00") }
    var venueName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var mapsUrl by remember { mutableStateOf("") }
    var messageEditedByUser by remember { mutableStateOf(false) }
    var invitationMessage by remember {
        mutableStateOf(DavetimThemeCatalog.defaultMessageForCategory("Düğün"))
    }
    var eventProgram by remember { mutableStateOf("") }
    var contactInfo by remember { mutableStateOf("") }
    var rsvpDeadline by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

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

    val liveDraftEvent = DavetimEvent(
        id = "draft",
        title = title.ifBlank { "${hostNames.ifBlank { "Zeynep & Ahmet" }} $eventType" },
        eventType = eventType,
        hostNames = hostNames.ifBlank { "Zeynep & Ahmet" },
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
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("Yeni Organizasyon Oluştur") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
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
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Step 1: 14 Event Categories
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1. Etkinlik Türünü Seçin", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                    Text(
                        text = "Seçtiğiniz etkinlik türüne göre fotoğraf kütüphanesi, tipografi ve renk paleti otomatik olarak güncellenir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeMuted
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
                                    selectedContainerColor = WarmGold,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Step 2: Visual Theme Collection for Selected Category + 11 Style Filters
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                border = BorderStroke(1.dp, ChampagneBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("2. Etkinliğe Özel Tema Koleksiyonu", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
                        Surface(
                            color = ChampagneSurface,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = selectedPreset.artConceptTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                                    selectedContainerColor = DeepGold,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredPresets, key = { it.id }) { preset ->
                            val chosen = preset.id == selectedPreset.id
                            Card(
                                modifier = Modifier
                                    .width(172.dp)
                                    .height(142.dp)
                                    .clickable { selectedPreset = preset }
                                    .testTag("create_theme_${preset.id}"),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (chosen) 2.5.dp else 1.dp,
                                    color = if (chosen) WarmGold else ChampagneBorder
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
                                            tint = Color(0xFFE8C67D),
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
                                            color = Color(0xFFE7D8C5),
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
            Text("Canlı Davetiye Önizlemesi", style = MaterialTheme.typography.titleMedium, color = EspressoDark)
            InvitationCardPreview(event = liveDraftEvent)

            // Step 3: Event & Venue Details
            Text("3. Etkinlik ve Mekân Bilgileri", style = MaterialTheme.typography.titleMedium, color = EspressoDark)

            OutlinedTextField(
                value = hostNames,
                onValueChange = { hostNames = it },
                label = { Text("Organizasyon Sahipleri / İsimler *") },
                placeholder = { Text("Örn: Zeynep & Ahmet") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_host_names_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Davet Başlığı") },
                placeholder = { Text("Örn: Zeynep & Ahmet $eventType") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.4f).height(56.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(eventDate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Saat *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = venueName,
                onValueChange = { venueName = it },
                label = { Text("Mekân Adı *") },
                placeholder = { Text("Örn: Saklı Bahçe Davet Alanı") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_venue_input")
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
                label = { Text("Google Maps Konum Bağlantısı (Opsiyonel)") },
                placeholder = { Text("https://maps.google.com/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            VenueMapCard(
                venueName = venueName,
                address = address,
                mapsUrl = mapsUrl,
                allowMapPinSelection = true,
                onOpenExternalMaps = {},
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
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = eventProgram,
                onValueChange = { eventProgram = it },
                label = { Text("Etkinlik Akışı / Program (Opsiyonel)") },
                placeholder = { Text("Örn: 19:00 Karşılama • 20:00 Nikâh • 21:00 Akşam Yemeği") },
                minLines = 2,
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
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rsvpDeadline,
                    onValueChange = { rsvpDeadline = it },
                    label = { Text("LCV Son Tarih") },
                    placeholder = { Text("1 Haziran") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!validationError.isNullOrBlank()) {
                Text(validationError!!, color = ErrorCrimson, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    if (hostNames.isBlank() || venueName.isBlank()) {
                        validationError = "Lütfen organizasyon sahipleri ve mekân adı alanlarını doldurun."
                        return@Button
                    }
                    val finalTitle = title.ifBlank { "$hostNames $eventType" }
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
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_event_submit_button")
            ) {
                Text("Organizasyonu & Davetiyeyi Oluştur", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
