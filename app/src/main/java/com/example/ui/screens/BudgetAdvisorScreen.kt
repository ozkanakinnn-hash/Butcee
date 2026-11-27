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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiBudgetAdviceResult
import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.PrepTask
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.Stage2InsightsAnalyzer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetAdvisorScreen(
    event: DavetimEvent?,
    budgetConfig: BudgetConfig?,
    expensesState: UiState<List<ExpenseItem>>,
    tasks: List<PrepTask>,
    aiAdviceState: UiState<AiBudgetAdviceResult>?,
    onBack: () -> Unit,
    onSaveBudgetConfig: (eventId: String, totalBudgetTl: Long, warningThresholdPercent: Long, notes: String?) -> Unit,
    onAddExpense: (
        eventId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ) -> Unit,
    onUpdateExpense: (
        eventId: String,
        expenseId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ) -> Unit,
    onToggleExpensePayment: (eventId: String, item: ExpenseItem) -> Unit,
    onDeleteExpense: (eventId: String, expenseId: String) -> Unit,
    onAnalyzeBudgetWithAi: (DavetimEvent) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }

    var showBudgetConfigDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseItem?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseItem?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<BudgetCategory?>(null) }
    var selectedPaymentFilter by remember { mutableStateOf<ExpensePaymentStatus?>(null) }

    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val metrics = remember(budgetConfig, expenses, tasks) {
        Stage2InsightsAnalyzer.computeBudgetMetrics(budgetConfig, expenses, tasks)
    }

    if (event != null && showBudgetConfigDialog) {
        BudgetConfigDialog(
            initialConfig = budgetConfig,
            onDismiss = { showBudgetConfigDialog = false },
            onSave = { totalTl, threshold, notes ->
                onSaveBudgetConfig(event.id, totalTl, threshold, notes)
                showBudgetConfigDialog = false
            }
        )
    }

    if (event != null && (showExpenseDialog || editingExpense != null)) {
        ExpenseEditorDialog(
            initialExpense = editingExpense,
            onDismiss = {
                showExpenseDialog = false
                editingExpense = null
            },
            onSave = { title, cat, planned, actual, paid, status, vendor, note ->
                val target = editingExpense
                if (target == null) {
                    onAddExpense(event.id, title, cat, planned, actual, paid, status, vendor, note)
                } else {
                    onUpdateExpense(event.id, target.id, title, cat, planned, actual, paid, status, vendor, note)
                }
                showExpenseDialog = false
                editingExpense = null
            }
        )
    }

    val pendingDelete = deletingExpense
    if (event != null && pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("Harcama Kalemini Sil") },
            text = { Text("\"${pendingDelete.title}\" bütçe listesinden silinsin mi?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExpense(event.id, pendingDelete.id)
                        deletingExpense = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.crimsonText, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_expense_button")
                ) { Text("Evet, Sil") }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) { Text("Vazgeç") }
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
                            text = "Bütçe & Maliyet Danışmanı",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (event != null) {
                            Text(
                                text = "${event.title} • ${atmosphere.moodLabel}",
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
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            if (event != null) {
                FloatingActionButton(
                    onClick = { showExpenseDialog = true },
                    shape = CircleShape,
                    containerColor = extras.coralAccent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_expense_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Harcama Kalemi Ekle")
                }
            }
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "Aktif Organizasyon Yok",
                    subtitle = "Bütçe takibi için önce bir organizasyon oluşturun."
                )
            }
            return@Scaffold
        }

        when (expensesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = extras.coralAccent)
                }
                return@Scaffold
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Bütçe Verileri Yüklenemedi",
                        subtitle = expensesState.message
                    )
                }
                return@Scaffold
            }
            is UiState.Success -> Unit
        }

        val visibleExpenses = expenses.filter { item ->
            val catOk = selectedCategoryFilter == null || item.resolvedCategory() == selectedCategoryFilter
            val payOk = selectedPaymentFilter == null || item.resolvedPaymentStatus() == selectedPaymentFilter
            catOk && payOk
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Budget Overview Card
            item {
                val barColor = when {
                    metrics.isOverBudget -> extras.crimsonText
                    metrics.isThresholdReached -> extras.amberText
                    else -> extras.sageText
                }
                val progressFraction = if (metrics.totalBudgetTl <= 0L) 0f
                else (metrics.committedTotalTl.toFloat() / metrics.totalBudgetTl.toFloat()).coerceIn(0f, 1f)

                EditorialCard(
                    containerColor = extras.blushAccent.copy(alpha = if (extras.isDark) 0.28f else 0.36f),
                    borderColor = extras.blushAccent,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "bütçe planım",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = GreatVibesFamily,
                                        fontSize = 21.sp
                                    ),
                                    color = extras.coralDeep
                                )
                                Text(
                                    text = if (metrics.totalBudgetTl > 0L) {
                                        "Hedef: ${Stage2InsightsAnalyzer.formatTl(metrics.totalBudgetTl)}"
                                    } else {
                                        "Hedef Bütçe Belirlenmedi"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedButton(
                                onClick = { showBudgetConfigDialog = true },
                                border = BorderStroke(1.dp, extras.coralAccent),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("edit_budget_config_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (metrics.totalBudgetTl > 0L) "Düzenle" else "Bütçe Belirle",
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (metrics.totalBudgetTl > 0L) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Kullanılan: %${metrics.usedPercent} (Uyarı eşiği %${metrics.warningThresholdPercent})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (metrics.remainingTl >= 0L) {
                                            "Kalan: ${Stage2InsightsAnalyzer.formatTl(metrics.remainingTl)}"
                                        } else {
                                            "Aşım: ${Stage2InsightsAnalyzer.formatTl(-metrics.remainingTl)}"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = barColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }

                        if (metrics.isOverBudget || metrics.isThresholdReached) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (metrics.isOverBudget) extras.crimsonContainer else extras.amberContainer,
                                border = BorderStroke(
                                    0.8.dp,
                                    (if (metrics.isOverBudget) extras.crimsonText else extras.amberText).copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = if (metrics.isOverBudget) extras.crimsonText else extras.amberText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (metrics.isOverBudget) {
                                            "Toplam taahhüt edilen harcama bütçe hedefini ${Stage2InsightsAnalyzer.formatTl(-metrics.remainingTl)} aştı."
                                        } else {
                                            "Bütçenizin %${metrics.usedPercent} kadarına ulaştınız (%${metrics.warningThresholdPercent} uyarı eşiği)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BudgetMetricPill(
                                label = "Plan / Güncel",
                                value = Stage2InsightsAnalyzer.formatTl(metrics.committedTotalTl),
                                accent = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            BudgetMetricPill(
                                label = "Ödenen",
                                value = Stage2InsightsAnalyzer.formatTl(metrics.totalPaidTl),
                                accent = extras.sageText,
                                modifier = Modifier.weight(1f)
                            )
                            BudgetMetricPill(
                                label = "Bekleyen",
                                value = Stage2InsightsAnalyzer.formatTl(metrics.totalPendingTl),
                                accent = extras.coralAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (metrics.taskEstimatedCostTl > 0L) {
                            Text(
                                text = "Açık hazırlık görevlerinde ~${Stage2InsightsAnalyzer.formatTl(metrics.taskEstimatedCostTl)} tahmini maliyet görünüyor.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // AI Budget Advisor Card
            item {
                EditorialCard(shape = RoundedCornerShape(22.dp)) {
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
                                    text = "AI Bütçe & Tasarruf Danışmanı",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Harcama dengesi, aşım riski ve kategori tavsiyeleri",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = extras.coralAccent
                            )
                        }

                        EditorialPrimaryButton(
                            onClick = { onAnalyzeBudgetWithAi(event) },
                            enabled = aiAdviceState !is UiState.Loading,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analyze_budget_ai_button")
                        ) {
                            if (aiAdviceState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Bütçe Analiz Ediliyor...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("AI Bütçe Analizi Al")
                            }
                        }

                        when (aiAdviceState) {
                            is UiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = extras.crimsonContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = aiAdviceState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.crimsonText,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val advice = aiAdviceState.data
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = advice.summaryAssessment,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (advice.warnings.isNotEmpty()) {
                                            Text(
                                                text = "Dikkat Edilmesi Gerekenler",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = extras.crimsonText
                                            )
                                            advice.warnings.forEach { w ->
                                                Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                        if (advice.savingsTips.isNotEmpty()) {
                                            Text(
                                                text = "Tasarruf & Alternatif Önerileri",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = extras.sageText
                                            )
                                            advice.savingsTips.forEach { tip ->
                                                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                        if (advice.categoryRecommendations.isNotEmpty()) {
                                            Text(
                                                text = "Kategori Dağılım Önerileri",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = extras.coralDeep
                                            )
                                            advice.categoryRecommendations.forEach { rec ->
                                                Text("• $rec", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> Unit
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = Stage2InsightsAnalyzer.BUDGET_DISCLAIMER_TR,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Category Breakdown
            val nonEmptyCategories = metrics.categoryBreakdowns.filter { it.itemCount > 0 }
            if (nonEmptyCategories.isNotEmpty()) {
                item {
                    EditorialCard(shape = RoundedCornerShape(22.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Kategori Dağılımı",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val maxCatTotal = nonEmptyCategories.maxOfOrNull { it.actualTl }?.coerceAtLeast(1L) ?: 1L
                            nonEmptyCategories.forEach { breakdown ->
                                val share = (breakdown.actualTl.toFloat() / maxCatTotal.toFloat()).coerceIn(0f, 1f)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedCategoryFilter = if (selectedCategoryFilter == breakdown.category) {
                                                null
                                            } else {
                                                breakdown.category
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${breakdown.category.labelTr} (${breakdown.itemCount})",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = Stage2InsightsAnalyzer.formatTl(breakdown.actualTl),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = extras.coralAccent
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { share },
                                        color = extras.coralAccent,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedPaymentFilter == null,
                                onClick = { selectedPaymentFilter = null },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("Tümü (${expenses.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        items(ExpensePaymentStatus.entries) { st ->
                            val count = expenses.count { it.resolvedPaymentStatus() == st }
                            FilterChip(
                                selected = selectedPaymentFilter == st,
                                onClick = { selectedPaymentFilter = if (selectedPaymentFilter == st) null else st },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("${st.labelTr} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extras.coralAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    if (selectedCategoryFilter != null) {
                        FilterChip(
                            selected = true,
                            onClick = { selectedCategoryFilter = null },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text("Kategori: ${selectedCategoryFilter?.labelTr} ×") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralDeep,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (visibleExpenses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = if (expenses.isEmpty()) "Henüz Harcama Kalemi Yok" else "Filtreye Uygun Kalem Yok",
                        subtitle = if (expenses.isEmpty()) {
                            "Mekân, ikram, fotoğrafçı ve dekor giderlerinizi ekleyerek planlanan ve ödenen bütçenizi takip edin."
                        } else {
                            "Tüm harcama kalemlerini görmek için seçili filtreyi sıfırlayın."
                        },
                        actionLabel = if (expenses.isEmpty()) "Harcama Ekle" else "Filtreleri Sıfırla",
                        onAction = {
                            if (expenses.isEmpty()) showExpenseDialog = true
                            else {
                                selectedCategoryFilter = null
                                selectedPaymentFilter = null
                            }
                        }
                    )
                }
            } else {
                items(visibleExpenses, key = { it.id }) { item ->
                    val status = item.resolvedPaymentStatus()
                    val isPaid = status == ExpensePaymentStatus.PAID
                    val category = item.resolvedCategory()

                    EditorialCard(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("expense_card_${item.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = category.labelTr,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = extras.coralDeep,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!item.vendorName.isNullOrBlank()) {
                                        Text(
                                            text = "Firma: ${item.vendorName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingExpense = item },
                                        modifier = Modifier.testTag("edit_expense_${item.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Düzenle", tint = extras.coralDeep)
                                    }
                                    IconButton(
                                        onClick = { deletingExpense = item },
                                        modifier = Modifier.testTag("delete_expense_${item.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = extras.crimsonText)
                                    }
                                }
                            }

                            HorizontalDivider(color = extras.cardBorder.copy(alpha = 0.7f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Plan: ${Stage2InsightsAnalyzer.formatTl(item.plannedAmountTl)} • Güncel: ${Stage2InsightsAnalyzer.formatTl(item.effectiveCostTl())}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (item.paidAmountTl > 0L) {
                                        Text(
                                            text = "Ödenen: ${Stage2InsightsAnalyzer.formatTl(item.paidAmountTl)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.sageText
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isPaid) extras.sageContainer else extras.amberContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPaid) extras.sageText else extras.amberText
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .minimumInteractiveComponentSize()
                                        .clickable { onToggleExpensePayment(event.id, item) }
                                        .testTag("toggle_expense_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPaid) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = if (isPaid) extras.sageText else extras.amberText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = status.labelTr,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isPaid) extras.sageText else extras.amberText
                                        )
                                    }
                                }
                            }

                            if (!item.note.isNullOrBlank()) {
                                Text(
                                    text = "Not: ${item.note}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val extras = DavetimThemeExtras.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, extras.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BudgetConfigDialog(
    initialConfig: BudgetConfig?,
    onDismiss: () -> Unit,
    onSave: (totalBudgetTl: Long, warningThresholdPercent: Long, notes: String?) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        cursorColor = extras.coralAccent
    )
    var totalBudgetStr by remember(initialConfig) {
        mutableStateOf(initialConfig?.totalBudgetTl?.takeIf { it > 0L }?.toString() ?: "")
    }
    var thresholdStr by remember(initialConfig) {
        mutableStateOf((initialConfig?.warningThresholdPercent ?: 85L).toString())
    }
    var notes by remember(initialConfig) { mutableStateOf(initialConfig?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Toplam Bütçe Hedefi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = totalBudgetStr,
                    onValueChange = { totalBudgetStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Toplam Bütçe Limiti (TL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("budget_total_input")
                )
                OutlinedTextField(
                    value = thresholdStr,
                    onValueChange = { thresholdStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Uyarı Eşiği (%10 - %100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("budget_threshold_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Bütçe Notu (Opsiyonel)") },
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val total = totalBudgetStr.toLongOrNull()?.coerceIn(0L, 1_000_000_000L) ?: 0L
                    val threshold = thresholdStr.toLongOrNull()?.coerceIn(10L, 100L) ?: 85L
                    onSave(total, threshold, notes.ifBlank { null })
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("save_budget_config_button")
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseEditorDialog(
    initialExpense: ExpenseItem?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ) -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        cursorColor = extras.coralAccent
    )
    var title by remember(initialExpense?.id) { mutableStateOf(initialExpense?.title ?: "") }
    var titleError by remember { mutableStateOf(false) }
    var category by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.resolvedCategory() ?: BudgetCategory.MEKAN)
    }
    var plannedStr by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.plannedAmountTl?.takeIf { it > 0L }?.toString() ?: "")
    }
    var actualStr by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.actualAmountTl?.takeIf { it > 0L }?.toString() ?: "")
    }
    var paidStr by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.paidAmountTl?.takeIf { it > 0L }?.toString() ?: "")
    }
    var status by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.resolvedPaymentStatus() ?: ExpensePaymentStatus.PENDING)
    }
    var vendor by remember(initialExpense?.id) { mutableStateOf(initialExpense?.vendorName ?: "") }
    var note by remember(initialExpense?.id) { mutableStateOf(initialExpense?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialExpense == null) "Harcama Kalemi Ekle" else "Harcama Kalemini Düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) titleError = false
                    },
                    label = { Text("Kalem Başlığı *") },
                    isError = titleError,
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )

                Text("Kategori", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BudgetCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(cat.labelTr, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = plannedStr,
                        onValueChange = { plannedStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Planlanan (TL)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("expense_planned_input")
                    )
                    OutlinedTextField(
                        value = actualStr,
                        onValueChange = { actualStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Güncel (TL)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("expense_actual_input")
                    )
                }

                OutlinedTextField(
                    value = paidStr,
                    onValueChange = { paidStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Ödenen Kapora / Tutar (TL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Ödeme Durumu", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpensePaymentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                if (st == ExpensePaymentStatus.PAID && paidStr.isBlank()) {
                                    paidStr = actualStr.ifBlank { plannedStr }
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(st.labelTr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extras.coralAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Firma / Tedarikçi (Opsiyonel)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (Opsiyonel)") },
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        val planned = plannedStr.toLongOrNull()?.coerceIn(0L, 500_000_000L) ?: 0L
                        val actual = actualStr.toLongOrNull()?.coerceIn(0L, 500_000_000L) ?: 0L
                        val effective = if (actual > 0L) actual else planned
                        val paid = paidStr.toLongOrNull()?.coerceIn(0L, 500_000_000L)
                            ?: if (status == ExpensePaymentStatus.PAID) effective else 0L
                        onSave(
                            title.trim(),
                            category,
                            planned,
                            actual,
                            paid,
                            status,
                            vendor.ifBlank { null },
                            note.ifBlank { null }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.coralAccent, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("confirm_save_expense_button")
            ) { Text(if (initialExpense == null) "Ekle" else "Güncelle") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
