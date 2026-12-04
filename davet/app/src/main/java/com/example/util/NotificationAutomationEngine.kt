package com.example.util

import android.content.Context
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class NotificationCategory(val labelTr: String) {
    COUNTDOWN("Geri Sayım"),
    RSVP("Misafir RSVP"),
    TASK("Hazırlık"),
    BUDGET("Bütçe"),
    ALBUM("Anı Albümü")
}

enum class NotificationSeverity(val labelTr: String) {
    URGENT("Acil"),
    ATTENTION("Önemli"),
    INFO("Bilgi")
}

enum class NotificationTargetRoute {
    GUESTS,
    PREP_TASKS,
    BUDGET,
    PHOTOS,
    TIMELINE
}

data class AutomatedNotificationAlert(
    val id: String,
    val category: NotificationCategory,
    val severity: NotificationSeverity,
    val title: String,
    val message: String,
    val actionLabel: String,
    val targetRoute: NotificationTargetRoute,
    val shouldPushNotify: Boolean = false
)

interface NotificationStateStore {
    fun getLastTriggeredAt(alertKey: String): Long
    fun setLastTriggeredAt(alertKey: String, timestampMillis: Long)
    fun getReadIds(): Set<String>
    fun markRead(alertIds: Collection<String>)
    fun getDismissedIds(): Set<String>
    fun dismissAlert(alertId: String)
    fun clearAllDismissedAndRead()
}

class InMemoryNotificationStateStore : NotificationStateStore {
    private val triggered = mutableMapOf<String, Long>()
    private val readIds = mutableSetOf<String>()
    private val dismissedIds = mutableSetOf<String>()

    override fun getLastTriggeredAt(alertKey: String): Long = triggered[alertKey] ?: 0L
    override fun setLastTriggeredAt(alertKey: String, timestampMillis: Long) {
        triggered[alertKey] = timestampMillis
    }
    override fun getReadIds(): Set<String> = readIds.toSet()
    override fun markRead(alertIds: Collection<String>) {
        readIds.addAll(alertIds)
    }
    override fun getDismissedIds(): Set<String> = dismissedIds.toSet()
    override fun dismissAlert(alertId: String) {
        dismissedIds.add(alertId)
    }
    override fun clearAllDismissedAndRead() {
        readIds.clear()
        dismissedIds.clear()
    }
}

class SharedPrefsNotificationStateStore(context: Context) : NotificationStateStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getLastTriggeredAt(alertKey: String): Long =
        prefs.getLong("$KEY_TRIGGER_PREFIX$alertKey", 0L)

    override fun setLastTriggeredAt(alertKey: String, timestampMillis: Long) {
        prefs.edit().putLong("$KEY_TRIGGER_PREFIX$alertKey", timestampMillis).apply()
    }

    override fun getReadIds(): Set<String> =
        prefs.getStringSet(KEY_READ_IDS, emptySet())?.toSet().orEmpty()

    override fun markRead(alertIds: Collection<String>) {
        if (alertIds.isEmpty()) return
        val updated = getReadIds() + alertIds
        prefs.edit().putStringSet(KEY_READ_IDS, updated).apply()
    }

    override fun getDismissedIds(): Set<String> =
        prefs.getStringSet(KEY_DISMISSED_IDS, emptySet())?.toSet().orEmpty()

    override fun dismissAlert(alertId: String) {
        val updated = getDismissedIds() + alertId
        prefs.edit().putStringSet(KEY_DISMISSED_IDS, updated).apply()
    }

    override fun clearAllDismissedAndRead() {
        prefs.edit()
            .remove(KEY_READ_IDS)
            .remove(KEY_DISMISSED_IDS)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "davetim_notification_automation"
        private const val KEY_TRIGGER_PREFIX = "trigger_"
        private const val KEY_READ_IDS = "read_alert_ids"
        private const val KEY_DISMISSED_IDS = "dismissed_alert_ids"
    }
}

object NotificationAutomationEngine {

    const val DEFAULT_COOLDOWN_MS = 86_400_000L // 24 saat

