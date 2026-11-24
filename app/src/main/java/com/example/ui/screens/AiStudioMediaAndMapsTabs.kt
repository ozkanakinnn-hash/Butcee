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
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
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

    var imagePrompt by remember {
        mutableStateOf(
            "Şampanya ve krem tonlarında romantik çiçek aranjmanlı düğün davetiyesi kapak illüstrasyonu, yumuşak gün batımı ışığı, zarif altın detaylar."
        )
    }
    var selectedAspect by remember { mutableStateOf(AiImageAspectOption.PORTRAIT_3_4) }
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceLabel by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    QrAndMediaUtils.decodeBitmapFromUriOrPreset(context, uri.toString(), 1024)
                }
                if (decoded != null) {
                    sourceBitmap = decoded
                    sourceLabel = "Galeriden seçilen fotoğraf"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = DeepGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AI Görsel Üret & Düzenle",
                            style = MaterialTheme.typography.titleMedium,
                            color = EspressoDark
                        )
                        Text(
                            text = "Model: gemini-nano-banana-2.1 (Blaze plan gerektirir)",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepGold
                        )
                    }
                }

                // Source image controls (optional editing mode)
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("ai_image_pick_source_button")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Düzenlenecek Fotoğraf", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (!activeEvent?.coverImageUri.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                val coverUri = activeEvent?.coverImageUri ?: return@OutlinedButton
                                scope.launch {
                                    val decoded = withContext(Dispatchers.IO) {
                                        QrAndMediaUtils.decodeBitmapFromUriOrPreset(context, coverUri, 1024)
                                    }
                                    if (decoded != null) {
                                        sourceBitmap = decoded
                                        sourceLabel = "Aktif davetiye kapağı"
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mevcut Kapağı Düzenle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                sourceBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ChampagneSurface,
                        border = BorderStroke(1.dp, ChampagneBorder),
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
                                    .border(1.dp, WarmGold, RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Görsel Düzenleme Modu", style = MaterialTheme.typography.labelLarge, color = EspressoDark)
                                Text(sourceLabel ?: "Kaynak görsel seçili", style = MaterialTheme.typography.bodySmall, color = TaupeMuted)
                            }
                            IconButton(
                                onClick = {
                                    sourceBitmap = null
                                    sourceLabel = null
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Kaynak görseli kaldır", tint = ErrorCrimson)
                            }
                        }
                    }
                }

                Text("En Boy Oranı", style = MaterialTheme.typography.labelLarge, color = TaupeMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AiImageAspectOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedAspect == option,
                            onClick = { selectedAspect = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarmGold,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "Şampanya altın çiçekli kapak",
                        "Arka plana sıcak mum ışığı ekle",
                        "Minimalist masa menüsü kartı"
                    ).forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                imagePrompt = when (preset) {
                                    "Arka plana sıcak mum ışığı ekle" ->
                                        "Mevcut görseldeki kişileri ve kompozisyonu koruyarak arka plana romantik sıcak mum ışığı ve şampanya altın bokeh ekle."
                                    "Minimalist masa menüsü kartı" ->
                                        "Krem kâğıt dokusu üzerinde ince altın çerçeveli minimalist düğün masa numarası ve çiçek detayı."
                                    else ->
                                        "Şampanya ve krem tonlarında romantik beyaz gül aranjmanlı zarif davetiye kapak görseli."
                                }
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = imagePrompt,
                    onValueChange = { imagePrompt = it },
                    minLines = 3,
                    label = {
                        Text(if (sourceBitmap == null) "Üretilecek Görseli Tarif Edin" else "Düzenleme Talimatı")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt_input")
                )

                Button(
                    onClick = { onGenerateOrEdit(imagePrompt, sourceBitmap, selectedAspect) },
                    enabled = imagePrompt.isNotBlank() && aiImageState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_image_generate_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (sourceBitmap == null) "Görsel Oluştur" else "Fotoğrafı Düzenle")
                }
            }
        }

        when (val state = aiImageState) {
            is UiState.Loading -> Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ChampagneSurface),
                border = BorderStroke(1.dp, ChampagneBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = WarmGold)
                    Text(
                        text = "Görsel sentezleniyor (30–60 saniye sürebilir)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EspressoDark
                    )
                }
            }

            is UiState.Error -> Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("ai_image_error_banner")
            ) {
                Text(
                    text = state.message,
                    color = ErrorCrimson,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }

            is UiState.Success -> {
                val generatedBitmap = state.data
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                    border = BorderStroke(1.5.dp, WarmGold),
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
                                .background(ChampagneSurface)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    sourceBitmap = generatedBitmap
                                    sourceLabel = "Son üretilen görsel"
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Üzerinde Düzenle", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Paylaş")
                            }
                        }

                        if (activeEvent != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onApplyAsCover(activeEvent, generatedBitmap) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SageSuccess),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("ai_image_apply_cover_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Kapak Yap", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onSaveToAlbum(activeEvent, generatedBitmap, imagePrompt) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("ai_image_save_album_button")
                                ) {
                                    Icon(Icons.Filled.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Albüme Ekle", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    var query by remember(activeEvent?.id) {
        mutableStateOf(
            if (activeEvent != null) {
                "İstanbul'da ${activeEvent.eventType.lowercase()} için ulaşımı kolay, şık ve ferah davet mekânları öner"
            } else {
                "İstanbul Boğaz manzaralı kır düğünü ve nişan mekânları"
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = DeepGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Google Maps Verisiyle Mekân Keşfi",
                            style = MaterialTheme.typography.titleMedium,
                            color = EspressoDark
                        )
                        Text(
                            text = "Gemini + Google Maps Grounding",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepGold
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
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    minLines = 2,
                    label = { Text("Şehir, ilçe veya mekân konsepti") },
                    modifier = Modifier.fillMaxWidth().testTag("maps_grounding_query_input")
                )

                Button(
                    onClick = { onSearchVenues(query) },
                    enabled = query.isNotBlank() && venueSearchState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                    shape = RoundedCornerShape(14.dp),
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
                CircularProgressIndicator(color = WarmGold)
            }

            is UiState.Error -> Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    color = ErrorCrimson,
                    modifier = Modifier.padding(14.dp)
                )
            }

            is UiState.Success -> {
                val res = state.data
                if (res.summaryText.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                        border = BorderStroke(1.dp, ChampagneBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Gemini Mekân Önerileri",
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepGold
                            )
                            Text(
                                text = res.summaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = EspressoDark
                            )
                        }
                    }
                }

                if (res.places.isNotEmpty()) {
                    Text(
                        text = "Google Haritalar Doğrulanmış Kaynaklar (${res.places.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = EspressoDark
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
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ChampagneSurface),
        border = BorderStroke(1.dp, ChampagneBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = DeepGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = place.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = EspressoDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenMaps,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Haritada Aç", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onApplyVenue != null && activeEvent != null) {
                    TextButton(
                        onClick = onApplyVenue,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Mekân Olarak Seç",
                            color = DeepGold,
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
