package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.signOut
import com.example.data.ai.AiActionProposal
import com.example.data.ai.AiAssistantRole
import com.example.data.ai.AiChatModelOption
import com.example.data.ai.AiImageAspectOption
import com.example.data.ai.AiInvitationDesignResult
import com.example.data.ai.AiMapGroundingPlace
import com.example.data.ai.AiProposalStatus
import com.example.data.ai.AiVenueGroundingResult
import com.example.data.model.AiPersonalizationProfile
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.SubscriptionPackage
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EditorialCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.ui.viewmodel.AssistantChatMessage
import com.example.ui.viewmodel.AssistantErrorState
import com.example.util.AttendedEventSummary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    activeEvent: DavetimEvent?,
    allEvents: List<DavetimEvent> = emptyList(),
    aiInvitationState: UiState<AiInvitationDesignResult>?,
    assistantMessages: List<AssistantChatMessage>,
    streamingText: String?,
    streamingPlaces: List<AiMapGroundingPlace>,
    isAssistantBusy: Boolean,
    assistantError: AssistantErrorState? = null,
    selectedChatModel: AiChatModelOption,
    selectedAssistantRole: AiAssistantRole,
    useMapsGroundingInChat: Boolean,
    aiImageState: UiState<Bitmap>?,
    venueSearchState: UiState<AiVenueGroundingResult>?,
    onBack: () -> Unit,
    onSelectEvent: (String) -> Unit = {},
    onGenerateInvitation: (String) -> Unit,
    onApplyInvitationDesign: (DavetimEvent, AiInvitationDesignResult) -> Unit,
    onSelectChatModel: (AiChatModelOption) -> Unit,
    onSelectAssistantRole: (AiAssistantRole) -> Unit,
    onToggleMapsGroundingInChat: (Boolean) -> Unit,
    onClearChat: () -> Unit,
    onAskAssistant: (String) -> Unit,
    onRetryAssistant: () -> Unit = {},
    onConfirmProposal: (messageId: String, proposalId: String) -> Unit = { _, _ -> },
    onDismissProposal: (messageId: String, proposalId: String) -> Unit = { _, _ -> },
    onGenerateOrEditImage: (String, Bitmap?, AiImageAspectOption) -> Unit,
    onApplyGeneratedCover: (DavetimEvent, Bitmap) -> Unit,
    onSaveGeneratedToAlbum: (DavetimEvent, Bitmap, String) -> Unit,
    onSearchVenuesWithMaps: (String) -> Unit,
    onApplyGroundedVenue: (DavetimEvent, String, String?) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(activeEvent?.eventType, extras.isDark) {
        categoryAtmosphereFor(activeEvent?.eventType, extras.isDark)
    }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Asistan, 1 = Davetiye, 2 = Görsel, 3 = Mekân
    var designerPrompt by remember {
        mutableStateOf("Elif ve Mert için 15 Haziran'da yapılacak zarif, çiçekli, krem ve şampanya altın tonlarında bir düğün davetiyesi hazırla.")
    }
    var assistantInput by remember { mutableStateOf("") }
    val chatListState = rememberLazyListState()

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

    val showTypingBubble = isAssistantBusy && streamingText.isNullOrEmpty() && streamingPlaces.isEmpty()
    LaunchedEffect(assistantMessages.size, streamingText, isAssistantBusy, assistantError) {
        val total = assistantMessages.size +
            (if (!streamingText.isNullOrEmpty() || streamingPlaces.isNotEmpty() || showTypingBubble) 1 else 0) +
            (if (assistantError != null) 1 else 0)
        if (total > 0) {
            chatListState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "DAVETİM Yapay Zekâ",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (activeEvent != null) {
                            Text(
                                text = "${activeEvent.title} • ${atmosphere.moodLabel}",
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
                actions = {
                    if (selectedTab == 0 && assistantMessages.isNotEmpty() && !isAssistantBusy) {
                        IconButton(onClick = onClearChat) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Yeni Sohbet", tint = extras.coralAccent)
                        }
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
                .padding(horizontal = 16.dp)
        ) {
            if (allEvents.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    items(allEvents, key = { it.id }) { evt ->
                        val isSel = evt.id == activeEvent?.id
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectEvent(evt.id) },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = "${evt.hostNames} (${evt.eventType})",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralDeep,
                                selectedLabelColor = Color.White,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("ai_event_switcher_${evt.id}")
                        )
                    }
                }
            }

            val tabLabels = listOf(
                0 to "Sohbet Asistanı",
                1 to "Davetiye Tasarla",
                2 to "Görsel Stüdyo",
                3 to "Mekân Keşfi"
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                items(tabLabels) { (idx, label) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = RoundedCornerShape(999.dp),
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extras.coralAccent,
                            selectedLabelColor = Color.White,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("ai_studio_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        EditorialCard(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Gemini Modeli",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(AiChatModelOption.entries) { modelOpt ->
                                        FilterChip(
                                            selected = selectedChatModel == modelOpt,
                                            onClick = { onSelectChatModel(modelOpt) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = {
                                                Text(
                                                    "${modelOpt.label} (${modelOpt.modelId.removePrefix("gemini-")})",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = extras.coralAccent,
                                                selectedLabelColor = Color.White,
                                                labelColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        )
                                    }
                                }

                                Text(
                                    text = "Asistan Rolü (Sistem Talimatı)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(AiAssistantRole.entries) { roleOpt ->
                                        FilterChip(
                                            selected = selectedAssistantRole == roleOpt,
                                            onClick = { onSelectAssistantRole(roleOpt) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = { Text(roleOpt.title, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = extras.coralDeep,
                                                selectedLabelColor = Color.White,
                                                labelColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Map, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Google Maps Verisiyle Yanıtla",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Switch(
                                        checked = useMapsGroundingInChat,
                                        onCheckedChange = onToggleMapsGroundingInChat,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = extras.coralAccent
                                        )
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            listOf(
                                "Organizasyonumu özetle",
                                "Eksik hazırlıklar neler?",
                                "Yakınında konaklama veya mekân öner"
                            ).forEach { quick ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAskAssistant(quick) },
                                    label = {
                                        Text(
                                            quick,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                )
                            }
                        }

                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (assistantMessages.isEmpty() && streamingText == null) {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Merhaba! Seçtiğiniz role (${selectedAssistantRole.title}) ve modele (${selectedChatModel.badge}) göre konuşma geçmişini koruyarak size yardımcı oluyorum. Mekân sorularında Google Maps verilerini kullanabilirsiniz.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }
                            items(assistantMessages, key = { it.id }) { msg ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                                ) {
                                    if (!msg.isUser && (!msg.modelLabel.isNullOrBlank() || !msg.dataSourceLabel.isNullOrBlank())) {
                                        Row(
                                            modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (!msg.modelLabel.isNullOrBlank()) {
                                                Text(
                                                    text = msg.modelLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!msg.dataSourceLabel.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = extras.sageContainer
                                                ) {
                                                    Text(
                                                        text = msg.dataSourceLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = extras.sageText,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Surface(
                                        color = if (msg.isUser) extras.coralAccent else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(18.dp),
                                        border = if (msg.isUser) null else BorderStroke(0.9.dp, extras.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = msg.text,
                                                color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (msg.proposals.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    msg.proposals.forEach { proposal ->
                                                        Surface(
                                                            shape = RoundedCornerShape(14.dp),
                                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                                            border = BorderStroke(0.9.dp, extras.coralAccent.copy(alpha = 0.45f)),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.padding(12.dp),
                                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Text(
                                                                    text = proposal.summaryTitle,
                                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                                    color = extras.coralDeep
                                                                )
                                                                Text(
                                                                    text = proposal.summaryDetail,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                                when (proposal.status) {
                                                                    AiProposalStatus.PENDING -> {
                                                                        Row(
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                                        ) {
                                                                            Button(
                                                                                onClick = { onConfirmProposal(msg.id, proposal.id) },
                                                                                colors = ButtonDefaults.buttonColors(
                                                                                    containerColor = extras.sageText,
                                                                                    contentColor = Color.White
                                                                                ),
                                                                                shape = RoundedCornerShape(999.dp),
                                                                                modifier = Modifier
                                                                                    .weight(1f)
                                                                                    .testTag("confirm_proposal_${proposal.id}")
                                                                            ) {
                                                                                Text("Onayla", maxLines = 1)
                                                                            }
                                                                            OutlinedButton(
                                                                                onClick = { onDismissProposal(msg.id, proposal.id) },
                                                                                border = BorderStroke(1.dp, extras.cardBorder),
                                                                                shape = RoundedCornerShape(999.dp),
                                                                                modifier = Modifier
                                                                                    .weight(1f)
                                                                                    .testTag("dismiss_proposal_${proposal.id}")
                                                                            ) {
                                                                                Text("Vazgeç", color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                                                            }
                                                                        }
                                                                    }
                                                                    AiProposalStatus.CONFIRMED -> {
                                                                        Surface(
                                                                            shape = RoundedCornerShape(999.dp),
                                                                            color = extras.sageContainer
                                                                        ) {
                                                                            Text(
                                                                                text = "Uygulandı ✓",
                                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                                color = extras.sageText,
                                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                    AiProposalStatus.DISMISSED -> {
                                                                        Surface(
                                                                            shape = RoundedCornerShape(999.dp),
                                                                            color = MaterialTheme.colorScheme.surface
                                                                        ) {
                                                                            Text(
                                                                                text = "İptal edildi",
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (msg.mapPlaces.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    msg.mapPlaces.forEach { place ->
                                                        FilterChip(
                                                            selected = false,
                                                            onClick = {
                                                                val uri = place.uri?.takeIf { it.isNotBlank() }
                                                                    ?: "https://maps.google.com/?q=${Uri.encode(place.title)}"
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                                            },
                                                            shape = RoundedCornerShape(999.dp),
                                                            leadingIcon = {
                                                                Icon(
                                                                    Icons.Filled.LocationOn,
                                                                    contentDescription = null,
                                                                    tint = extras.coralAccent,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            },
                                                            label = {
                                                                Text(
                                                                    place.title,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (showTypingBubble) {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(0.9.dp, extras.cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = extras.coralAccent
                                            )
                                            Text(
                                                text = "Yanıt hazırlanıyor...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else if (!streamingText.isNullOrEmpty() || streamingPlaces.isNotEmpty()) {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.dp, extras.coralAccent)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            if (!streamingText.isNullOrEmpty()) {
                                                Text(
                                                    text = streamingText,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            if (streamingPlaces.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Google Haritalar kaynakları bulundu: ${streamingPlaces.joinToString { it.title }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = extras.coralDeep
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (assistantError != null) {
                                item {
                                    Surface(
                                        color = extras.crimsonContainer,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(0.9.dp, extras.crimsonText.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = assistantError.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = extras.crimsonText
                                            )
                                            Button(
                                                onClick = onRetryAssistant,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = extras.crimsonText,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.testTag("ai_retry_button")
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Tekrar Dene")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = assistantInput,
                                onValueChange = { assistantInput = it },
                                placeholder = { Text("Asistana sorun...") },
                                singleLine = true,
                                shape = RoundedCornerShape(999.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f).testTag("ai_assistant_input")
                            )
                            IconButton(
                                onClick = {
                                    val q = assistantInput.trim()
                                    if (q.isNotEmpty()) {
                                        assistantInput = ""
                                        onAskAssistant(q)
                                    }
                                },
                                enabled = !isAssistantBusy,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(extras.coralAccent)
                                    .testTag("ai_assistant_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = Color.White)
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EditorialCard(shape = RoundedCornerShape(22.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Hayalinizdeki Davetiyeyi Tarif Edin",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedTextField(
                                    value = designerPrompt,
                                    onValueChange = { designerPrompt = it },
                                    minLines = 3,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    label = { Text("İsteğiniz") },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_designer_prompt_input")
                                )
                                Button(
                                    onClick = { onGenerateInvitation(designerPrompt) },
                                    enabled = designerPrompt.isNotBlank() && aiInvitationState !is UiState.Loading,
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_designer_generate_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Gemini ile Tasarla")
                                }
                            }
                        }

                        when (aiInvitationState) {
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
                                    text = aiInvitationState.message,
                                    color = extras.crimsonText,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                            is UiState.Success -> {
                                val res = aiInvitationState.data
                                EditorialCard(
                                    shape = RoundedCornerShape(22.dp),
                                    borderColor = extras.coralAccent
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Önerilen Şablon: ${res.recommendedTemplate}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = PlayfairDisplayFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = extras.coralDeep
                                        )
                                        Text(
                                            text = res.invitationMessage,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Renk Önerisi (${res.accentColorHex}): ${res.colorPaletteNote}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Üslup Notu: ${res.grammarAndStyleTip}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (activeEvent != null) {
                                            Button(
                                                onClick = { onApplyInvitationDesign(activeEvent, res) },
                                                colors = ButtonDefaults.buttonColors(containerColor = extras.sageText, contentColor = Color.White),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("apply_ai_design_button")
                                            ) {
                                                Icon(Icons.Filled.Check, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("\"${activeEvent.hostNames}\" Davetiyesine Uygula")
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

                2 -> {
                    AiImageStudioTab(
                        activeEvent = activeEvent,
                        aiImageState = aiImageState,
                        onGenerateOrEdit = onGenerateOrEditImage,
                        onApplyAsCover = onApplyGeneratedCover,
                        onSaveToAlbum = onSaveGeneratedToAlbum
                    )
                }

                else -> {
                    AiMapsDiscoveryTab(
                        activeEvent = activeEvent,
                        venueSearchState = venueSearchState,
                        onSearchVenues = onSearchVenuesWithMaps,
                        onApplyVenueToEvent = onApplyGroundedVenue
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackagesScreen(
    packages: List<SubscriptionPackage>,
    activePlanCode: String,
    onBack: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val list = remember(packages) {
        val raw = packages.ifEmpty { DavetimCatalog.defaultPackages }
        raw.map { pkg ->
            if (pkg.summary.isBlank()) {
                val fallback = DavetimCatalog.defaultPackages.firstOrNull { it.code == pkg.code }
                if (fallback != null) {
                    pkg.copy(
                        summary = fallback.summary,
                        features = if (pkg.features.size <= 3 && fallback.features.size > pkg.features.size) {
                            fallback.features
                        } else pkg.features
                    )
                } else pkg
            } else pkg
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Paketler ve Abonelikler",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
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
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "özel planlar",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GreatVibesFamily,
                        fontSize = 22.sp
                    ),
                    color = extras.coralAccent
                )
                Text(
                    text = "DAVETİM Paket Seçenekleri",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Etkinliğinizin büyüklüğüne göre davetiye tasarım araçlarını, misafir kapasitesini ve ortak anı albümü özelliklerini inceleyin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extras.blushAccent.copy(alpha = if (extras.isDark) 0.22f else 0.34f),
                    border = BorderStroke(0.9.dp, extras.blushAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Şeffaf Bilgilendirme: Bu ekran paket kapsamlarını, saklama sürelerini ve iptal koşullarını karşılaştırmanız içindir. Uygulama içi ödeme entegrasyonu aktif edilmemiştir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            items(list, key = { it.code }) { pkg ->
                val isCurrent = pkg.code == activePlanCode
                EditorialCard(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = if (isCurrent) {
                        extras.blushAccent.copy(alpha = if (extras.isDark) 0.25f else 0.34f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    borderColor = if (isCurrent) extras.coralAccent else extras.cardBorder
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = extras.coralAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = pkg.name,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isCurrent) extras.sageContainer else extras.coralAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (isCurrent) "Mevcut Paket • ${pkg.priceLabel}" else pkg.priceLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrent) extras.sageText else extras.coralDeep,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (pkg.summary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(0.8.dp, extras.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = pkg.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pkg.features.forEach { feat ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = extras.coralAccent,
                                        modifier = Modifier.padding(top = 2.dp).size(16.dp)
                                    )
                                    Text(
                                        text = feat,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndPrivacyScreen(
    displayName: String,
    email: String?,
    userProfile: UserProfile?,
    aiProfile: AiPersonalizationProfile? = null,
    createdEvents: List<DavetimEvent>,
    attendedEvents: List<AttendedEventSummary>,
    isGuestPreview: Boolean = false,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectCreatedEvent: (String) -> Unit,
    onOpenMemoriesTab: () -> Unit,
    onExitGuestPreview: () -> Unit = {},
    onOpenPackages: () -> Unit,
    onOpenHelpSupport: () -> Unit = {},
    onUpdatePrivacy: (kvkkConsent: Boolean, retentionDays: Long) -> Unit,
    onSaveAiProfile: (
        enabled: Boolean,
        preferredStyleTone: String,
        preferredBudgetTier: String,
        guestCommunicationTone: String,
        customPreferenceNote: String
    ) -> Unit = { _, _, _, _, _ -> },
    onDeleteAiProfile: () -> Unit = {},
    onDeleteAllData: (onComplete: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = DavetimThemeExtras.colors
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var profileEventsTab by remember { mutableIntStateOf(0) } // 0 = Oluşturduğum, 1 = Katıldığım
    var kvkkConsent by remember(userProfile?.kvkkAiConsent) {
        mutableStateOf(userProfile?.kvkkAiConsent ?: false)
    }
    var retentionDays by remember(userProfile?.dataRetentionDays) {
        mutableLongStateOf(userProfile?.dataRetentionDays ?: 365L)
    }
    var aiEnabled by remember(aiProfile?.enabled) { mutableStateOf(aiProfile?.enabled ?: true) }
    var aiStyleTone by remember(aiProfile?.preferredStyleTone) {
        mutableStateOf(aiProfile?.preferredStyleTone ?: "Romantik & Editoryal")
    }
    var aiBudgetTier by remember(aiProfile?.preferredBudgetTier) {
        mutableStateOf(aiProfile?.preferredBudgetTier ?: "Dengeli")
    }
    var aiCommTone by remember(aiProfile?.guestCommunicationTone) {
        mutableStateOf(aiProfile?.guestCommunicationTone ?: "Samimi ve zarif")
    }
    var aiCustomNote by remember(aiProfile?.customPreferenceNote) {
        mutableStateOf(aiProfile?.customPreferenceNote.orEmpty())
    }
    var showKvkkPolicy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showKvkkPolicy) {
        AlertDialog(
            onDismissRequest = { showKvkkPolicy = false },
            title = { Text("KVKK Aydınlatma Metni ve Gizlilik") },
            text = {
                Text(
                    "1. Toplanan Veriler: Organizasyon başlıkları, tarih/mekân bilgileri, misafir katılım kayıtları ve yüklenen anılar yalnızca sizin hesabınıza bağlı olarak saklanır.\n\n" +
                        "2. Albüm Gizliliği: Albümlerinize yalnızca sizin yetkiniz ve paylaştığınız QR/link üzerinden erişilir. Dilediğiniz an albüm erişimini kapatabilirsiniz.\n\n" +
                        "3. AI İşleme: Fotoğraf analizi yalnızca açık KVKK onayınızla çalışır ve yüz tanıma yapmaz.\n\n" +
                        "4. Silme Hakkı: Profil ekranından tek dokunuşla tüm verilerinizi kalıcı olarak silebilirsiniz.\n\n" +
                        "Hukuki Uyarı: Bu metin uygulama içi bilgilendirme özeti olup ticari yayım öncesi hukuk danışmanı incelemesinden geçirilmelidir.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { TextButton(onClick = { showKvkkPolicy = false }) { Text("Anladım") } }
        )
    }

    if (showTerms) {
        AlertDialog(
            onDismissRequest = { showTerms = false },
            title = { Text("Kullanım Şartları") },
            text = {
                Text(
                    "DAVETİM platformu bireysel özel gün organizasyonlarının yönetimi için sunulmaktadır. " +
                        "Organizatörler, misafirlerin yüklediği içeriklerin gizlilik ve telif haklarına uygunluğunu denetlemek ve istenmeyen içerikleri kaldırmakla sorumludur.\n\n" +
                        "Hukuki Uyarı: Bu şartlar taslak bilgilendirmedir; ticari yayım öncesinde hukuk danışmanı onayı alınmalıdır.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { TextButton(onClick = { showTerms = false }) { Text("Kapat") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Tüm Verileri ve Hesabı Sil") },
            text = { Text("Bu işlem tüm organizasyonlarınızı, davetiyelerinizi, misafir listelerinizi ve albüm kayıtlarınızı kalıcı olarak siler ve oturumu kapatır. Devam edilsin mi?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData {
                            if (isGuestPreview) {
                                onExitGuestPreview()
                            } else {
                                signOut(credentialManager, scope)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.crimsonText, contentColor = Color.White)
                ) { Text("Evet, Hepsini Sil") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Vazgeç") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Profil ve Ayarlar",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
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
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("profile_settings_gear_button")
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "Ayarlar ve Bildirimler",
                            tint = extras.coralAccent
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
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EditorialCard(shape = RoundedCornerShape(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(extras.coralAccent, extras.coralDeep))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.take(1).uppercase().ifEmpty { "D" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName.ifBlank { "Organizatör" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!email.isNullOrBlank()) {
                            Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = extras.blushAccent.copy(alpha = if (extras.isDark) 0.35f else 0.5f)
                        ) {
                            Text(
                                text = "Paket: ${(userProfile?.selectedPlan ?: "starter").uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = extras.coralDeep,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Created vs Attended Events Segmented Tabs
            EditorialCard(shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Etkinliklerim",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = profileEventsTab == 0,
                            onClick = { profileEventsTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("profile_tab_created")
                        ) {
                            Text(
                                text = "Oluşturduğum (${createdEvents.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SegmentedButton(
                            selected = profileEventsTab == 1,
                            onClick = { profileEventsTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("profile_tab_attended")
                        ) {
                            Text(
                                text = "Katıldığım (${attendedEvents.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (profileEventsTab == 0) {
                        if (createdEvents.isEmpty()) {
                            Text(
                                text = "Henüz kendi organizasyonunuzu oluşturmadınız. Ana menüden bir etkinlik türü seçip hemen başlatabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            createdEvents.forEach { evt ->
                                val evtAtmosphere = categoryAtmosphereFor(evt.eventType, extras.isDark)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(0.9.dp, extras.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectCreatedEvent(evt.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Celebration, contentDescription = null, tint = evtAtmosphere.primaryAccent, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = evt.title.ifBlank { evt.hostNames },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${evt.eventType} • ${evt.eventDate} • ${evt.venueName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text("Yönet", style = MaterialTheme.typography.labelMedium, color = extras.coralAccent)
                                    }
                                }
                            }
                        }
                    } else {
                        if (attendedEvents.isEmpty()) {
                            Text(
                                text = "Henüz katıldığınız bir etkinlik eklenmedi. Anılar sekmesinden davet kodu veya link ile katılabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            attendedEvents.forEach { att ->
                                val attAtmosphere = categoryAtmosphereFor(att.eventType, extras.isDark)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(0.9.dp, extras.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenMemoriesTab)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Celebration, contentDescription = null, tint = attAtmosphere.primaryAccent, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = att.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${att.eventType} • ${att.eventDate} • ${att.venueName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text("Anılar", style = MaterialTheme.typography.labelMedium, color = extras.coralAccent)
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenMemoriesTab,
                            border = BorderStroke(1.dp, extras.cardBorder),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Anılar Alanında Katıldığım Etkinlikleri Aç", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            EditorialCard(
                shape = RoundedCornerShape(20.dp),
                containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.25f else 0.32f),
                borderColor = extras.blushAccent,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPackages)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = extras.coralAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Paketler ve Abonelikler",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Başlangıç, Premium ve Özel Organizasyon özelliklerini inceleyin",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = extras.coralDeep
                    )
                }
            }

            EditorialCard(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenHelpSupport).testTag("profile_help_support_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = extras.coralAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Yardım ve Destek",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "SSS, QR yükleme rehberi ve destek e-postası",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // AI Personalization Profile Card
            EditorialCard(shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = extras.coralAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "AI Kişiselleştirme Profili",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Davetiye, bütçe, konsept ve video önerilerini tarzınıza uyarlayın",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = aiEnabled,
                            onCheckedChange = { aiEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = extras.coralAccent
                            ),
                            modifier = Modifier.testTag("profile_ai_personalization_switch")
                        )
                    }

                    Text(
                        text = "Estetik & Konsept Tarzı",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Romantik & Editoryal",
                            "Modern & Minimal",
                            "Görkemli & Altın",
                            "Bohem & Bahçe"
                        ).forEach { styleOpt ->
                            FilterChip(
                                selected = aiStyleTone == styleOpt,
                                onClick = { aiStyleTone = styleOpt },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(styleOpt) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Text(
                        text = "Bütçe Yaklaşımı",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Ekonomik", "Dengeli", "Premium").forEachIndexed { idx, tier ->
                            SegmentedButton(
                                selected = aiBudgetTier == tier,
                                onClick = { aiBudgetTier = tier },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                            ) {
                                Text(tier, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Text(
                        text = "Misafir İletişim Üslubu",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Samimi ve zarif",
                            "Resmi ve asil",
                            "Neşeli ve enerjik"
                        ).forEach { toneOpt ->
                            FilterChip(
                                selected = aiCommTone == toneOpt,
                                onClick = { aiCommTone = toneOpt },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(toneOpt) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralDeep,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = aiCustomNote,
                        onValueChange = { if (it.length <= 300) aiCustomNote = it },
                        label = { Text("Özel Tercihler & Kaçınılacaklar (İsteğe Bağlı)") },
                        placeholder = { Text("Örn: Açık hava kır düğünü, pastel tonlar, abartılı süslemeden kaçın") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = extras.coralAccent,
                            unfocusedBorderColor = extras.cardBorder,
                            focusedLabelColor = extras.coralAccent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("profile_ai_custom_note_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                onSaveAiProfile(
                                    aiEnabled,
                                    aiStyleTone,
                                    aiBudgetTier,
                                    aiCommTone,
                                    aiCustomNote
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).testTag("profile_save_ai_profile_button")
                        ) {
                            Text("Tercihleri Kaydet")
                        }
                        if (aiProfile != null) {
                            OutlinedButton(
                                onClick = onDeleteAiProfile,
                                border = BorderStroke(1.dp, extras.cardBorder),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("profile_reset_ai_profile_button")
                            ) {
                                Text("Sıfırla", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            // KVKK & Data Management
            EditorialCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "KVKK ve Veri Yönetimi",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Fotoğraf Analizi İzni",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Yüz tanıma olmadan sahne kategorizasyonu",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = kvkkConsent,
                            onCheckedChange = {
                                kvkkConsent = it
                                onUpdatePrivacy(it, retentionDays)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = extras.coralAccent
                            )
                        )
                    }

                    Text(
                        text = "Veri Saklama Süresi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(90L to "90 Gün", 365L to "1 Yıl", 730L to "2 Yıl").forEach { (days, label) ->
                            FilterChip(
                                selected = retentionDays == days,
                                onClick = {
                                    retentionDays = days
                                    onUpdatePrivacy(kvkkConsent, days)
                                },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showKvkkPolicy = true },
                            border = BorderStroke(1.dp, extras.cardBorder),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("KVKK Metni", color = MaterialTheme.colorScheme.onSurface)
                        }
                        OutlinedButton(
                            onClick = { showTerms = true },
                            border = BorderStroke(1.dp, extras.cardBorder),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Policy, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kullanım Şartları", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    if (isGuestPreview) {
                        onExitGuestPreview()
                    } else {
                        signOut(credentialManager, scope)
                    }
                },
                border = BorderStroke(1.dp, extras.cardBorder),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGuestPreview) "Test Modundan Çık (Google Girişine Dön)" else "Güvenli Çıkış Yap",
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                border = BorderStroke(1.dp, extras.crimsonText),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_account_data_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = extras.crimsonText)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tüm Verilerimi Sil (KVKK)", color = extras.crimsonText)
            }
        }
    }
}