    fun evaluateAlerts(
        event: DavetimEvent?,
        guests: List<Guest>,
        tasks: List<PrepTask>,
        budgetConfig: BudgetConfig?,
        expenses: List<ExpenseItem>,
        memories: List<MemoryItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AutomatedNotificationAlert> {
        if (event == null) return emptyList()
        val alerts = mutableListOf<AutomatedNotificationAlert>()

        // 1. Countdown milestones
        if (event.eventDateMillis > 0L) {
            val daysLeft = TimeUnit.MILLISECONDS.toDays(event.eventDateMillis - nowMillis)
            when {
                daysLeft == 0L -> alerts += AutomatedNotificationAlert(
                    id = "countdown_${event.id}_today",
                    category = NotificationCategory.COUNTDOWN,
                    severity = NotificationSeverity.URGENT,
                    title = "Bugün Büyük Gün: ${event.hostNames}",
                    message = "${event.title} bugün saat ${event.startTime} itibarıyla ${event.venueName} mekânında başlıyor.",
                    actionLabel = "Zaman Çizelgesi",
                    targetRoute = NotificationTargetRoute.TIMELINE,
                    shouldPushNotify = true
                )
                daysLeft == 1L -> alerts += AutomatedNotificationAlert(
                    id = "countdown_${event.id}_tomorrow",
                    category = NotificationCategory.COUNTDOWN,
                    severity = NotificationSeverity.URGENT,
                    title = "Yarın Etkinlik Var",
                    message = "${event.hostNames} için son 24 saat! Akışı ve masa planını son kez gözden geçirin.",
                    actionLabel = "Akışı Kontrol Et",
                    targetRoute = NotificationTargetRoute.TIMELINE,
                    shouldPushNotify = true
                )
                daysLeft in 2L..7L -> alerts += AutomatedNotificationAlert(
                    id = "countdown_${event.id}_${daysLeft}d",
                    category = NotificationCategory.COUNTDOWN,
                    severity = NotificationSeverity.ATTENTION,
                    title = "Etkinliğe $daysLeft Gün Kaldı",
                    message = "${event.title} tarihi (${event.eventDate}) yaklaşıyor. Hazırlıkları tamamlama zamanı.",
                    actionLabel = "Hazırlıkları Aç",
                    targetRoute = NotificationTargetRoute.PREP_TASKS,
                    shouldPushNotify = daysLeft <= 3L
                )
                daysLeft in 8L..14L -> alerts += AutomatedNotificationAlert(
                    id = "countdown_${event.id}_2w",
                    category = NotificationCategory.COUNTDOWN,
                    severity = NotificationSeverity.INFO,
                    title = "Son 2 Haftaya Girildi",
                    message = "${event.hostNames} organizasyonuna $daysLeft gün kaldı.",
                    actionLabel = "Zaman Çizelgesi",
                    targetRoute = NotificationTargetRoute.TIMELINE,
                    shouldPushNotify = false
                )
            }
        }

        // 2. Pending RSVP follow-up
        val pendingGuests = guests.filter { it.rsvpStatus == RsvpStatus.PENDING.name }
        val attendingHeads = guests
            .filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
            .sumOf { it.partySize }
        if (pendingGuests.isNotEmpty()) {
            val urgentRsvp = event.eventDateMillis > 0L &&
                TimeUnit.MILLISECONDS.toDays(event.eventDateMillis - nowMillis) in 0L..14L
            alerts += AutomatedNotificationAlert(
                id = "rsvp_${event.id}_pending_${pendingGuests.size}",
                category = NotificationCategory.RSVP,
                severity = if (urgentRsvp || pendingGuests.size >= 5) NotificationSeverity.ATTENTION else NotificationSeverity.INFO,
                title = "${pendingGuests.size} Davetli Yanıt Bekliyor",
                message = "Şu ana kadar $attendingHeads kişi katılım onayladı. Yanıt bekleyen misafirlere AI ile nazik bir hatırlatma gönderebilirsiniz.",
                actionLabel = "Misafirlere Git",
                targetRoute = NotificationTargetRoute.GUESTS,
                shouldPushNotify = urgentRsvp
            )
        }

        // 3. Overdue or open tasks
        val overdueTasks = tasks.filter { !it.isDone() && it.dueDateMillis in 1L until nowMillis }
        val openHighTasks = tasks.filter { !it.isDone() && it.priority == "HIGH" }
        if (overdueTasks.isNotEmpty()) {
            alerts += AutomatedNotificationAlert(
                id = "tasks_${event.id}_overdue_${overdueTasks.size}",
                category = NotificationCategory.TASK,
                severity = NotificationSeverity.URGENT,
                title = "${overdueTasks.size} Geciken Hazırlık Görevi",
                message = "Öncelikli bekleyen: ${overdueTasks.take(2).joinToString(", ") { it.title }}",
                actionLabel = "Görevleri Aç",
                targetRoute = NotificationTargetRoute.PREP_TASKS,
                shouldPushNotify = true
            )
        } else if (openHighTasks.isNotEmpty()) {
            alerts += AutomatedNotificationAlert(
                id = "tasks_${event.id}_high_${openHighTasks.size}",
                category = NotificationCategory.TASK,
                severity = NotificationSeverity.ATTENTION,
                title = "${openHighTasks.size} Yüksek Öncelikli Görev Açık",
                message = "Öne çıkan: ${openHighTasks.first().title}",
                actionLabel = "Görevleri Aç",
                targetRoute = NotificationTargetRoute.PREP_TASKS,
                shouldPushNotify = false
            )
        }

        // 4. Budget warning / overrun
        val budgetMetrics = Stage2InsightsAnalyzer.computeBudgetMetrics(budgetConfig, expenses, tasks)
        if (budgetMetrics.totalBudgetTl > 0L) {
            val threshold = budgetConfig?.warningThresholdPercent?.toInt()?.coerceIn(10, 100) ?: 85
            if (budgetMetrics.isOverBudget) {
                val overAmount = abs(budgetMetrics.remainingTl)
                alerts += AutomatedNotificationAlert(
                    id = "budget_${event.id}_over_${overAmount}",
                    category = NotificationCategory.BUDGET,
                    severity = NotificationSeverity.URGENT,
                    title = "Bütçe Hedefi Aşıldı (+${Stage2InsightsAnalyzer.formatTl(overAmount)})",
                    message = "Planlanan toplam ${Stage2InsightsAnalyzer.formatTl(budgetMetrics.committedTotalTl)} tutarı belirlenen limiti geçti.",
                    actionLabel = "Bütçeyi İncele",
                    targetRoute = NotificationTargetRoute.BUDGET,
                    shouldPushNotify = true
                )
            } else if (budgetMetrics.usedPercent >= threshold) {
                alerts += AutomatedNotificationAlert(
                    id = "budget_${event.id}_threshold_${budgetMetrics.usedPercent}",
                    category = NotificationCategory.BUDGET,
                    severity = NotificationSeverity.ATTENTION,
                    title = "Bütçenin %${budgetMetrics.usedPercent} Kısmı Kullanıldı",
                    message = "Kalan kullanılabilir bütçe: ${Stage2InsightsAnalyzer.formatTl(budgetMetrics.remainingTl)}.",
                    actionLabel = "Bütçeyi Aç",
                    targetRoute = NotificationTargetRoute.BUDGET,
                    shouldPushNotify = false
                )
            }
        }

        // 5. Album moderation / unapproved memories
        val unapprovedCount = memories.count { !it.organizerApproved }
        if (unapprovedCount > 0) {
            alerts += AutomatedNotificationAlert(
                id = "album_${event.id}_unapproved_$unapprovedCount",
                category = NotificationCategory.ALBUM,
                severity = NotificationSeverity.INFO,
                title = "$unapprovedCount Anı Onay Bekliyor",
                message = "Misafirlerin paylaştığı fotoğraf ve videoları galeriden inceleyip onaylayabilirsiniz.",
                actionLabel = "Galeriyi Aç",
                targetRoute = NotificationTargetRoute.PHOTOS,
                shouldPushNotify = false
            )
        }

        return alerts.sortedWith(
            compareBy<AutomatedNotificationAlert> {
                when (it.severity) {
                    NotificationSeverity.URGENT -> 0
                    NotificationSeverity.ATTENTION -> 1
                    NotificationSeverity.INFO -> 2
                }
            }.thenBy { it.category.ordinal }
        )
    }

    fun filterTriggerablePushAlerts(
        alerts: List<AutomatedNotificationAlert>,
        store: NotificationStateStore,
        nowMillis: Long = System.currentTimeMillis(),
        cooldownMs: Long = DEFAULT_COOLDOWN_MS
    ): List<AutomatedNotificationAlert> {
        val dismissed = store.getDismissedIds()
        return alerts.filter { alert ->
            if (!alert.shouldPushNotify || alert.id in dismissed) {
                false
            } else {
                val lastAt = store.getLastTriggeredAt(alert.id)
                lastAt <= 0L || (nowMillis - lastAt) >= cooldownMs
            }
        }
    }

    fun markAlertsTriggered(
        alerts: List<AutomatedNotificationAlert>,
        store: NotificationStateStore,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        alerts.forEach { alert ->
            store.setLastTriggeredAt(alert.id, nowMillis)
        }
    }
}
