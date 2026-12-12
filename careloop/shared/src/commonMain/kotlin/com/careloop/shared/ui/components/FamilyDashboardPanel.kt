package com.careloop.shared.ui.components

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
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Aile kontrol merkezi özeti: tüm sayılar zaten yetkiyle süzülmüş paneldeki verilerden hesaplanır. */
data class FamilyDashboardSummary(
    val dosesDone: Int,
    val dosesTotal: Int,
    val openAlerts: Int,
    val lowStock: Int,
    val hasPendingSync: Boolean,
    val lastUpdateText: String,
    val canSeeDoses: Boolean,
    val canSeeStock: Boolean,
    val canSeeAlerts: Boolean
)

@Composable
fun FamilyDashboardPanel(
    profiles: List<PatientProfile>,
    activePatientId: String?,
    currentUid: String,
    summary: FamilyDashboardSummary?,
    onSelectPatient: (String) -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (profiles.size > 1) {
            Text(strings.get("family_switch_profile"), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                profiles.forEach { p ->
                    val label = p.fullName.ifBlank { strings.get("profile") } +
                        if (p.ownerUid != currentUid) " · " + strings.get("family_cared_badge") else ""
                    FilterChip(
                        selected = p.id == activePatientId,
                        onClick = { onSelectPatient(p.id) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("family_profile_chip_${p.id}")
                    )
                }
            }
        }
        if (summary != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoTile(
                    modifier = Modifier.weight(1f).testTag("family_tile_doses"),
                    icon = Icons.Filled.CheckCircle,
                    tint = MaterialTheme.colorScheme.primary,
                    container = ext.mintContainer,
                    value = if (summary.canSeeDoses) "${summary.dosesDone}/${summary.dosesTotal}" else "—",
                    label = strings.get("family_tile_doses_today")
                )
                BentoTile(
                    modifier = Modifier.weight(1f).testTag("family_tile_alerts"),
                    icon = Icons.Filled.NotificationsActive,
                    tint = if (summary.openAlerts > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    container = if (summary.openAlerts > 0) ext.alertContainer else MaterialTheme.colorScheme.surface,
                    value = if (summary.canSeeAlerts) summary.openAlerts.toString() else "—",
                    label = strings.get("family_tile_open_alerts")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoTile(
                    modifier = Modifier.weight(1f).testTag("family_tile_stock"),
                    icon = Icons.Filled.Inventory2,
                    tint = if (summary.lowStock > 0) ext.warningAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    container = if (summary.lowStock > 0) ext.warningContainer else MaterialTheme.colorScheme.surface,
                    value = if (summary.canSeeStock) summary.lowStock.toString() else "—",
                    label = strings.get("family_tile_low_stock")
                )
                BentoTile(
                    modifier = Modifier.weight(1f).testTag("family_tile_sync"),
                    icon = if (summary.hasPendingSync) Icons.Filled.CloudSync else Icons.Filled.CloudDone,
                    tint = if (summary.hasPendingSync) ext.warningAccent else MaterialTheme.colorScheme.primary,
                    container = MaterialTheme.colorScheme.surface,
                    value = strings.get(if (summary.hasPendingSync) "family_sync_pending" else "family_sync_ok"),
                    label = strings.get("family_last_update", summary.lastUpdateText),
                    valueIsText = true
                )
            }
        }
    }
}

@Composable
private fun BentoTile(
    modifier: Modifier,
    icon: ImageVector,
    tint: Color,
    container: Color,
    value: String,
    label: String,
    valueIsText: Boolean = false
) {
    CareLoopCard(modifier = modifier.semantics(mergeDescendants = true) {}, containerColor = container) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            style = if (valueIsText) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
