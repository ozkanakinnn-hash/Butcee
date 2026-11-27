package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiConceptConsultationResult
import com.example.data.model.DavetimEvent
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.CuratedConceptSpec
import com.example.util.DavetimPreferences
import com.example.util.Stage3PlanningEngines

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConceptConsultantScreen(
    event: DavetimEvent?,
    aiConceptState: UiState<AiConceptConsultationResult>?,
    onBack: () -> Unit,
    onGenerateAiConcept: (event: DavetimEvent, styleBrief: String) -> Unit,
    onApplyCuratedConcept: (event: DavetimEvent, concept: CuratedConceptSpec) -> Unit,
    onApplyAiConcept: (event: DavetimEvent, result: AiConceptConsultationResult) -> Unit,
    onOpenInvitationStudio: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }

    var styleBrief by remember(event?.id) { mutableStateOf("") }
    var onlyMatchingCategory by remember { mutableStateOf(false) }

    val appliedRecord = remember(event?.id, event?.templateCategory, event?.accentColorHex) {
        if (event != null) DavetimPreferences.getAppliedConcept(context, event.id) else null
    }

    val curatedList = remember(event?.eventType, onlyMatchingCategory) {
        val ordered = Stage3PlanningEngines.conceptsForEventType(event?.eventType)
        if (onlyMatchingCategory && event != null) {
            val matching = ordered.filter { spec ->
                spec.suitableCategories.any { it.equals(event.eventType, ignoreCase = true) }
            }
            matching.ifEmpty { ordered }
        } else {
            ordered
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Konsept & Dekorasyon",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (event != null) {
                            Text(
                                text = "${event.title} • ${event.eventType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = atmosphere.primaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.Palette,
                    title = "Aktif Organizasyon Yok",
                    subtitle = "Konsept ve dekorasyon önerileri için önce bir organizasyon seçin veya oluşturun."
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (appliedRecord != null) {
                item {
                    EditorialCard(
                        shape = RoundedCornerShape(22.dp),
                        borderColor = extras.sageText.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("applied_concept_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = extras.sageText)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Aktif Konsept: ${appliedRecord.conceptTitle}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                PaletteSwatchesRow(hexes = appliedRecord.paletteHexes)
                            }
                            Text(
                                text = "Masa: ${appliedRecord.tableStyling}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenInvitationStudio,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Davetiye Stüdyosunda Gör")
                            }
                        }
                    }
                }
            }

            // Gemini AI Concept Generator Card
            item {
                EditorialCard(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = extras.coralAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AI Sanat Yönetmeni Konsept Tasarla",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Mevsim, mekân tipi (bahçe, teras, salon) veya hayal ettiğiniz renk/mood detaylarını yazın; masa, çiçek, ışık ve davetiye dili sizin için uyumlansın.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Yaz akşamı bahçe & sıcak mum ışığı",
                                "Bohem keten, kuru çiçek & gün batımı",
                                "Şık otel balosu & şampanya gold",
                                "Minimal kırık beyaz & modern cam"
                            ).forEach { chip ->
                                FilterChip(
                                    selected = styleBrief == chip,
                                    onClick = { styleBrief = chip },
                                    label = { Text(chip, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = extras.coralAccent,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = styleBrief,
                            onValueChange = { styleBrief = it },
                            label = { Text("Konsept, mevsim ve tarz notunuz") },
                            placeholder = { Text("Örn: Eylül akşamı Boğaz terası, zeytin dalları ve fildişi...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = extras.coralAccent,
                                unfocusedBorderColor = extras.cardBorder,
                                cursorColor = extras.coralAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("concept_ai_brief_input")
                        )

                        EditorialPrimaryButton(
                            onClick = { onGenerateAiConcept(event, styleBrief) },
                            enabled = aiConceptState !is UiState.Loading,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_ai_concept_button")
                        ) {
                            if (aiConceptState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Konsept Tasarlanıyor...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Özel Konsept Önerisi Üret")
                            }
                        }

                        when (aiConceptState) {
                            is UiState.Error -> {
                                Text(
                                    text = aiConceptState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.crimsonText
                                )
                            }
                            is UiState.Success -> {
                                val res = aiConceptState.data
                                HorizontalDivider(color = extras.cardBorder)
                                AiConceptResultCard(
                                    result = res,
                                    onApply = { onApplyAiConcept(event, res) }
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            // Curated Editorial Concept Presets Section Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kürasyon Konsept Koleksiyonu",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${curatedList.size} hazır editoryal dekorasyon ve palet önerisi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = onlyMatchingCategory,
                        onClick = { onlyMatchingCategory = !onlyMatchingCategory },
                        label = { Text(event.eventType, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extras.coralAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            items(curatedList, key = { it.id }) { spec ->
                val isCurrentTemplate = event.templateCategory.equals(spec.templateCategory, ignoreCase = true)
                CuratedConceptCard(
                    spec = spec,
                    isApplied = isCurrentTemplate || appliedRecord?.conceptTitle == spec.title,
                    onApply = { onApplyCuratedConcept(event, spec) }
                )
            }
        }
    }
}

@Composable
private fun AiConceptResultCard(
    result: AiConceptConsultationResult,
    onApply: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, extras.coralAccent.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_concept_result_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = result.conceptName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PaletteSwatchesRow(hexes = result.paletteHexes)
            }
            Text(
                text = result.moodSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ConceptDetailRow(Icons.Filled.TableRestaurant, "Masa & Örtü", result.tableStyling)
            ConceptDetailRow(Icons.Filled.LocalFlorist, "Çiçek & Aranjman", result.floralSuggestion)
            ConceptDetailRow(Icons.Filled.Lightbulb, "Işık & Atmosfer", result.lightingAtmosphere)
            ConceptDetailRow(Icons.Filled.MailOutline, "Davetiye Stili", result.invitationStyleTip)
            ConceptDetailRow(Icons.Filled.PhotoCamera, "Fotoğraf Köşesi", result.photoCornerIdea)

            EditorialPrimaryButton(
                onClick = onApply,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_ai_concept_button")
            ) {
                Text("Bu Konsepti Etkinliğe Uygula (${result.recommendedTemplate})")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CuratedConceptCard(
    spec: CuratedConceptSpec,
    isApplied: Boolean,
    onApply: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    EditorialCard(
        shape = RoundedCornerShape(22.dp),
        borderColor = if (isApplied) extras.sageText else extras.cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("curated_concept_${spec.id}")
    ) {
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
                        text = spec.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = spec.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                PaletteSwatchesRow(hexes = spec.paletteHexes)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                spec.suitableCategories.forEach { cat ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = extras.cardBorder.copy(alpha = 0.7f))

            ConceptDetailRow(Icons.Filled.TableRestaurant, "Masa & Tekstil", spec.tableLinenStyle)
            ConceptDetailRow(Icons.Filled.LocalFlorist, "Çiçek & Aranjman", spec.floralArrangement)
            ConceptDetailRow(Icons.Filled.Lightbulb, "Işıklandırma", spec.lightingMood)
            ConceptDetailRow(Icons.Filled.MailOutline, "Davetiye Detayı", spec.invitationPaperTip)
            ConceptDetailRow(Icons.Filled.PhotoCamera, "Fotoğraf Köşesi", spec.photoBackdropIdea)

            EditorialPrimaryButton(
                onClick = onApply,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_concept_${spec.id}")
            ) {
                Text(if (isApplied) "Etkinliğe Tekrar Uygula" else "Etkinliğe Uygula")
            }
        }
    }
}

@Composable
private fun ConceptDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    if (value.isBlank()) return
    val extras = DavetimThemeExtras.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extras.coralAccent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PaletteSwatchesRow(hexes: List<String>) {
    val extras = DavetimThemeExtras.colors
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        hexes.take(4).forEach { hex ->
            val color = remember(hex) {
                runCatching { Color(android.graphics.Color.parseColor(hex)) }
                    .getOrDefault(extras.coralAccent)
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, extras.cardBorder, CircleShape)
            )
        }
    }
}
