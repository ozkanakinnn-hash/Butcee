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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderFocusScreen(
    medication: Medication,
    scheduledTime: String,
    currentLog: DoseLog?,
    nextScheduledTime: String?,
    use24Hour: Boolean,
    canConfirm: Boolean,
    uiMode: UiMode = UiMode.STANDARD,
    onMarkTaken: () -> Unit,
    onSnooze: (Int) -> Unit,
    onSkip: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val status = DoseStatus.fromRaw(currentLog?.status)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.get("reminder_title")) },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp).testTag("reminder_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.get("back"))
                    }
                }
            )
        }
    ) { padding ->
        CareLoopAtmosphericBackground(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    MedicationAppearanceBadge(
                        shapeType = medication.shapeType,
                        colorToken = medication.colorToken,
                        photoUri = medication.photoUri,
                        contentDescriptionText = medication.name,
                        size = 92.dp
                    )

                    CareLoopStatusBadge(status = status)

                    Text(
                        text = strings.get("reminder_time_now"),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "${medication.name} • ${RegionalFormatter.wrapLtrIfRtl(medication.dosage, strings.language)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )

                    if (medication.appearanceTag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.mintContainer
                        ) {
                            Text(
                                text = medication.appearanceTag,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = RegionalFormatter.formatTimeString(scheduledTime, use24Hour, strings.language),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (medication.instructions.isNotBlank()) {
                        CareLoopCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(medication.instructions, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    if (status == DoseStatus.NOT_CONFIRMED || status == DoseStatus.UPCOMING) {
                        CareLoopCard(containerColor = ext.snoozedContainer) {
                            Text(
                                text = strings.get("reminder_not_confirmed_notice"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.snoozed,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (canConfirm) {
                        val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
                        Button(
                            onClick = {
                                onMarkTaken()
                                onClose()
                            },
                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = btnHeight.coerceAtLeast(58.dp))
                                .testTag("reminder_mark_taken_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Spacer(Modifier.size(10.dp))
                            Text(strings.get("action_mark_taken"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    onSnooze(15)
                                    onClose()
                                },
                                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("reminder_snooze_15_button")
                            ) {
                                Icon(Icons.Filled.Snooze, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text(strings.get("action_snooze_15"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    onSnooze(30)
                                    onClose()
                                },
                                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                                modifier = Modifier.weight(1f).heightIn(min = btnHeight).testTag("reminder_snooze_30_button")
                            ) {
                                Icon(Icons.Filled.Snooze, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text(strings.get("action_snooze_30"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onSkip()
                                onClose()
                            },
                            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                            modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("reminder_skip_button")
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(strings.get("action_skip"))
                        }
                    }

                    Text(
                        text = strings.get("reminder_safety_note"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (nextScheduledTime != null) {
                        CareLoopCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.WbSunny, contentDescription = null, tint = ext.snoozed)
                                Column {
                                    Text(strings.get("next_dose"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        RegionalFormatter.formatTimeString(nextScheduledTime, use24Hour, strings.language),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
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
