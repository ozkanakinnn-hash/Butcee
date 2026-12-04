package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiImageAspectOption
import com.example.data.ai.AiMapGroundingPlace
import com.example.data.ai.AiVenueGroundingResult
import com.example.data.model.DavetimEvent
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.QrAndMediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiImageStudioTab(
    activeEvent: DavetimEvent?,
    aiImageState: UiState<Bitmap>?,
    onGenerateOrEdit: (prompt: String, sourceBitmap: Bitmap?, aspectOption: AiImageAspectOption) -> Unit,
    onApplyAsCover: (DavetimEvent, Bitmap) -> Unit,
    onSaveToAlbum: (DavetimEvent, Bitmap, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = DavetimThemeExtras.colors

    val defaultGenPrompt =
        "Şampanya ve krem tonlarında romantik çiçek aranjmanlı düğün davetiyesi kapak illüstrasyonu, yumuşak gün batımı ışığı, zarif altın detaylar."
    val defaultEditPrompt =
        "Seçili fotoğraftaki kişileri ve ana kompozisyonu koruyarak arka plana sıcak gün batımı ışığı ve zarif şampanya tonları ekle."

    var imagePrompt by remember { mutableStateOf(defaultGenPrompt) }
    var selectedAspect by remember { mutableStateOf(AiImageAspectOption.PORTRAIT_3_4) }
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceLabel by remember { mutableStateOf<String?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.coralDeep,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = extras.coralAccent
    )

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeError = null
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    QrAndMediaUtils.decodeBitmapFromUriOrPreset(context, uri.toString(), 1024)
                }
                if (decoded != null) {
                    sourceBitmap = decoded
                    sourceLabel = "Galeriden seçilen fotoğraf (${decoded.width}x${decoded.height})"
                    if (imagePrompt.isBlank() || imagePrompt == defaultGenPrompt) {
                        imagePrompt = defaultEditPrompt
                    }
                } else {
                    decodeError = "Seçilen fotoğraf okunamadı. Lütfen PNG/JPEG formatında başka bir görsel seçin."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EditorialCard(shape = RoundedCornerShape(22.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = extras.coralAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AI Görsel Üret & Fotoğraf Editörü",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gemini Görsel Sentezi ve Fotoğraf Düzenleme",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.coralDeep
                        )
                    }
                }

                // Source image controls (editing mode)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, extras.cardBorder),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).testTag("ai_image_pick_source_button")
                    ) {
                        Icon(
                            Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            tint = extras.coralAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Fotoğraf Seç",
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (activeEvent != null) {
                        OutlinedButton(
                            onClick = {
                                val resolvedCover = activeEvent.coverImageUri?.takeIf { it.isNotBlank() }
                                    ?: DavetimThemeCatalog.resolvePreset(
                                        activeEvent.templateCategory,
                                        activeEvent.eventType
                                    ).coverUriKey
                                decodeError = null
                                scope.launch {
                                    val decoded = withContext(Dispatchers.IO) {
                                        QrAndMediaUtils.decodeBitmapFromUriOrPreset(context, resolvedCover, 1024)
                                    }
                                    if (decoded != null) {
                                        sourceBitmap = decoded
                                        sourceLabel = "Aktif davetiye kapağı (${activeEvent.eventType})"
                                        if (imagePrompt.isBlank() || imagePrompt == defaultGenPrompt) {
                                            imagePrompt = defaultEditPrompt
                                        }
                                    } else {
                                        decodeError = "Aktif etkinlik kapağı düzenleme için yüklenemedi."
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, extras.cardBorder),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).testTag("ai_image_use_cover_button")
                        ) {
                            Text(
                                text = "Aktif Kapağı Düzenle",
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!decodeError.isNullOrBlank()) {
                    Surface(
                        color = extras.crimsonContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = decodeError!!,
                            color = extras.crimsonText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                sourceBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extras.coralAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Kaynak görsel",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, extras.coralAccent, RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fotoğraf Düzenleme Modu Aktif",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = sourceLabel ?: "Kaynak görsel seçili",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    sourceBitmap = null
                                    sourceLabel = null
                                    decodeError = null
                                    if (imagePrompt == defaultEditPrompt) {
                                        imagePrompt = defaultGenPrompt
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Kaynak görseli kaldır", tint = extras.crimsonText)
                            }
                        }
                    }
                }

                Text(
                    text = "En Boy Oranı",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AiImageAspectOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedAspect == option,
                            onClick = { selectedAspect = option },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }

                val quickPresets = if (sourceBitmap != null) {
                    listOf(
                        "Altın saat ışığı & bokeh ekle" to
                            "Fotoğraftaki kişileri ve yüzleri değiştirmeden arka plana sıcak gün batımı ışığı, zarif altın bokeh parıltıları ve yumuşak sinematik tonlar ekle.",
                        "Çiçekli romantik arka plan" to
                            "Öndeki kişileri koruyarak arka planı krem ve pudra güllerle süslü zarif bir bahçe davet alanına dönüştür.",
                        "Stüdyo portre retuşu" to
                            "Fotoğraftaki kişileri koruyarak ışığı dengele, renkleri canlandır ve temiz profesyonel bir davetiye portresi görünümü ver."
                    )
                } else {
                    listOf(
                        "Şampanya altın çiçekli kapak" to
                            "Şampanya ve krem tonlarında romantik beyaz gül aranjmanlı zarif davetiye kapak görseli.",
                        "Bahçe & gün batımı daveti" to
                            "Gün batımında peri ışıkları ve beyaz çiçeklerle süslenmiş açık hava davet alanı fotoğrafı.",
                        "Minimalist masa menüsü kartı" to
                            "Krem kâğıt dokusu üzerinde ince altın çerçeveli minimalist düğün masa numarası ve çiçek detayı."
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickPresets.forEach { (chipLabel, fullPrompt) ->
                        FilterChip(
                            selected = imagePrompt == fullPrompt,
                            onClick = { imagePrompt = fullPrompt },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralDeep,
                                selectedLabelColor = Color.White,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = imagePrompt,
                    onValueChange = { imagePrompt = it },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    label = {
                        Text(if (sourceBitmap == null) "Üretilecek Görseli Tarif Edin" else "Fotoğraf Düzenleme Talimatı")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt_input")
                )

                Button(
                    onClick = { onGenerateOrEdit(imagePrompt, sourceBitmap, selectedAspect) },
                    enabled = imagePrompt.isNotBlank() && aiImageState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_image_generate_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (sourceBitmap == null) "Görsel Oluştur" else "Fotoğrafı AI ile Düzenle")
                }
            }
        }

        when (val state = aiImageState) {
            is UiState.Loading -> EditorialCard(
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = extras.coralAccent)
                    Text(
                        text = if (sourceBitmap == null) {
                            "Görsel sentezleniyor (30–60 saniye sürebilir)..."
                        } else {
                            "Fotoğraf yapay zekâ ile düzenleniyor..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            is UiState.Error -> Surface(
                color = extras.crimsonContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("ai_image_error_banner")
            ) {
                Text(
                    text = state.message,
                    color = extras.crimsonText,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }

            is UiState.Success -> {
                val generatedBitmap = state.data
                EditorialCard(
                    shape = RoundedCornerShape(22.dp),
                    borderColor = extras.coralAccent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = generatedBitmap.asImageBitmap(),
                            contentDescription = "Gemini tarafından üretilen görsel",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    sourceBitmap = generatedBitmap
                                    sourceLabel = "Son üretilen görsel"
                                    if (imagePrompt == defaultGenPrompt) {
                                        imagePrompt = defaultEditPrompt
                                    }
                                },
                                border = BorderStroke(1.dp, extras.cardBorder),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Üzerinde Düzenle",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    QrAndMediaUtils.saveAndShareBitmap(
                                        context = context,
                                        bitmap = generatedBitmap,
                                        fileName = "davetim_ai_${System.currentTimeMillis()}.png",
                                        shareTitle = "DAVETİM AI Görseli"
                                    )
                                },
                                border = BorderStroke(1.dp, extras.cardBorder),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Paylaş", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        if (activeEvent != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onApplyAsCover(activeEvent, generatedBitmap) },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.sageText, contentColor = Color.White),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f).testTag("ai_image_apply_cover_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Kapak Yap", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onSaveToAlbum(activeEvent, generatedBitmap, imagePrompt) },
                                    border = BorderStroke(1.dp, extras.cardBorder),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f).testTag("ai_image_save_album_button")
                                ) {
                                    Icon(Icons.Filled.Collections, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Albüme Ekle", color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            null -> {}
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMapsDiscoveryTab(
    activeEvent: DavetimEvent?,
    venueSearchState: UiState<AiVenueGroundingResult>?,
    onSearchVenues: (String) -> Unit,
    onApplyVenueToEvent: (DavetimEvent, String, String?) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    var query by remember(activeEvent?.id) {
        mutableStateOf(
            if (activeEvent != null) {
                "İstanbul'da ${activeEvent.eventType.lowercase()} için ulaşımı kolay, şık ve ferah davet mekânları öner"
            } else {
                "İstanbul Boğaz manzaralı kır düğünü ve nişan mekânları"
            }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.coralDeep,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = extras.coralAccent
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EditorialCard(shape = RoundedCornerShape(22.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = extras.coralAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Google Maps Verisiyle Mekân Keşfi",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gemini + Google Maps Grounding",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.coralDeep
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "Beşiktaş & Ortaköy davet mekânları",
                        "Kadıköy 150 kişilik nişan salonları",
                        "Ankara Gölbaşı kır düğünü alanları",
                        "İzmir Urla butik düğün bahçeleri"
                    ).forEach { suggestion ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                query = suggestion
                                onSearchVenues(suggestion)
                            },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    suggestion,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    minLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    label = { Text("Şehir, ilçe veya mekân konsepti") },
                    modifier = Modifier.fillMaxWidth().testTag("maps_grounding_query_input")
                )

                Button(
                    onClick = { onSearchVenues(query) },
                    enabled = query.isNotBlank() && venueSearchState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("maps_grounding_search_button")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google Haritalar ile Mekân Ara")
                }
            }
        }

        when (val state = venueSearchState) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = extras.coralAccent)
            }

            is UiState.Error -> Surface(
                color = extras.crimsonContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    color = extras.crimsonText,
                    modifier = Modifier.padding(14.dp)
                )
            }

            is UiState.Success -> {
                val res = state.data
                if (res.summaryText.isNotBlank()) {
                    EditorialCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Gemini Mekân Önerileri",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extras.coralDeep
                            )
                            Text(
                                text = res.summaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (res.places.isNotEmpty()) {
                    Text(
                        text = "Google Haritalar Doğrulanmış Kaynaklar (${res.places.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    res.places.forEach { place ->
                        GroundedPlaceAttributionCard(
                            place = place,
                            activeEvent = activeEvent,
                            onOpenMaps = {
                                val target = place.uri?.takeIf { it.isNotBlank() }
                                    ?: "https://maps.google.com/?q=${Uri.encode(place.title)}"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                            },
                            onApplyVenue = if (activeEvent != null) {
                                { onApplyVenueToEvent(activeEvent, place.title, place.uri) }
                            } else null
                        )
                    }
                }
            }

            null -> {}
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}

@Composable
fun GroundedPlaceAttributionCard(
    place: AiMapGroundingPlace,
    activeEvent: DavetimEvent?,
    onOpenMaps: () -> Unit,
    onApplyVenue: (() -> Unit)?
) {
    val extras = DavetimThemeExtras.colors
    EditorialCard(
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = place.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenMaps,
                    border = BorderStroke(1.dp, extras.cardBorder),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Directions, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Haritada Aç",
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onApplyVenue != null && activeEvent != null) {
                    TextButton(
                        onClick = onApplyVenue,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Mekân Olarak Seç",
                            color = extras.coralAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
