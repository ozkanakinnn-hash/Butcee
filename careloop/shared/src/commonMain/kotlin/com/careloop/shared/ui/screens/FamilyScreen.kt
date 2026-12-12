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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun FamilyScreen(
    state: CareLoopDashboardState,
    currentUid: String,
    isGuestMode: Boolean = false,
    onSelectPatient: (String) -> Unit,
    onCreateInvite: (
        patient: PatientProfile,
        targetEmail: String,
        relationLabel: String,
        permissions: CaregiverPermissionSet,
        onCodeReady: (String) -> Unit
    ) -> Unit,
    onRevokeInvite: (inviteId: String) -> Unit,
    onAcceptInvite: (code: String, onLinkedPatientName: (String) -> Unit) -> Unit,
    onUpdatePermissions: (
        linkId: String,
        permissions: CaregiverPermissionSet
    ) -> Unit,
    onRevokeCaregiver: (CaregiverLink, PatientProfile) -> Unit,
    onAcknowledgeAlert: (patientId: String, alertId: String) -> Unit,
    onAddAdditionalProfile: (familySpaceId: String, fullName: String, birthDate: String, uiMode: String) -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val clipboard = LocalClipboardManager.current
    val activePatient = state.activePatient
    val ownedPatients = state.patientProfiles.filter { it.ownerUid == currentUid }
    val caredPatients = state.patientProfiles.filter { it.ownerUid != currentUid }
    val pendingInvites = state.sentInvitations.filter { it.status == "pending" }
    val visibleAlerts = if (activePatient == null || activePatient.ownerUid == currentUid || state.activePermissions.canReceiveAlerts) {
        state.caregiverAlerts
    } else {
        emptyList()
    }

    var showCreateInviteDialog by rememberSaveable { mutableStateOf(false) }
    var showAcceptInviteDialog by rememberSaveable { mutableStateOf(false) }
    var prefilledInviteCode by rememberSaveable { mutableStateOf("") }
    val pendingInviteCode by PendingInvite.code.collectAsState()
    LaunchedEffect(pendingInviteCode) {
        val code = pendingInviteCode ?: return@LaunchedEffect
        prefilledInviteCode = code
        showAcceptInviteDialog = !isGuestMode
        PendingInvite.consume()
    }
    val shareContext = LocalContext.current
    // Son güncelleme: sunucudan gelen veri bekleyen yazım olmadan en son ne zaman alındı (cihaz saati)
    var lastSyncedAtMs by rememberSaveable { mutableStateOf(0L) }
    LaunchedEffect(state.medications, state.doseLogs, state.caregiverAlerts, state.hasPendingSync) {
        if (!state.hasPendingSync) lastSyncedAtMs = System.currentTimeMillis()
    }
    val dashboardSummary = remember(state, lastSyncedAtMs) {
        val perms = state.activePermissions
        val nowMs = System.currentTimeMillis()
        // Bugün ekranıyla aynı plan hesabı: planlanmış tüm dozlar (kaydı henüz oluşmamış olanlar dahil)
        val todaysDoses = TodayBentoPlanner.buildScheduledDosesForDate(
            state.medications, state.doseLogs,
            MedicationScheduleHelper.dateKeyForEpochMs(nowMs), MedicationScheduleHelper.isoDayOfWeek(nowMs)
        )
        FamilyDashboardSummary(
            dosesDone = todaysDoses.count { it.status == DoseStatus.TAKEN },
            dosesTotal = todaysDoses.size,
            openAlerts = state.caregiverAlerts.count { !it.acknowledged },
            lowStock = state.medications.count { MedicationStockMath.isLowStock(it) },
            hasPendingSync = state.hasPendingSync,
            lastUpdateText = if (lastSyncedAtMs == 0L) "—" else shortTimeText(lastSyncedAtMs),
            canSeeDoses = perms.isOwner || perms.canViewDoseLogs,
            canSeeStock = perms.isOwner || perms.canViewMeds,
            canSeeAlerts = perms.isOwner || perms.canReceiveAlerts
        )
    }
    var showAddPatientDialog by rememberSaveable { mutableStateOf(false) }
    var generatedCode by rememberSaveable { mutableStateOf<String?>(null) }
    var linkedSuccessBanner by rememberSaveable { mutableStateOf<String?>(null) }
    var editingLink by remember { mutableStateOf<CaregiverLink?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.get("family_dashboard"), style = MaterialTheme.typography.headlineMedium)
                if (!isGuestMode && activePatient != null) {
                    Spacer(Modifier.height(10.dp))
                    FamilyDashboardPanel(
                        profiles = state.patientProfiles,
                        activePatientId = activePatient.id,
                        currentUid = currentUid,
                        summary = dashboardSummary,
                        onSelectPatient = onSelectPatient
                    )
                }
                if (isGuestMode) {
                    Spacer(Modifier.height(10.dp))
                    CareLoopCard(containerColor = ext.snoozedContainer) {
                        Text(
                            text = strings.get("guest_family_requires_google"),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.snoozed,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val btnHeight = SoftCareMetrics.buttonMinHeight()
                    if (activePatient != null && activePatient.ownerUid == currentUid) {
                        Button(
                            onClick = { showCreateInviteDialog = true },
                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                            modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("create_invite_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(strings.get("invite_member"), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = { showAcceptInviteDialog = true },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("accept_invite_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.get("accept_invite"), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (!generatedCode.isNullOrBlank()) {
                item {
                    CareLoopCard(containerColor = ext.mintContainer) {
                        Text(strings.get("share_invite_instruction"), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text(strings.get("invite_expires_48h"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                generatedCode.orEmpty(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("generated_invite_code_text")
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(generatedCode.orEmpty())) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = strings.get("invite_code_label"))
                            }
                        }
                        val inviteLink = InviteLinks.buildLink(generatedCode.orEmpty())
                        Spacer(Modifier.height(12.dp))
                        Text(strings.get("invite_qr_hint"), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().testTag("invite_qr_image"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                                Box(Modifier.padding(12.dp)) {
                                    InviteQrImage(inviteLink, strings.get("invite_qr_description"))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val text = strings.get("invite_share_text", generatedCode.orEmpty(), inviteLink)
                                PlatformActions.shareText(text, strings.get("invite_share_button"))
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = SoftCareMetrics.buttonMinHeight()).testTag("share_invite_link_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(strings.get("invite_share_button"))
                        }
                    }
                }
            }

            if (!linkedSuccessBanner.isNullOrBlank()) {
                item {
                    CareLoopCard(containerColor = ext.takenContainer) {
                        Text(linkedSuccessBanner.orEmpty(), color = ext.taken, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (pendingInvites.isNotEmpty()) {
                item {
                    Text(strings.get("pending_invites_title"), style = MaterialTheme.typography.titleLarge)
                }
                items(pendingInvites, key = { it.id }) { invite ->
                    CareLoopCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(invite.id, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    listOf(invite.relationLabel, invite.patientName, invite.targetEmail)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                invite.expiresAt?.seconds?.times(1000L)?.let { expMs ->
                                    Text(
                                        RegionalFormatter.formatDate(expMs, strings.language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(invite.id)) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = strings.get("invite_code_label"))
                                }
                                TextButton(
                                    onClick = { onRevokeInvite(invite.id) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("revoke_invite_${invite.id}")
                                ) {
                                    Text(strings.get("revoke_invite"))
                                }
                            }
                        }
                    }
                }
            }

            // Recent Caregiver Alerts
            item {
                Text(strings.get("caregiver_alerts"), style = MaterialTheme.typography.titleLarge)
            }
            if (visibleAlerts.isEmpty()) {
                item {
                    CareLoopEmptyState(
                        icon = Icons.Filled.NotificationsActive,
                        message = if (activePatient != null && activePatient.ownerUid != currentUid && !state.activePermissions.canReceiveAlerts) {
                            strings.get("permission_denied_section")
                        } else {
                            strings.get("empty_alerts")
                        }
                    )
                }
            } else {
                items(visibleAlerts.take(10), key = { it.id }) { alert ->
                    CareLoopCard(
                        containerColor = if (!alert.acknowledged) ext.alertContainer.copy(alpha = 0.65f).compositeOver(MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(alert.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(alert.detail, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!alert.acknowledged && (activePatient == null || activePatient.ownerUid == currentUid || state.activePermissions.canReceiveAlerts)) {
                                OutlinedButton(
                                    onClick = { onAcknowledgeAlert(alert.patientId, alert.id) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("ack_alert_${alert.id}")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text(strings.get("acknowledge"))
                                }
                            }
                        }
                    }
                }
            }

            // Family activity history (server-written; shows who did what, no health values)
            if (activePatient != null && !isGuestMode) {
                item {
                    Text(strings.get("activity_title"), style = MaterialTheme.typography.titleLarge)
                }
                if (state.activityLog.isEmpty()) {
                    item { Text(strings.get("activity_empty"), style = MaterialTheme.typography.bodyMedium) }
                } else {
                    items(state.activityLog.take(20), key = { "act_${it.id}" }) { entry ->
                        val who = entry.actorName.ifBlank { strings.get("activity_someone") }
                        val whatKey = "activity_" + entry.action
                        val what = strings.get(whatKey).ifBlank { entry.action }
                        val extra = listOf(entry.medicationName, entry.detail.takeIf { entry.category == "stock" }.orEmpty())
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        val time = entry.createdAt?.let { shortDateTimeText(it.epochMillis) }.orEmpty()
                        CareLoopCard(modifier = Modifier.testTag("activity_item_${entry.id}")) {
                            Column(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                                Text("$who · $what", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall)
                                if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Profiles I Care For (Linked Caregiver Views)
            if (caredPatients.isNotEmpty()) {
                item {
                    Text(strings.get("viewing_profile"), style = MaterialTheme.typography.titleLarge)
                }
                items(caredPatients, key = { it.id }) { p ->
                    val link = state.caregiverLinksAsCaregiver.firstOrNull { it.patientId == p.id }
                    CareLoopCard(
                        onClick = { onSelectPatient(p.id) },
                        containerColor = if (p.id == activePatient?.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CareLoopAvatar(photoUri = p.photoUri, name = p.fullName, size = 46.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(link?.relationLabel ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(strings.get("switch_profile"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Caregivers authorized on my profile(s)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        strings.get("permissions_title"),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (state.familySpaces.isNotEmpty()) {
                        TextButton(
                            onClick = { showAddPatientDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("add_dependent_profile_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.size(4.dp))
                            Text(strings.get("create_profile_title"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (state.caregiverLinksAsOwner.isEmpty()) {
                item {
                    CareLoopEmptyState(icon = Icons.Filled.FamilyRestroom, message = strings.get("empty_family"))
                }
            } else {
                items(state.caregiverLinksAsOwner, key = { it.id }) { link ->
                    val ownerPatient = ownedPatients.firstOrNull { it.id == link.patientId }
                    CareLoopCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(link.caregiverName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${link.relationLabel} → ${link.patientName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { editingLink = link },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("manage_link_${link.id}")
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(strings.get("edit"))
                            }
                        }
                        if (ownerPatient != null) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = { onRevokeCaregiver(link, ownerPatient) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("revoke_link_${link.id}")
                            ) {
                                Text(strings.get("revoke_access"))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateInviteDialog && activePatient != null && activePatient.ownerUid == currentUid) {
        CreateInviteDialog(
            patient = activePatient,
            onCreate = { email, relation, perms ->
                onCreateInvite(activePatient, email, relation, perms) { code ->
                    generatedCode = code
                }
                showCreateInviteDialog = false
            },
            onDismiss = { showCreateInviteDialog = false }
        )
    }

    if (showAcceptInviteDialog) {
        AcceptInviteDialog(
            initialCode = prefilledInviteCode,
            onAccept = { code ->
                onAcceptInvite(code) { patientName ->
                    linkedSuccessBanner = "${strings.get("invite_accepted_success")} ($patientName)"
                }
                showAcceptInviteDialog = false
                prefilledInviteCode = ""
            },
            onDismiss = { showAcceptInviteDialog = false; prefilledInviteCode = "" }
        )
    }

    if (showAddPatientDialog && state.familySpaces.isNotEmpty()) {
        AddAdditionalPatientDialog(
            onCreate = { name, birth, mode ->
                onAddAdditionalProfile(state.familySpaces.first().id, name, birth, mode)
                showAddPatientDialog = false
            },
            onDismiss = { showAddPatientDialog = false }
        )
    }

    editingLink?.let { link ->
        EditCaregiverPermissionsDialog(
            link = link,
            onSave = { perms ->
                onUpdatePermissions(link.id, perms)
                editingLink = null
            },
            onDismiss = { editingLink = null }
        )
    }
}

@Composable
private fun CreateInviteDialog(
    patient: PatientProfile,
    onCreate: (String, String, CaregiverPermissionSet) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val defaultRelation = strings.get("relation_caregiver_default")
    var email by rememberSaveable { mutableStateOf("") }
    var relation by rememberSaveable(defaultRelation) { mutableStateOf(defaultRelation) }
    var viewMeds by rememberSaveable { mutableStateOf(true) }
    var editMeds by rememberSaveable { mutableStateOf(false) }
    var viewDoseLogs by rememberSaveable { mutableStateOf(true) }
    var viewVitals by rememberSaveable { mutableStateOf(true) }
    var viewAppts by rememberSaveable { mutableStateOf(true) }
    var viewReports by rememberSaveable { mutableStateOf(false) }
    var receiveAlerts by rememberSaveable { mutableStateOf(true) }
    var viewEmergency by rememberSaveable { mutableStateOf(false) }
    var confirmDoses by rememberSaveable { mutableStateOf(false) }
    var manageStock by rememberSaveable { mutableStateOf(false) }
    var addVitals by rememberSaveable { mutableStateOf(false) }
    var manageAppts by rememberSaveable { mutableStateOf(false) }
    var viewSymptoms by rememberSaveable { mutableStateOf(false) }
    val trimmedEmail = email.trim()
    val emailValid = trimmedEmail.isEmpty() ||
        Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(trimmedEmail)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.get("invite_member")} (${patient.fullName})") },
        text = {
            Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text(strings.get("emergency_relation")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("invite_relation_input"))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(strings.get("invite_email_optional")) },
                    isError = !emailValid,
                    supportingText = if (!emailValid) { { Text(strings.get("invite_invalid_email")) } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_email_input")
                )
                Text(strings.get("permissions_title"), style = MaterialTheme.typography.titleSmall)
                PermissionCheckRow(strings.get("perm_view_meds"), viewMeds) {
                    viewMeds = it
                    if (!it) editMeds = false
                }
                PermissionCheckRow(strings.get("perm_edit_meds"), editMeds) {
                    editMeds = it
                    if (it) viewMeds = true
                }
                PermissionCheckRow(strings.get("perm_view_dose_logs"), viewDoseLogs) { viewDoseLogs = it }
                PermissionCheckRow(strings.get("perm_view_vitals"), viewVitals) { viewVitals = it }
                PermissionCheckRow(strings.get("perm_view_appointments"), viewAppts) { viewAppts = it }
                PermissionCheckRow(strings.get("perm_view_reports"), viewReports) { viewReports = it }
                PermissionCheckRow(strings.get("perm_receive_alerts"), receiveAlerts) { receiveAlerts = it }
                PermissionCheckRow(strings.get("perm_view_emergency"), viewEmergency) { viewEmergency = it }
                PermissionCheckRow(strings.get("perm_confirm_doses"), confirmDoses) { confirmDoses = it }
                PermissionCheckRow(strings.get("perm_manage_stock"), manageStock) { manageStock = it }
                PermissionCheckRow(strings.get("perm_add_vitals"), addVitals) { addVitals = it }
                PermissionCheckRow(strings.get("perm_manage_appointments"), manageAppts) { manageAppts = it }
                PermissionCheckRow(strings.get("perm_view_symptoms"), viewSymptoms) { viewSymptoms = it }
            }
        },
        confirmButton = {
            Button(
                enabled = emailValid,
                onClick = {
                    onCreate(
                        trimmedEmail,
                        relation,
                        CaregiverPermissionSet(
                            canViewMeds = viewMeds,
                            canEditMeds = editMeds,
                            canViewDoseLogs = viewDoseLogs,
                            canViewVitals = viewVitals,
                            canViewAppointments = viewAppts,
                            canViewReports = viewReports,
                            canReceiveAlerts = receiveAlerts,
                            canViewEmergencyCard = viewEmergency,
                            canConfirmDoses = confirmDoses,
                            canManageStock = manageStock,
                            canAddVitals = addVitals,
                            canManageAppointments = manageAppts,
                            canViewSymptoms = viewSymptoms
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_create_invite_button")
            ) { Text(strings.get("create_invite")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.get("cancel")) } }
    )
}

@Composable
private fun AcceptInviteDialog(
    initialCode: String = "",
    onAccept: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var code by rememberSaveable { mutableStateOf(initialCode) }
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var scanError by rememberSaveable { mutableStateOf(false) }
    if (showScanner) {
        BarcodeScannerSheet(
            onResult = { payload ->
                val parsed = InviteLinks.parseCode(payload.rawValue)
                if (parsed != null) code = parsed
                scanError = parsed == null
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.get("accept_invite")) },
        text = {
            Column(modifier = Modifier.imePadding()) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text(strings.get("enter_invite_code")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("accept_invite_code_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showScanner = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scan_invite_qr_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(strings.get("invite_scan_qr"))
                }
                if (scanError) {
                    Text(strings.get("invite_qr_invalid"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = code.trim().length >= 6,
                onClick = { onAccept(InviteLinks.parseCode(code) ?: code.trim()) },
                modifier = Modifier.testTag("confirm_accept_invite_button")
            ) { Text(strings.get("invite_accept_button")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.get("cancel")) } }
    )
}

@Composable
private fun EditCaregiverPermissionsDialog(
    link: CaregiverLink,
    onSave: (CaregiverPermissionSet) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var vm by rememberSaveable { mutableStateOf(link.canViewMeds) }
    var em by rememberSaveable { mutableStateOf(link.canEditMeds) }
    var vdl by rememberSaveable { mutableStateOf(link.canViewDoseLogs) }
    var vv by rememberSaveable { mutableStateOf(link.canViewVitals) }
    var va by rememberSaveable { mutableStateOf(link.canViewAppointments) }
    var vr by rememberSaveable { mutableStateOf(link.canViewReports) }
    var ra by rememberSaveable { mutableStateOf(link.canReceiveAlerts) }
    var ve by rememberSaveable { mutableStateOf(link.canViewEmergencyCard) }
    var e_confirmDoses by rememberSaveable { mutableStateOf(CaregiverPermissionResolver.confirmDoses(link)) }
    var e_manageStock by rememberSaveable { mutableStateOf(CaregiverPermissionResolver.manageStock(link)) }
    var e_addVitals by rememberSaveable { mutableStateOf(CaregiverPermissionResolver.addVitals(link)) }
    var e_manageAppts by rememberSaveable { mutableStateOf(CaregiverPermissionResolver.manageAppointments(link)) }
    var e_viewSymptoms by rememberSaveable { mutableStateOf(CaregiverPermissionResolver.viewSymptoms(link)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.get("permissions_title")}: ${link.caregiverName}") },
        text = {
            Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PermissionCheckRow(strings.get("perm_view_meds"), vm) {
                    vm = it
                    if (!it) em = false
                }
                PermissionCheckRow(strings.get("perm_edit_meds"), em) {
                    em = it
                    if (it) vm = true
                }
                PermissionCheckRow(strings.get("perm_view_dose_logs"), vdl) { vdl = it }
                PermissionCheckRow(strings.get("perm_view_vitals"), vv) { vv = it }
                PermissionCheckRow(strings.get("perm_view_appointments"), va) { va = it }
                PermissionCheckRow(strings.get("perm_view_reports"), vr) { vr = it }
                PermissionCheckRow(strings.get("perm_receive_alerts"), ra) { ra = it }
                PermissionCheckRow(strings.get("perm_view_emergency"), ve) { ve = it }
                PermissionCheckRow(strings.get("perm_confirm_doses"), e_confirmDoses) { e_confirmDoses = it }
                PermissionCheckRow(strings.get("perm_manage_stock"), e_manageStock) { e_manageStock = it }
                PermissionCheckRow(strings.get("perm_add_vitals"), e_addVitals) { e_addVitals = it }
                PermissionCheckRow(strings.get("perm_manage_appointments"), e_manageAppts) { e_manageAppts = it }
                PermissionCheckRow(strings.get("perm_view_symptoms"), e_viewSymptoms) { e_viewSymptoms = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CaregiverPermissionSet(
                            canViewMeds = vm,
                            canEditMeds = em,
                            canViewDoseLogs = vdl,
                            canViewVitals = vv,
                            canViewAppointments = va,
                            canViewReports = vr,
                            canReceiveAlerts = ra,
                            canViewEmergencyCard = ve,
                            canConfirmDoses = e_confirmDoses,
                            canManageStock = e_manageStock,
                            canAddVitals = e_addVitals,
                            canManageAppointments = e_manageAppts,
                            canViewSymptoms = e_viewSymptoms
                        )
                    )
                }
            ) { Text(strings.get("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.get("cancel")) } }
    )
}

@Composable
private fun AddAdditionalPatientDialog(
    onCreate: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var name by rememberSaveable { mutableStateOf("") }
    var birth by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(UiMode.CHILD.value) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.get("create_profile_title")) },
        text = {
            Column(
                modifier = Modifier.imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.get("full_name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = birth, onValueChange = { birth = it }, label = { Text(strings.get("birth_date")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                listOf(UiMode.SIMPLE to "mode_simple", UiMode.STANDARD to "mode_standard", UiMode.CHILD to "mode_child").forEach { (m, key) ->
                    val isSelected = mode == m.value
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = isSelected,
                                role = Role.RadioButton,
                                onValueChange = { if (it) mode = m.value }
                            )
                            .padding(horizontal = 4.dp)
                    ) {
                        Checkbox(checked = isSelected, onCheckedChange = null)
                        Spacer(Modifier.size(8.dp))
                        Text(strings.get(key))
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onCreate(name, birth, mode) }) { Text(strings.get("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.get("cancel")) } }
    )
}

@Composable
private fun PermissionCheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onChange
            )
            .padding(horizontal = 4.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
