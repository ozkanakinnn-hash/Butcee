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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun BentoAdherenceHeroCard(
    doses: List<ScheduledDoseItem>,
    canViewMeds: Boolean,
    canViewDoseStatus: Boolean,
    selectedDateLabel: String,
    isTodaySelected: Boolean,
    onBackToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val totalCount = doses.size
    val (adherencePct, takenCount) = if (canViewMeds && canViewDoseStatus) {
        TodayBentoPlanner.computeAdherence(doses)
    } else {
        0 to 0
    }
    val remainingCount = if (canViewMeds && canViewDoseStatus) {
        doses.count { it.status != DoseStatus.TAKEN && it.status != DoseStatus.SKIPPED }
    } else 0
    val unconfirmedCount = if (canViewMeds && canViewDoseStatus) {
        doses.count { it.status == DoseStatus.NOT_CONFIRMED }
    } else 0

    val ringAccent = when {
        unconfirmedCount > 0 -> ext.alert
        remainingCount > 0 -> ext.warningAccent
        else -> ext.taken
    }
    val containerColor = when {
        unconfirmedCount > 0 -> ext.alertContainer
        totalCount > 0 && remainingCount == 0 -> ext.mintContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val statusLine = when {
        !canViewMeds || !canViewDoseStatus -> strings.get("health_priority_subtitle")
        totalCount == 0 -> if (isTodaySelected) strings.get("today_status_no_meds") else strings.get("bento_selected_day_empty")
        unconfirmedCount > 0 -> strings.get("today_status_unconfirmed", unconfirmedCount)
        remainingCount > 0 -> strings.get("today_status_pending", remainingCount)
        else -> strings.get("today_status_all_confirmed")
    }

    CareLoopCard(
        containerColor = containerColor,
        modifier = modifier.testTag("bento_adherence_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AdherenceProgressRing(
                progress = if (totalCount > 0 && canViewMeds && canViewDoseStatus) takenCount.toFloat() / totalCount else 0f,
                percentageText = if (totalCount > 0 && canViewMeds && canViewDoseStatus) "$adherencePct%" else "—",
                size = 86.dp,
                strokeWidth = 9.dp,
                accentColor = ringAccent
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.get("bento_adherence_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isTodaySelected) {
                        TextButton(
                            onClick = onBackToToday,
                            modifier = Modifier.testTag("weekly_back_to_today_button")
                        ) {
                            Text(strings.get("bento_back_to_today"))
                        }
                    }
                }
                if (totalCount > 0 && canViewMeds && canViewDoseStatus) {
                    Text(
                        text = strings.get("bento_adherence_fraction", takenCount, totalCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                AnimatedContent(
                    targetState = "$selectedDateLabel: $statusLine",
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "adherence_status_anim"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun BentoWeeklyDateSelectorCard(
    days: List<WeekDayItem>,
    selectedDateKey: String,
    onSelectDateKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended

    CareLoopCard(
        contentPadding = 12.dp,
        modifier = modifier.testTag("bento_weekly_selector")
    ) {
        Text(
            text = strings.get("bento_weekly_schedule"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            days.forEach { day ->
                val isSelected = day.dateKey == selectedDateKey
                val bg = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    day.isToday -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                }
                val fg = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val subFg = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val dotColor = when (day.marker) {
                    DayAdherenceMarker.ALL_TAKEN -> if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.taken
                    DayAdherenceMarker.ALL_SKIPPED -> if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.skipped
                    DayAdherenceMarker.ATTENTION -> if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.alert
                    DayAdherenceMarker.SCHEDULED -> if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.warningAccent
                    DayAdherenceMarker.NONE -> Color.Transparent
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    border = if (day.isToday && !isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectDateKey(day.dateKey) }
                        .testTag("week_day_${day.isoDow}")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = day.shortDayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = subFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = day.dayOfMonth,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BentoNextMedicationCard(
    nextDose: ScheduledDoseItem?,
    hasAnyMedicationsToday: Boolean,
    uiMode: UiMode,
    use24Hour: Boolean,
    canViewDoseStatus: Boolean,
    canConfirm: Boolean,
    canEditMeds: Boolean,
    onOpenFocus: (ScheduledDoseItem) -> Unit,
    onMarkTaken: (ScheduledDoseItem) -> Unit,
    onSnooze15: (ScheduledDoseItem) -> Unit,
    onOpenAddMedication: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)

    if (nextDose != null) {
        val timeLabel = RegionalFormatter.formatTimeString(nextDose.scheduledTime, use24Hour, strings.language)
        val isOverdue = nextDose.status == DoseStatus.NOT_CONFIRMED
        CareLoopCard(
            containerColor = if (isOverdue) ext.alertContainer.copy(alpha = 0.7f).compositeOver(MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface,
            borderColor = if (isOverdue) ext.alert.copy(alpha = 0.5f) else ext.cardBorder,
            onClick = if (canViewDoseStatus) { { onOpenFocus(nextDose) } } else null,
            modifier = modifier.testTag("bento_next_med_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MedicationAppearanceBadge(
                        shapeType = nextDose.medication.shapeType,
                        colorToken = nextDose.medication.colorToken,
                        photoUri = nextDose.medication.photoUri,
                        contentDescriptionText = nextDose.medication.name,
                        size = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.get("bento_next_medication")} • $timeLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isOverdue) ext.alert else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = nextDose.medication.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = RegionalFormatter.wrapLtrIfRtl(nextDose.medication.dosage, strings.language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (canViewDoseStatus) {
                    CareLoopStatusBadge(status = nextDose.status)
                }
            }

            if (canConfirm && canViewDoseStatus) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onMarkTaken(nextDose) },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = btnHeight)
                            .testTag("next_med_taken_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(strings.get("action_mark_taken"), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                    FilledTonalButton(
                        onClick = { onSnooze15(nextDose) },
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ext.warningContainer,
                            contentColor = ext.warningOnContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = btnHeight)
                            .testTag("next_med_snooze_button")
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(strings.get("action_snooze_15"), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    } else {
        CareLoopCard(
            containerColor = ext.mintContainer.copy(alpha = 0.75f).compositeOver(MaterialTheme.colorScheme.surface),
            modifier = modifier.testTag("bento_next_med_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.get("bento_next_medication"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasAnyMedicationsToday) strings.get("bento_all_doses_done") else strings.get("today_status_no_meds"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasAnyMedicationsToday && canEditMeds && uiMode != UiMode.CHILD) {
                    FilledTonalButton(
                        onClick = onOpenAddMedication,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier.heightIn(min = btnHeight).testTag("next_med_empty_add_button")
                    ) {
                        Text(strings.get("add_medication"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun BentoWaterSummaryTile(
    waterMl: Long,
    waterGoalMl: Long,
    uiMode: UiMode,
    onAddWater: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    val progress = (waterMl.toFloat() / waterGoalMl.coerceAtLeast(1L)).coerceIn(0f, 1f)

    CareLoopCard(
        modifier = modifier.fillMaxHeight().testTag("bento_water_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.LocalDrink, contentDescription = strings.get("water_intake"), tint = MaterialTheme.colorScheme.primary)
            Text(
                text = strings.get("water_intake"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = RegionalFormatter.wrapLtrIfRtl("$waterMl / $waterGoalMl ml", strings.language),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = CareLoopTheme.extended.ringTrack
        )
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onAddWater,
            shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
            modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("add_water_button")
        ) {
            Text(strings.get("add_water_250"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun BentoUpcomingAppointmentTile(
    nextAppointment: Appointment?,
    use24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended

    CareLoopCard(
        onClick = onClick,
        containerColor = if (nextAppointment != null) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f).compositeOver(MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxHeight().testTag("bento_appointment_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = strings.get("quick_appointment_label"), tint = ext.warningOnContainer)
            Text(
                text = strings.get("quick_appointment_label"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        if (nextAppointment != null) {
            Text(
                text = nextAppointment.doctorName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (nextAppointment.specialty.isNotBlank() || nextAppointment.clinicName.isNotBlank()) {
                Text(
                    text = listOf(nextAppointment.specialty, nextAppointment.clinicName)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${RegionalFormatter.formatShortDate(nextAppointment.appointmentEpochMs, strings.language)} • ${
                    RegionalFormatter.formatTime(nextAppointment.appointmentEpochMs, use24Hour, strings.language)
                }",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = strings.get("empty_appointments"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BentoLowStockTile(
    lowStockMeds: List<Medication>,
    totalTrackedMeds: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val hasLow = lowStockMeds.isNotEmpty()

    CareLoopCard(
        onClick = onClick,
        containerColor = if (hasLow) ext.warningContainer else MaterialTheme.colorScheme.surface,
        borderColor = if (hasLow) ext.warningAccent.copy(alpha = 0.65f) else ext.cardBorder,
        modifier = modifier.fillMaxHeight().testTag("bento_low_stock_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (hasLow) Icons.Filled.WarningAmber else Icons.Filled.Inventory2,
                contentDescription = strings.get("bento_low_stock_title"),
                tint = if (hasLow) ext.warningOnContainer else MaterialTheme.colorScheme.primary
            )
            Text(
                text = strings.get("bento_low_stock_title"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        if (hasLow) {
            Text(
                text = strings.get("bento_low_stock_count", lowStockMeds.size),
                style = MaterialTheme.typography.labelLarge,
                color = ext.warningOnContainer
            )
            Spacer(Modifier.height(4.dp))
            lowStockMeds.take(2).forEach { med ->
                Text(
                    text = "• ${med.name}: ${strings.get("stock_remaining", med.stockQuantity.toInt())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = if (totalTrackedMeds == 0) strings.get("today_status_no_meds") else strings.get("bento_low_stock_ok"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BentoFamilySummaryTile(
    profiles: List<PatientProfile>,
    caregiverCount: Int,
    unreadAlerts: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended

    CareLoopCard(
        onClick = onClick,
        containerColor = if (unreadAlerts > 0) ext.alertContainer.copy(alpha = 0.6f).compositeOver(MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxHeight().testTag("bento_family_summary_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.FamilyRestroom,
                contentDescription = strings.get("bento_family_health"),
                tint = if (unreadAlerts > 0) ext.alert else MaterialTheme.colorScheme.primary
            )
            Text(
                text = strings.get("bento_family_health"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        if (profiles.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                profiles.take(3).forEach { profile ->
                    CareLoopAvatar(photoUri = profile.photoUri, name = profile.fullName, size = 28.dp)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = strings.get("bento_family_stats", profiles.size, caregiverCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (unreadAlerts > 0) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = strings.get("bento_alerts_open", unreadAlerts),
                style = MaterialTheme.typography.labelMedium,
                color = ext.alert,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BentoRoutineWalkCard(
    walkMin: Long,
    walkGoalMin: Long,
    uiMode: UiMode,
    canCustomizeGoals: Boolean,
    onAddWalk: () -> Unit,
    onCustomizeGoals: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    val progress = (walkMin.toFloat() / walkGoalMin.coerceAtLeast(1L)).coerceIn(0f, 1f)

    CareLoopCard(modifier = modifier.testTag("bento_walk_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.DirectionsWalk,
                contentDescription = strings.get("walking_movement"),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.get("walking_movement"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = RegionalFormatter.wrapLtrIfRtl("$walkMin / $walkGoalMin min", strings.language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = CareLoopTheme.extended.ringTrack
                )
            }
            FilledTonalButton(
                onClick = onAddWalk,
                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                modifier = Modifier.heightIn(min = btnHeight).testTag("add_walk_button")
            ) {
                Text(strings.get("add_walk_10"), maxLines = 1)
            }
        }
        if (canCustomizeGoals) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onCustomizeGoals,
                    modifier = Modifier.testTag("customize_routine_goals_button")
                ) {
                    Text(strings.get("routine_goals"))
                }
            }
        }
    }
}

@Composable
fun TimelineDoseRow(
    dose: ScheduledDoseItem,
    isLast: Boolean,
    isTodaySelected: Boolean,
    isFutureDay: Boolean,
    uiMode: UiMode,
    use24Hour: Boolean,
    canViewDoseStatus: Boolean,
    canConfirm: Boolean,
    onOpenFocus: () -> Unit,
    onMarkTaken: () -> Unit,
    onSnooze15: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val timeLabel = RegionalFormatter.formatTimeString(dose.scheduledTime, use24Hour, strings.language)
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)

    val nodeColor = when {
        isFutureDay -> MaterialTheme.colorScheme.outline
        dose.status == DoseStatus.TAKEN -> ext.taken
        dose.status == DoseStatus.NOT_CONFIRMED -> ext.alert
        dose.status == DoseStatus.SNOOZED -> ext.warningAccent
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Timeline time + connector node
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(58.dp).padding(top = 6.dp)
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (isFutureDay) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(52.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        CareLoopCard(
            onClick = if (canViewDoseStatus && isTodaySelected) onOpenFocus else null,
            modifier = Modifier
                .weight(1f)
                .testTag("today_dose_card_${dose.medication.id}_${dose.slotIndex}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MedicationAppearanceBadge(
                    shapeType = dose.medication.shapeType,
                    colorToken = dose.medication.colorToken,
                    photoUri = dose.medication.photoUri,
                    contentDescriptionText = dose.medication.name,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dose.medication.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = RegionalFormatter.wrapLtrIfRtl(dose.medication.dosage, strings.language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canViewDoseStatus) {
                    if (isFutureDay) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(strings.get("bento_future_preview"), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else {
                        CareLoopStatusBadge(status = dose.status)
                    }
                }
            }

            if (isTodaySelected && canConfirm && canViewDoseStatus && dose.status != DoseStatus.TAKEN) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onMarkTaken,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = btnHeight)
                            .testTag("dose_taken_btn_${dose.medication.id}_${dose.slotIndex}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(strings.get("action_mark_taken"), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                    FilledTonalButton(
                        onClick = onSnooze15,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = btnHeight)
                            .testTag("dose_snooze_btn_${dose.medication.id}_${dose.slotIndex}")
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(strings.get("action_snooze_15"), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
