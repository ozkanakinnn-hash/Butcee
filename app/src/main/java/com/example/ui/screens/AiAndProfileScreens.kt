package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOut
import com.example.data.ai.AiInvitationDesignResult
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.SubscriptionPackage
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.AssistantChatMessage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    activeEvent: DavetimEvent?,
    aiInvitationState: UiState<AiInvitationDesignResult>?,
    assistantMessages: List<AssistantChatMessage>,
    streamingText: String?,
    isAssistantBusy: Boolean,
    onBack: () -> Unit,
    onGenerateInvitation: (String) -> Unit,
    onApplyInvitationDesign: (DavetimEvent, AiInvitationDesignResult) -> Unit,
    onAskAssistant: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = AI Tasarımcı, 1 = AI Asistanı
    var designerPrompt by remember {
        mutableStateOf("Zeynep ve Ahmet için 15 Haziran'da yapılacak zarif, çiçekli, krem ve gold tonlarında bir düğün davetiyesi hazırla.")
    }
    var assistantInput by remember { mutableStateOf("") }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("DAVETİM Yapay Zekâ") },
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
                .padding(horizontal = 16.dp)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) { Text("AI Davetiye Tasarımcısı") }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) { Text("AI Organizasyon Asistanı") }
            }

            if (selectedTab == 0) {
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
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Hayalinizdeki Davetiyeyi Tarif Edin", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = designerPrompt,
                                onValueChange = { designerPrompt = it },
                                minLines = 3,
                                label = { Text("İsteğiniz") },
                                modifier = Modifier.fillMaxWidth().testTag("ai_designer_prompt_input")
                            )
                            Button(
                                onClick = { onGenerateInvitation(designerPrompt) },
                                enabled = designerPrompt.isNotBlank() && aiInvitationState !is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                                shape = RoundedCornerShape(14.dp),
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
                            CircularProgressIndicator(color = WarmGold)
                        }
                        is UiState.Error -> Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiInvitationState.message,
                                color = ErrorCrimson,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        is UiState.Success -> {
                            val res = aiInvitationState.data
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
                                border = BorderStroke(1.5.dp, WarmGold)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Önerilen Şablon: ${res.recommendedTemplate}", style = MaterialTheme.typography.titleMedium, color = DeepGold)
                                    Text(res.invitationMessage, style = MaterialTheme.typography.bodyLarge, color = EspressoDark)
                                    Text("Renk Önerisi (${res.accentColorHex}): ${res.colorPaletteNote}", style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
                                    Text("Üslup Notu: ${res.grammarAndStyleTip}", style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
                                    if (activeEvent != null) {
                                        Button(
                                            onClick = { onApplyInvitationDesign(activeEvent, res) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SageSuccess),
                                            shape = RoundedCornerShape(14.dp),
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
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        listOf(
                            "Organizasyonumu özetle",
                            "Eksik hazırlıklar neler?",
                            "Misafir katılım analizim"
                        ).forEach { quick ->
                            FilterChip(
                                selected = false,
                                onClick = { onAskAssistant(quick) },
                                label = { Text(quick, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (assistantMessages.isEmpty() && streamingText == null) {
                            item {
                                Surface(
                                    color = ChampagneSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Merhaba! Aktif organizasyonunuzun tarihini, misafir sayılarını ve hazırlık görevlerini takip ediyorum. Yukarıdaki hazır sorulardan birine dokunabilir veya bana dilediğinizi sorabilirsiniz.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                        items(assistantMessages) { msg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    color = if (msg.isUser) WarmGold else AlabasterSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = if (msg.isUser) null else BorderStroke(1.dp, ChampagneBorder)
                                ) {
                                    Text(
                                        text = msg.text,
                                        color = if (msg.isUser) Color.White else EspressoDark,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                        if (!streamingText.isNullOrEmpty()) {
                            item {
                                Surface(
                                    color = AlabasterSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, WarmGold)
                                ) {
                                    Text(
                                        text = streamingText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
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
                                .background(WarmGold)
                                .testTag("ai_assistant_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = Color.White)
                        }
                    }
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
    val list = packages.ifEmpty { DavetimCatalog.defaultPackages }

    Scaffold(
        containerColor = CreamBackground,
        topBar = {
            TopAppBar(
                title = { Text("Paketler ve Abonelikler") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBackground)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "DAVETİM Freemium Planları",
                    style = MaterialTheme.typography.headlineMedium,
                    color = EspressoDark
                )
                Text(
                    text = "Fiyatlar ve paket içerikleri sunucu veritabanından yönetilir. Ödeme altyapısı etkinleştirildiğinde yükseltme yapılabilir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TaupeMuted
                )
            }
            items(list, key = { it.code }) { pkg ->
                val isCurrent = pkg.code == activePlanCode
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) ChampagneSurface else AlabasterSurface
                    ),
                    border = BorderStroke(if (isCurrent) 2.dp else 1.dp, if (isCurrent) WarmGold else ChampagneBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = DeepGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(pkg.name, style = MaterialTheme.typography.titleLarge, color = EspressoDark)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) SageContainer else WarmGold.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (isCurrent) "Mevcut Paket" else pkg.priceLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCurrent) SageSuccess else DeepGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        pkg.features.forEach { feat ->
                            Text("• $feat", style = MaterialTheme.typography.bodyMedium, color = EspressoDark)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndPrivacyScreen(
    displayName: String,
    email: String?,
    userProfile: UserProfile?,
    isGuestPreview: Boolean = false,
    onExitGuestPreview: () -> Unit = {},
    onOpenPackages: () -> Unit,
    onUpdatePrivacy: (kvkkConsent: Boolean, retentionDays: Long) -> Unit,
    onDeleteAllData: (onComplete: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var kvkkConsent by remember(userProfile?.kvkkAiConsent) {
        mutableStateOf(userProfile?.kvkkAiConsent ?: false)
    }
    var retentionDays by remember(userProfile?.dataRetentionDays) {
        mutableLongStateOf(userProfile?.dataRetentionDays ?: 365L)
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
                        "4. Silme Hakkı: Profil ekranından tek dokunuşla tüm verilerinizi kalıcı olarak silebilirsiniz.",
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
                        "Organizatörler, misafirlerin yüklediği içeriklerin gizlilik ve telif haklarına uygunluğunu denetlemek ve istenmeyen içerikleri kaldırmakla sorumludur.",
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
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) { Text("Evet, Hepsini Sil") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Vazgeç") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profil ve Gizlilik", style = MaterialTheme.typography.headlineLarge, color = EspressoDark)

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(WarmGold),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayName.take(1).uppercase().ifEmpty { "D" },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(displayName.ifBlank { "Organizatör" }, style = MaterialTheme.typography.titleLarge, color = EspressoDark)
                    if (!email.isNullOrBlank()) {
                        Text(email, style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
                    }
                    Text(
                        text = "Paket: ${(userProfile?.selectedPlan ?: "starter").uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepGold
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ChampagneSurface),
            border = BorderStroke(1.dp, ChampagneBorder),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPackages)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = DeepGold)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Paketler ve Abonelikler", style = MaterialTheme.typography.titleMedium)
                    Text("Başlangıç, Premium ve Özel Organizasyon detayları", style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
                }
            }
        }

        // KVKK & Data Management
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
            border = BorderStroke(1.dp, ChampagneBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("KVKK ve Veri Yönetimi", style = MaterialTheme.typography.titleMedium, color = EspressoDark)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Fotoğraf Analizi İzni", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("Yüz tanıma olmadan sahne kategorizasyonu", style = MaterialTheme.typography.bodyMedium, color = TaupeMuted)
                    }
                    Switch(
                        checked = kvkkConsent,
                        onCheckedChange = {
                            kvkkConsent = it
                            onUpdatePrivacy(it, retentionDays)
                        }
                    )
                }

                Text("Veri Saklama Süresi", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(90L to "90 Gün", 365L to "1 Yıl", 730L to "2 Yıl").forEach { (days, label) ->
                        FilterChip(
                            selected = retentionDays == days,
                            onClick = {
                                retentionDays = days
                                onUpdatePrivacy(kvkkConsent, days)
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showKvkkPolicy = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("KVKK Metni")
                    }
                    OutlinedButton(onClick = { showTerms = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kullanım Şartları")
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
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isGuestPreview) "Test Modundan Çık (Google Girişine Dön)" else "Güvenli Çıkış Yap")
        }

        OutlinedButton(
            onClick = { showDeleteConfirm = true },
            border = BorderStroke(1.dp, ErrorCrimson),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_account_data_button")
        ) {
            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = ErrorCrimson)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tüm Verilerimi Sil (KVKK)", color = ErrorCrimson)
        }
    }
}
