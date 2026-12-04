package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DavetimEvent
import com.example.data.model.PrepTask
import com.example.data.model.TaskPriority
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.Stage3PlanningEngines
import com.example.util.TimelineDateShiftPlan
import com.example.util.TimelineMilestoneDraft
import java.util.Calendar
import java.util.Locale

private enum class TimelineDisplayMode {
    LIST,
    CALENDAR
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    event: DavetimEvent?,
    tasksState: UiState<List<PrepTask>>,
    onBack: () -> Unit,
    onToggleTask: (eventId: String, taskId: String, completed: Boolean) -> Unit,
    onImportMilestones: (eventId: String, drafts: List<TimelineMilestoneDraft>) -> Unit,
    onShiftEventDateAndTasks: (
        event: DavetimEvent,
        newDateLabel: String,
        newDateMillis: Long,
        plan: TimelineDateShiftPlan
    ) -> Unit,
    onOpenPrepTasks: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val nowMillis = remember { System.currentTimeMillis() }

    var displayMode by remember { mutableStateOf(TimelineDisplayMode.LIST) }
    var showReversePreviewDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingNewEventMillis by remember { mutableLongStateOf(0L) }
    var pendingShiftPlan by remember { mutableStateOf<TimelineDateShiftPlan?>(null) }

    val initialCal = remember(event?.id, event?.eventDateMillis) {
        Calendar.getInstance().apply {
            timeInMillis = if (event != null && event.eventDateMillis > 0L) event.eventDateMillis else nowMillis
        }
    }
    var calYear by remember(event?.id) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var calMonth by remember(event?.id) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDayStartMillis by remember(event?.id) {
        mutableLongStateOf(
            if (event != null && event.eventDateMillis > 0L) {
                Stage3PlanningEngines.startOfDayMillis(event.eventDateMillis)
            } else {
                Stage3PlanningEngines.startOfDayMillis(nowMillis)
            }
        )
    }

