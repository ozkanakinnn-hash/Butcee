// PORT-MANUAL
package com.careloop.shared.ui.screens

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material.icons.filled.FamilyRestroom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyCardScreen(
    state: CareLoopDashboardState,
    isOwner: Boolean,
    onSaveEmergencyCard: (EmergencyCard, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val context = LocalContext.current
    val existing = state.emergencyCard

    var contactName by rememberSaveable(existing?.id, existing?.contactName) { mutableStateOf(existing?.contactName ?: "") }
    var contactPhone by rememberSaveable(existing?.id, existing?.contactPhone) { mutableStateOf(existing?.contactPhone ?: "") }
    var contactRelation by rememberSaveable(existing?.id, existing?.contactRelation) { mutableStateOf(existing?.contactRelation ?: "") }
    var allergies by rememberSaveable(existing?.id, existing?.allergies) { mutableStateOf(existing?.allergies ?: "") }
    var healthNotes by rememberSaveable(existing?.id, existing?.healthNotes) { mutableStateOf(existing?.healthNotes ?: "") }
    var importantInfo by rememberSaveable(existing?.id, existing?.importantInfo) { mutableStateOf(existing?.importantInfo ?: "") }
    var sharedWithUids by remember(existing?.sharedWithUids) {
        mutableStateOf(existing?.sharedWithUids?.toSet() ?: emptySet())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.get("emergency_card")) },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp).testTag("emergency_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.get("back"))
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CareLoopCard(containerColor = ext.alertContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Emergency, contentDescription = null, tint = ext.alert)
                        Text(strings.get("emergency_disclaimer"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }

                if (contactName.isNotBlank() || contactPhone.isNotBlank() || allergies.isNotBlank() || healthNotes.isNotBlank()) {
                    EmergencySummaryCard(
                        patientName = state.activePatient?.fullName.orEmpty(),
                        contactName = contactName,
                        contactRelation = contactRelation,
                        contactPhone = contactPhone,
                        allergies = allergies,
                        healthNotes = healthNotes
                    )
                }

                if (contactPhone.isNotBlank()) {
                    val btnHeight = SoftCareMetrics.buttonMinHeight()
                    Button(
                        onClick = {
                            val launched = PlatformActions.dial(contactPhone.trim())
                            if (!launched) {
                                Toast.makeText(context, strings.get("share_no_app_error"), Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.alert),
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("call_emergency_contact_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("${strings.get("call_emergency_contact")}: $contactName")
                    }
                }

                OutlinedTextField(
                    value = contactName,
                    onValueChange = { if (isOwner) contactName = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("emergency_contact_name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emergency_name_input")
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { if (isOwner) contactPhone = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("emergency_contact_phone")) },
                    singleLine = true,
                    // Telefon numarası Arapça (RTL) arayüzde de soldan sağa gösterilir; aksi halde rakamlar ters okunur
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("emergency_phone_input")
                )
                OutlinedTextField(
                    value = contactRelation,
                    onValueChange = { if (isOwner) contactRelation = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("emergency_relation")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { if (isOwner) allergies = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("emergency_allergies")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = healthNotes,
                    onValueChange = { if (isOwner) healthNotes = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("emergency_notes")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = importantInfo,
                    onValueChange = { if (isOwner) importantInfo = it },
                    readOnly = !isOwner,
                    label = { Text(strings.get("health_summary")) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (isOwner && state.caregiverLinksAsOwner.isNotEmpty()) {
                    CareLoopCard {
                        Text(strings.get("emergency_share_with"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        state.caregiverLinksAsOwner.forEach { link ->
                            val isShared = link.caregiverUid in sharedWithUids
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        value = isShared,
                                        role = Role.Checkbox,
                                        onValueChange = { checked ->
                                            sharedWithUids = if (checked) sharedWithUids + link.caregiverUid else sharedWithUids - link.caregiverUid
                                        }
                                    )
                                    .padding(horizontal = 4.dp)
                            ) {
                                Checkbox(checked = isShared, onCheckedChange = null)
                                Spacer(Modifier.size(8.dp))
                                Text("${link.caregiverName} (${link.relationLabel})")
                            }
                        }
                    }
                }

                if (isOwner) {
                    Button(
                        enabled = contactName.isNotBlank() && contactPhone.isNotBlank(),
                        onClick = {
                            onSaveEmergencyCard(
                                EmergencyCard(
                                    contactName = contactName,
                                    contactPhone = contactPhone,
                                    contactRelation = contactRelation,
                                    allergies = allergies,
                                    healthNotes = healthNotes,
                                    importantInfo = importantInfo,
                                    sharedWithUids = sharedWithUids.toList()
                                ),
                                existing != null
                            )
                            onClose()
                        },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = SoftCareMetrics.buttonMinHeight()).testTag("save_emergency_card_button")
                    ) {
                        Text(strings.get("save"))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: CareLoopDashboardState,
    userDisplayName: String = "",
    userEmail: String = "",
    isGuestMode: Boolean = false,
    hasChildPin: Boolean = false,
    uiMode: UiMode,
    currentLanguageCode: String,
    followDeviceLocale: Boolean,
    themeMode: String,
    use24Hour: Boolean,
    tempUnit: String,
    glucoseUnit: String,
    weightUnit: String = "kg",
    onSelectLanguage: (String, Boolean) -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectUiMode: (UiMode) -> Unit,
    onUpdateChildPin: (String) -> Boolean,
    onVerifyChildPin: (String) -> PinVerifyResult,
    onClearChildPin: () -> Unit,
    onUpdateUnitsAndClock: (Boolean, String, String, String) -> Unit,
    onToggleLockscreenPrivacy: (Boolean) -> Unit = {},
    onNavigateToFamily: () -> Unit = {},
    onExportJsonData: () -> Unit,
    onOpenEmergencyCard: () -> Unit,
    onDeleteAccountData: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val account = state.userAccount
    val activePatient = state.activePatient
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    val hideMedNames = account?.hideMedNamesOnLockScreen ?: false

    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showChildPinDialog by rememberSaveable { mutableStateOf(false) }
    var pendingModeUnlock by remember { mutableStateOf<UiMode?>(null) }
    var showWhoCanSeeDialog by rememberSaveable { mutableStateOf(false) }
    var showPlansDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    var permRefreshTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val onNotificationPermissionResult: (Boolean) -> Unit = { granted ->
        permRefreshTick++
        if (granted) {
            val cachedMeds = ReminderScheduleStore.loadAllMedications(context)
            if (cachedMeds.isNotEmpty()) {
                NotificationScheduler.rescheduleAllActiveReminders(
                    context = context,
                    medications = cachedMeds,
                    persistLocalSnapshot = false
                )
            }
        }
    }

    var hasNotificationPermission by remember { mutableStateOf(true) }
    LaunchedEffect(permRefreshTick) { LocalNotifications.checkAuthorized { hasNotificationPermission = it } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.get("nav_profile"), style = MaterialTheme.typography.headlineMedium)
            }

            item {
                val resolvedName = activePatient?.fullName?.ifBlank { userDisplayName } ?: userDisplayName.ifBlank { strings.get("nav_profile") }
                CareLoopCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CareLoopAvatar(
                            photoUri = activePatient?.photoUri ?: account?.photoUrl ?: "",
                            name = resolvedName,
                            size = 54.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = resolvedName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (uiMode == UiMode.STANDARD) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onNavigateToFamily,
                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                            modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("profile_open_family_button")
                        ) {
                            Icon(Icons.Filled.FamilyRestroom, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(strings.get("family_dashboard"))
                        }
                    }
                }
            }

            if (isGuestMode) {
                item {
                    val ext = CareLoopTheme.extended
                    CareLoopCard(
                        containerColor = ext.snoozedContainer,
                        modifier = Modifier.testTag("settings_guest_mode_card")
                    ) {
                        Text(
                            text = strings.get("guest_mode_badge"),
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.snoozed,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.get("guest_mode_notice"),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Appearance, Theme & UI Mode
            item {
                CareLoopCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.get("settings_appearance"), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("light" to "theme_light", "dark" to "theme_dark", "system" to "theme_system").forEach { (m, key) ->
                            FilterChip(
                                selected = themeMode == m,
                                onClick = { onSelectTheme(m) },
                                label = { Text(strings.get(key), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("theme_chip_$m")
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(strings.get("choose_ui_mode_subtitle"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            UiMode.SIMPLE to "mode_simple",
                            UiMode.STANDARD to "mode_standard",
                            UiMode.CHILD to "mode_child"
                        ).forEach { (m, key) ->
                            FilterChip(
                                selected = uiMode == m,
                                onClick = {
                                    if (uiMode == UiMode.CHILD && m != UiMode.CHILD && hasChildPin) {
                                        pendingModeUnlock = m
                                    } else {
                                        onSelectUiMode(m)
                                    }
                                },
                                label = { Text(strings.get(key), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("settings_mode_${m.value}")
                            )
                        }
                    }
                    if (uiMode != UiMode.CHILD) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { showChildPinDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("set_child_pin_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.get("child_pin_set"))
                        }
                    }
                }
            }

            // Language & Regional Units
            item {
                val curLang = LanguageRegistry.byCode(currentLanguageCode)
                CareLoopCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(strings.get("select_language"), style = MaterialTheme.typography.titleMedium)
                                Text("${curLang.flagEmoji} ${curLang.nativeName}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedButton(
                            onClick = { showLanguageSheet = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_language_button")
                        ) {
                            Text(strings.get("edit"))
                        }
                    }

                    if (uiMode != UiMode.CHILD) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.get("settings_units_time"), style = MaterialTheme.typography.titleSmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.get("use_24h"), style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = use24Hour,
                                onCheckedChange = { onUpdateUnitsAndClock(it, tempUnit, glucoseUnit, weightUnit) }
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = tempUnit == "C",
                                onClick = { onUpdateUnitsAndClock(use24Hour, "C", glucoseUnit, weightUnit) },
                                label = { Text("°C") }
                            )
                            FilterChip(
                                selected = tempUnit == "F",
                                onClick = { onUpdateUnitsAndClock(use24Hour, "F", glucoseUnit, weightUnit) },
                                label = { Text("°F") }
                            )
                            FilterChip(
                                selected = glucoseUnit == "mg_dl",
                                onClick = { onUpdateUnitsAndClock(use24Hour, tempUnit, "mg_dl", weightUnit) },
                                label = { Text("mg/dL") }
                            )
                            FilterChip(
                                selected = glucoseUnit == "mmol_l",
                                onClick = { onUpdateUnitsAndClock(use24Hour, tempUnit, "mmol_l", weightUnit) },
                                label = { Text("mmol/L") }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.get("weight_unit_label"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = weightUnit == "kg",
                                onClick = { onUpdateUnitsAndClock(use24Hour, tempUnit, glucoseUnit, "kg") },
                                label = { Text("kg") },
                                modifier = Modifier.testTag("unit_weight_kg")
                            )
                            FilterChip(
                                selected = weightUnit == "lb",
                                onClick = { onUpdateUnitsAndClock(use24Hour, tempUnit, glucoseUnit, "lb") },
                                label = { Text("lb") },
                                modifier = Modifier.testTag("unit_weight_lb")
                            )
                        }
                    }
                }
            }

            // Notification Reliability & Lockscreen Privacy
            item {
                val notifHealth = remember(permRefreshTick, hasNotificationPermission, context) {
                    NotificationPrivacyStore.evaluateNotificationHealth(context)
                }
                CareLoopCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.get("notification_reliability_title"), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(strings.get("notification_reliability_desc"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))

                    // Lockscreen privacy toggle (Hide medication names on lock screen)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(strings.get("lockscreen_privacy_title"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(strings.get("lockscreen_privacy_desc"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = hideMedNames,
                            onCheckedChange = onToggleLockscreenPrivacy,
                            modifier = Modifier.testTag("lockscreen_privacy_switch")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    val notifStatusText = if (notifHealth.notificationsEnabled) strings.get("perm_status_ok") else strings.get("perm_status_missing")
                    Text("${strings.get("grant_notification_permission")}: $notifStatusText", style = MaterialTheme.typography.labelMedium)

                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!hasNotificationPermission) {
                            Button(
                                onClick = { LocalNotifications.requestPermission { granted -> if (granted) onNotificationPermissionResult(true) else PlatformActions.openAppSettings() } },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("grant_notifications_button")
                            ) {
                                Text(strings.get("grant_notification_permission"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenEmergencyCard,
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("settings_emergency_card_button")
                ) {
                    Icon(Icons.Filled.Emergency, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(8.dp))
                    Text(strings.get("emergency_card"))
                }
            }

            if (uiMode != UiMode.CHILD) {
                // Plans & 7-Day Trial + Privacy & Data (iOS: satın alma açılana kadar plan kartı gizli)
                if (StoreFlags.PURCHASES_ENABLED) item {
                    CareLoopCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.get("subscription_title"), style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showPlansDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_plans_button")
                        ) {
                            Text(strings.get("subscription_premium_title"))
                        }
                    }
                }

                item {
                    CareLoopCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.get("settings_privacy"), style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showWhoCanSeeDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("who_sees_data_button")
                        ) {
                            Text(strings.get("who_sees_my_data"))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onExportJsonData() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_data_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(strings.get("export_my_data"))
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(strings.get("delete_account"))
                        }
                    }
                }

                item {
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(strings.get("sign_out"))
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentLanguageCode = currentLanguageCode,
            followDeviceLocale = followDeviceLocale,
            onSelect = { code, follow ->
                onSelectLanguage(code, follow)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showChildPinDialog) {
        var pinInput by rememberSaveable { mutableStateOf("") }
        var pinError by rememberSaveable { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChildPinDialog = false },
            title = { Text(strings.get("child_pin_title")) },
            text = {
                Column(modifier = Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it.filter(Char::isDigit).take(8)
                            pinError = null
                        },
                        label = { Text(strings.get("pin_digits_hint")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("child_pin_input")
                    )
                    if (!pinError.isNullOrBlank()) {
                        Text(pinError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (hasChildPin) {
                        TextButton(
                            onClick = {
                                onClearChildPin()
                                showChildPinDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(strings.get("pin_remove_button"))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = ChildPinSecurityManager.isValidPinFormat(pinInput),
                    onClick = {
                        if (onUpdateChildPin(pinInput)) {
                            showChildPinDialog = false
                        } else {
                            pinError = strings.get("pin_digits_hint")
                        }
                    },
                    modifier = Modifier.testTag("save_child_pin_button")
                ) { Text(strings.get("save")) }
            },
            dismissButton = { TextButton(onClick = { showChildPinDialog = false }) { Text(strings.get("cancel")) } }
        )
    }

    pendingModeUnlock?.let { targetMode ->
        var pinTry by rememberSaveable { mutableStateOf("") }
        var unlockError by rememberSaveable { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pendingModeUnlock = null },
            title = { Text(strings.get("child_pin_prompt")) },
            text = {
                Column(modifier = Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinTry,
                        onValueChange = {
                            pinTry = it.filter(Char::isDigit).take(8)
                            unlockError = null
                        },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("unlock_child_pin_input")
                    )
                    if (!unlockError.isNullOrBlank()) {
                        Text(
                            unlockError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("unlock_pin_error")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pinTry.isNotBlank(),
                    onClick = {
                        when (val res = onVerifyChildPin(pinTry)) {
                            is PinVerifyResult.Success, PinVerifyResult.NotSet -> {
                                onSelectUiMode(targetMode)
                                pendingModeUnlock = null
                            }
                            is PinVerifyResult.Invalid -> {
                                unlockError = strings.get("pin_invalid_attempts", res.remainingAttempts)
                                pinTry = ""
                            }
                            is PinVerifyResult.LockedOut -> {
                                unlockError = strings.get("pin_locked_out", res.retryAfterSeconds.toInt())
                                pinTry = ""
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_unlock_pin_button")
                ) { Text(strings.get("done")) }
            },
            dismissButton = { TextButton(onClick = { pendingModeUnlock = null }) { Text(strings.get("cancel")) } }
        )
    }

    if (showWhoCanSeeDialog) {
        AlertDialog(
            onDismissRequest = { showWhoCanSeeDialog = false },
            title = { Text(strings.get("who_sees_my_data")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.caregiverLinksAsOwner.isEmpty()) {
                        Text(strings.get("empty_family"))
                    } else {
                        state.caregiverLinksAsOwner.forEach { link ->
                            Text("• ${link.caregiverName} (${link.relationLabel})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWhoCanSeeDialog = false }) { Text(strings.get("close")) } }
        )
    }

    if (showPlansDialog) {
        val lang = LanguageRegistry.byCode(currentLanguageCode)
        val currency = account?.currencyCode ?: lang.defaultCurrencyCode
        val monthlyPrice = RegionalFormatter.formatCurrency(4.99, currency, lang)
        val entitlement = remember(account) { SubscriptionEntitlementManager.evaluate(account) }
        val statusText = when (entitlement.planState) {
            EffectivePlanState.PREMIUM_ACTIVE -> strings.get("subscription_status_premium")
            EffectivePlanState.SERVER_TRIAL_ACTIVE -> strings.get("subscription_status_trial")
            EffectivePlanState.TRIAL_EXPIRED, EffectivePlanState.SUBSCRIPTION_EXPIRED -> strings.get("subscription_status_expired")
            EffectivePlanState.FREE -> strings.get("subscription_status_free")
        }
        AlertDialog(
            onDismissRequest = { showPlansDialog = false },
            title = { Text(strings.get("subscription_title")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(statusText, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(strings.get("subscription_free_title"), fontWeight = FontWeight.Bold)
                    Text(strings.get("subscription_free_desc"), style = MaterialTheme.typography.bodySmall)
                    Text("${strings.get("subscription_premium_title")} — $monthlyPrice / mo", fontWeight = FontWeight.Bold)
                    Text(strings.get("subscription_premium_desc"), style = MaterialTheme.typography.bodySmall)
                    Text(strings.get("subscription_preview_note"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showPlansDialog = false }) { Text(strings.get("close")) } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.get("delete_account")) },
            text = { Text(strings.get("delete_account_confirm")) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    }
                ) { Text(strings.get("delete")) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.get("cancel")) } }
        )
    }
}


/** Bir bakışta okunabilen acil durum özeti: hasta adı, alerjiler (vurgulu), aranacak kişi, notlar. */
@Composable
private fun EmergencySummaryCard(
    patientName: String,
    contactName: String,
    contactRelation: String,
    contactPhone: String,
    allergies: String,
    healthNotes: String
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    CareLoopCard(modifier = Modifier.fillMaxWidth().testTag("emergency_summary_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(ext.alertContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Emergency, contentDescription = null, tint = ext.alert)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        strings.get("emergency_card"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (patientName.isNotBlank()) {
                        Text(patientName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (allergies.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.alertContainer, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        strings.get("emergency_allergies"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ext.alert
                    )
                    Text(allergies, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            if (contactName.isNotBlank() || contactPhone.isNotBlank()) {
                Column {
                    Text(
                        strings.get("emergency_contact_name"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val who = listOf(contactName, contactRelation).filter { it.isNotBlank() }.joinToString(" · ")
                    if (who.isNotBlank()) {
                        Text(who, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (contactPhone.isNotBlank()) {
                        Text(
                            contactPhone,
                            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (healthNotes.isNotBlank()) {
                Column {
                    Text(
                        strings.get("emergency_notes"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(healthNotes, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