    if (event != null && showReversePreviewDialog) {
        val reverseMilestones = remember(event.id, event.eventDateMillis, event.eventType) {
            Stage3PlanningEngines.generateReverseMilestones(event, nowMillis)
        }
        val trLocale = remember { Locale("tr", "TR") }
        val existingTitles = remember(tasks) { tasks.map { it.title.trim().lowercase(trLocale) }.toSet() }
        var selectedTitles by remember(reverseMilestones) {
            mutableStateOf(
                reverseMilestones
                    .filter { it.title.trim().lowercase(trLocale) !in existingTitles }
                    .map { it.title }
                    .toSet()
            )
        }
        AlertDialog(
            onDismissRequest = { showReversePreviewDialog = false },
            title = {
                Text(
                    text = "Ters Zaman Çizelgesi (${event.eventType})",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (event.eventDateMillis > 0L) {
                            "${event.eventDate} tarihinden geriye doğru hesaplanan kilometre taşları. Takvime eklemek istediklerinizi onaylayın:"
                        } else {
                            "Etkinlik tarihi belirlenmediği için 30 gün sonrası referans alınarak hesaplandı."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    reverseMilestones.forEach { draft ->
                        val alreadyExists = draft.title.trim().lowercase(trLocale) in existingTitles
                        val checked = draft.title in selectedTitles
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (alreadyExists) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (checked) extras.coralAccent else extras.cardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !alreadyExists) {
                                    selectedTitles = if (checked) selectedTitles - draft.title else selectedTitles + draft.title
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Checkbox(
                                    checked = alreadyExists || checked,
                                    enabled = !alreadyExists,
                                    onCheckedChange = {
                                        selectedTitles = if (checked) selectedTitles - draft.title else selectedTitles + draft.title
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = extras.coralAccent)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = draft.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${draft.dueDateLabel} (${draft.relativeTimingLabel}) • ${draft.category}" +
                                            when {
                                                alreadyExists -> " • Zaten mevcut"
                                                draft.isAlreadyPast -> " • Tarihi geçmiş"
                                                else -> ""
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (draft.isAlreadyPast && !alreadyExists) extras.amberText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = draft.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = reverseMilestones.filter { it.title in selectedTitles }
                        if (chosen.isNotEmpty()) {
                            onImportMilestones(event.id, chosen)
                        }
                        showReversePreviewDialog = false
                    },
                    enabled = selectedTitles.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("confirm_import_timeline_button")
                ) {
                    Text("Seçilenleri Takvime Ekle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReversePreviewDialog = false }) { Text("Vazgeç") }
            }
        )
    }

    if (event != null && showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (event.eventDateMillis > 0L) event.eventDateMillis else nowMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = pickerState.selectedDateMillis
                        showDatePicker = false
                        if (picked != null) {
                            val cleanNew = Stage3PlanningEngines.startOfDayMillis(picked)
                            val plan = Stage3PlanningEngines.computeShiftedTaskUpdates(
                                tasks = tasks,
                                oldEventMillis = event.eventDateMillis,
                                newEventMillis = cleanNew
                            )
                            pendingNewEventMillis = cleanNew
                            pendingShiftPlan = plan
                        }
                    }
                ) { Text("Devam Et") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Vazgeç") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val shiftPlan = pendingShiftPlan
    if (event != null && shiftPlan != null && pendingNewEventMillis > 0L) {
        val newLabel = Stage3PlanningEngines.formatDateTr(pendingNewEventMillis)
        AlertDialog(
            onDismissRequest = {
                pendingShiftPlan = null
                pendingNewEventMillis = 0L
            },
            title = {
                Text(
                    text = "Tarih Değişikliğini Onayla",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Etkinlik tarihi ${event.eventDate} → $newLabel olarak güncellenecek.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "• ${shiftPlan.updates.size} açık görev yeni tarihe göre (${shiftPlan.deltaDays} gün) otomatik kaydırılacak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• ${shiftPlan.preservedCompletedCount} tamamlanmış görevin tarihi kesinlikle korunacak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.sageText
                            )
                            if (shiftPlan.unscheduledActiveCount > 0) {
                                Text(
                                    text = "• Tarihi olmayan ${shiftPlan.unscheduledActiveCount} açık görev değiştirilmeyecek.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShiftEventDateAndTasks(event, newLabel, pendingNewEventMillis, shiftPlan)
                        pendingShiftPlan = null
                        pendingNewEventMillis = 0L
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("confirm_shift_event_date_button")
                ) {
                    Text("Onayla ve Güncelle")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingShiftPlan = null
                        pendingNewEventMillis = 0L
                    }
                ) { Text("Vazgeç") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Akıllı Zaman Çizelgesi",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (event != null) {
                            Text(
                                text = "${event.title} • ${event.eventDate}",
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
                    icon = Icons.Filled.Schedule,
                    title = "Aktif Organizasyon Yok",
                    subtitle = "Zaman çizelgesi oluşturmak için önce bir organizasyon seçin veya oluşturun."
                )
            }
            return@Scaffold
        }

        if (tasksState is UiState.Loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = extras.coralAccent)
            }
            return@Scaffold
        }

        val conflictSummary = remember(event, tasks, nowMillis) {
            Stage3PlanningEngines.detectTimelineConflicts(event, tasks, nowMillis)
        }
        val activeScheduled = remember(tasks) {
            tasks.filter { !it.isDone() && it.dueDateMillis > 0L }.sortedBy { it.dueDateMillis }
        }
        val activeUnscheduled = remember(tasks) {
            tasks.filter { !it.isDone() && it.dueDateMillis <= 0L }
        }
        val completedTasks = remember(tasks) {
            tasks.filter { it.isDone() }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Action Controls Card
            item {
                EditorialCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialPrimaryButton(
                                onClick = { showReversePreviewDialog = true },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("timeline_generate_reverse_button")
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ters Plan Oluştur", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, extras.coralAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("timeline_shift_date_button")
                            ) {
                                Icon(
                                    Icons.Filled.EditCalendar,
                                    contentDescription = null,
                                    tint = extras.coralAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Tarihi Kaydır",
                                    color = extras.coralAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // List / Calendar Mode Toggle
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = displayMode == TimelineDisplayMode.LIST,
                                onClick = { displayMode = TimelineDisplayMode.LIST },
                                leadingIcon = {
                                    Icon(Icons.Filled.ViewList, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Liste Görünümü") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier.testTag("timeline_mode_list")
                            )
                            FilterChip(
                                selected = displayMode == TimelineDisplayMode.CALENDAR,
                                onClick = { displayMode = TimelineDisplayMode.CALENDAR },
                                leadingIcon = {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Takvim Görünümü") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier.testTag("timeline_mode_calendar")
                            )
                            OutlinedButton(
                                onClick = onOpenPrepTasks,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Görev Ekle / Düzenle", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Conflict & Overdue Detection Banner
            if (conflictSummary.hasConflicts) {
                item {
                    EditorialCard(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = extras.amberContainer.copy(alpha = 0.65f),
                        borderColor = extras.amberText.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timeline_conflict_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = extras.amberText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Takvim Çakışma & Gecikme Uyarıları",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (conflictSummary.overdueTasks.isNotEmpty()) {
                                Text(
                                    text = "• ${conflictSummary.overdueTasks.size} gecikmiş görev var (${conflictSummary.overdueTasks.take(2).joinToString { it.title }}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.crimsonText
                                )
                            }
                            if (conflictSummary.afterEventTasks.isNotEmpty()) {
                                Text(
                                    text = "• ${conflictSummary.afterEventTasks.size} açık görev etkinlik tarihinden sonraya planlanmış görünüyor.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (conflictSummary.congestedDays.isNotEmpty()) {
                                val topDay = conflictSummary.congestedDays.first()
                                Text(
                                    text = "• Yoğun gün: ${topDay.first} tarihinde ${topDay.second.size} görev çakışıyor.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (displayMode == TimelineDisplayMode.CALENDAR) {
                item {
                    TimelineMonthCalendarCard(
                        year = calYear,
                        monthZeroBased = calMonth,
                        event = event,
                        tasks = tasks,
                        selectedDayStartMillis = selectedDayStartMillis,
                        onPreviousMonth = {
                            if (calMonth == 0) {
                                calMonth = 11
                                calYear -= 1
                            } else {
                                calMonth -= 1
                            }
                        },
                        onNextMonth = {
                            if (calMonth == 11) {
                                calMonth = 0
                                calYear += 1
                            } else {
                                calMonth += 1
                            }
                        },
                        onSelectDay = { dayStart -> selectedDayStartMillis = dayStart }
                    )
                }

                val dayTasks = tasks.filter {
                    it.dueDateMillis > 0L && Stage3PlanningEngines.startOfDayMillis(it.dueDateMillis) == selectedDayStartMillis
                }
                val selectedDayLabel = Stage3PlanningEngines.formatDateTr(selectedDayStartMillis)
                item {
                    Text(
                        text = "$selectedDayLabel Görevleri (${dayTasks.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (dayTasks.isEmpty()) {
                    item {
                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (event.eventDateMillis > 0L &&
                                    Stage3PlanningEngines.startOfDayMillis(event.eventDateMillis) == selectedDayStartMillis
                                ) {
                                    "Bu gün etkinlik gününüz! (${event.title} • ${event.startTime})"
                                } else {
                                    "Bu güne atanmış bir hazırlık görevi bulunmuyor."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(dayTasks, key = { "cal_${it.id}" }) { task ->
                        TimelineTaskRowCard(
                            event = event,
                            task = task,
                            nowMillis = nowMillis,
                            onToggle = { onToggleTask(event.id, task.id, !task.isDone()) }
                        )
                    }
                }
            } else {
                if (tasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.CalendarMonth,
                            title = "Zaman Çizelgesi Henüz Boş",
                            subtitle = "Yukarıdaki \"Ters Plan Oluştur\" düğmesiyle etkinlik tarihine göre otomatik adımlar oluşturabilirsiniz."
                        )
                    }
                } else {
                    if (activeScheduled.isNotEmpty()) {
                        item {
                            Text(
                                text = "Tarihli Zaman Çizelgesi (${activeScheduled.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        items(activeScheduled, key = { "sched_${it.id}" }) { task ->
                            TimelineTaskRowCard(
                                event = event,
                                task = task,
                                nowMillis = nowMillis,
                                onToggle = { onToggleTask(event.id, task.id, !task.isDone()) }
                            )
                        }
                    }

                    if (activeUnscheduled.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tarih Atanmamış Görevler (${activeUnscheduled.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        items(activeUnscheduled, key = { "unsched_${it.id}" }) { task ->
                            TimelineTaskRowCard(
                                event = event,
                                task = task,
                                nowMillis = nowMillis,
                                onToggle = { onToggleTask(event.id, task.id, !task.isDone()) }
                            )
                        }
                    }

                    if (completedTasks.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tamamlanan Adımlar (${completedTasks.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extras.sageText
                            )
                        }
                        items(completedTasks, key = { "done_${it.id}" }) { task ->
                            TimelineTaskRowCard(
                                event = event,
                                task = task,
                                nowMillis = nowMillis,
                                onToggle = { onToggleTask(event.id, task.id, !task.isDone()) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTaskRowCard(
    event: DavetimEvent,
    task: PrepTask,
    nowMillis: Long,
    onToggle: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val isDone = task.isDone()
    val isOverdue = task.isOverdue(nowMillis)
    val isAfterEvent = !isDone &&
        event.eventDateMillis > 0L &&
        task.dueDateMillis > Stage3PlanningEngines.endOfDayMillis(event.eventDateMillis)

    EditorialCard(
        shape = RoundedCornerShape(18.dp),
        borderColor = when {
            isOverdue -> extras.crimsonText.copy(alpha = 0.55f)
            isAfterEvent -> extras.amberText.copy(alpha = 0.65f)
            else -> extras.cardBorder
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (isDone) "Tamamlandı" else "Tamamlanmadı",
                tint = if (isDone) extras.sageText else extras.coralAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                val datePart = if (task.dueDateMillis > 0L) {
                    Stage3PlanningEngines.formatDateTr(task.dueDateMillis)
                } else {
                    task.dueDateLabel?.takeIf { it.isNotBlank() } ?: "Tarihsiz"
                }
                val warnPart = when {
                    isOverdue -> "Gecikmiş"
                    isAfterEvent -> "Etkinlik sonrası!"
                    else -> null
                }
                Text(
                    text = listOfNotNull(
                        datePart,
                        task.category,
                        task.resolvedPriority().labelTr,
                        warnPart
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isOverdue -> extras.crimsonText
                        isAfterEvent -> extras.amberText
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (!task.description.isNullOrBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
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
private fun TimelineMonthCalendarCard(
    year: Int,
    monthZeroBased: Int,
    event: DavetimEvent,
    tasks: List<PrepTask>,
    selectedDayStartMillis: Long,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val eventDayStart = remember(event.eventDateMillis) {
        if (event.eventDateMillis > 0L) Stage3PlanningEngines.startOfDayMillis(event.eventDateMillis) else -1L
    }
    val taskCountsByDay = remember(tasks) {
        tasks.filter { it.dueDateMillis > 0L }
            .groupBy { Stage3PlanningEngines.startOfDayMillis(it.dueDateMillis) }
            .mapValues { it.value.size }
    }

    val monthCal = remember(year, monthZeroBased) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2
    val leadingEmptySlots = (firstDayOfWeek - Calendar.MONDAY + 7) % 7
    val totalCells = ((leadingEmptySlots + daysInMonth + 6) / 7) * 7

    EditorialCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timeline_calendar_grid")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Önceki Ay")
                }
                Text(
                    text = Stage3PlanningEngines.formatMonthYearTr(year, monthZeroBased),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Sonraki Ay")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = extras.cardBorder.copy(alpha = 0.6f))

            val rows = totalCells / 7
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val dayNum = cellIndex - leadingEmptySlots + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val cellDayMillis = remember(year, monthZeroBased, dayNum) {
                                Calendar.getInstance().apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, monthZeroBased)
                                    set(Calendar.DAY_OF_MONTH, dayNum)
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis
                            }
                            val isSelected = cellDayMillis == selectedDayStartMillis
                            val isEventDay = cellDayMillis == eventDayStart
                            val count = taskCountsByDay[cellDayMillis] ?: 0

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> extras.coralAccent
                                            isEventDay -> extras.coralAccent.copy(alpha = 0.16f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isEventDay && !isSelected) 1.5.dp else 0.dp,
                                        color = if (isEventDay && !isSelected) extras.coralAccent else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectDay(cellDayMillis) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected || isEventDay) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (count > 0 || isEventDay) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (isEventDay) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color.White else extras.coralAccent)
                                                )
                                            }
                                            if (count > 0) {
                                                Text(
                                                    text = "$count",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    color = if (isSelected) Color.White.copy(alpha = 0.9f) else extras.sageText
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
        }
    }
}
