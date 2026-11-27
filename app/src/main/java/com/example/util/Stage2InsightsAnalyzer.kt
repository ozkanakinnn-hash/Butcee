package com.example.util

import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GuestInsightsSummary(
    val totalRecords: Int,
    val totalHeads: Long,
    val attendingHeads: Long,
    val pendingRecords: Int,
    val pendingHeads: Long,
    val declinedHeads: Long,
    val responseRatePercent: Int,
    val missingPhoneGuests: List<Guest>,
    val missingTableAttendingGuests: List<Guest>,
    val missingGroupGuests: List<Guest>,
    val suggestedReminderTiming: String,
    val urgencyLevel: String
)

data class BudgetCategoryBreakdown(
    val category: BudgetCategory,
    val plannedTl: Long,
    val actualTl: Long,
    val paidTl: Long,
    val itemCount: Int
)

data class BudgetSummaryMetrics(
    val totalBudgetTl: Long,
    val warningThresholdPercent: Long,
    val totalPlannedTl: Long,
    val totalActualTl: Long,
    val totalPaidTl: Long,
    val totalPendingTl: Long,
    val committedTotalTl: Long,
    val remainingTl: Long,
    val usedPercent: Int,
    val isThresholdReached: Boolean,
    val isOverBudget: Boolean,
    val taskEstimatedCostTl: Long,
    val categoryBreakdowns: List<BudgetCategoryBreakdown>
)

object Stage2InsightsAnalyzer {

    const val BUDGET_DISCLAIMER_TR =
        "Not: Yapay zekâ bütçe önerileri ve maliyet öngörüleri bağlayıcı fiyat teklifi değildir; yalnızca planlamanıza yardımcı olmak için üretilen tahmini değerlerdir."

    fun formatTl(amountTl: Long): String {
        val formatter = NumberFormat.getIntegerInstance(Locale("tr", "TR"))
        return "${formatter.format(amountTl)} TL"
    }

    fun formatCompactTurkishDate(rawDate: String): String {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return trimmed
        val replacements = listOf(
            "Ocak" to "Oca",
            "Şubat" to "Şub",
            "Mart" to "Mar",
            "Nisan" to "Nis",
            "Mayıs" to "May",
            "Haziran" to "Haz",
            "Temmuz" to "Tem",
            "Ağustos" to "Ağu",
            "Eylül" to "Eyl",
            "Ekim" to "Eki",
            "Kasım" to "Kas",
            "Aralık" to "Ara"
        )
        var result = trimmed
        for ((full, short) in replacements) {
            result = result.replace(full, short, ignoreCase = true)
        }
        return result
    }

    fun analyzeGuests(
        event: DavetimEvent?,
        guests: List<Guest>,
        nowMillis: Long = System.currentTimeMillis()
    ): GuestInsightsSummary {
        val totalRecords = guests.size
        val totalHeads = guests.sumOf { it.partySize }
        val attending = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
        val pending = guests.filter { it.rsvpStatus == RsvpStatus.PENDING.name }
        val declined = guests.filter { it.rsvpStatus == RsvpStatus.DECLINED.name }

        val respondedRecords = attending.size + declined.size
        val responseRatePercent = if (totalRecords == 0) 0 else {
            ((respondedRecords.toDouble() / totalRecords.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        }

        val missingPhoneGuests = guests.filter { it.phone.isNullOrBlank() }
        val missingTableAttendingGuests = attending.filter { it.tableNumber.isNullOrBlank() }
        val missingGroupGuests = guests.filter { it.groupTag.isNullOrBlank() }

        val daysLeft = event?.eventDateMillis?.takeIf { it > 0L }?.let { millis ->
            TimeUnit.MILLISECONDS.toDays(millis - nowMillis)
        }

        val (timing, urgency) = when {
            pending.isEmpty() && totalRecords > 0 ->
                "Tüm davetliler LCV yanıtını verdi; artık masa yerleşimi ve son doğrulamaya odaklanabilirsiniz." to "Normal"
            pending.isEmpty() ->
                "Misafir listenizi eklediğinizde LCV yanıt oranı ve hatırlatma önerileri burada otomatik hesaplanır." to "Normal"
            daysLeft != null && daysLeft <= 3L ->
                "Etkinliğe ${daysLeft.coerceAtLeast(0L)} gün kaldı! Yanıt bekleyen ${pending.size} davetliye bugün son katılım teyidi gönderin." to "Yüksek"
            daysLeft != null && daysLeft <= 10L ->
                "Etkinliğe $daysLeft gün kaldı. Yanıt bekleyen ${pending.size} davetliye bu hafta nazik bir WhatsApp/SMS hatırlatması gönderin." to "Orta"
            daysLeft != null && daysLeft <= 21L ->
                "LCV yanıt oranı %$responseRatePercent. Masa planını netleştirmek için 10–14 gün kala toplu hatırlatma planlayın." to "Orta"
            else ->
                "Etkinliğe 3 haftadan fazla süre var. Yanıt bekleyen ${pending.size} misafire 2 hafta kala hatırlatma yapmanız önerilir." to "Normal"
        }

        return GuestInsightsSummary(
            totalRecords = totalRecords,
            totalHeads = totalHeads,
            attendingHeads = attending.sumOf { it.partySize },
            pendingRecords = pending.size,
            pendingHeads = pending.sumOf { it.partySize },
            declinedHeads = declined.sumOf { it.partySize },
            responseRatePercent = responseRatePercent,
            missingPhoneGuests = missingPhoneGuests,
            missingTableAttendingGuests = missingTableAttendingGuests,
            missingGroupGuests = missingGroupGuests,
            suggestedReminderTiming = timing,
            urgencyLevel = urgency
        )
    }

    fun buildDefaultGuestReminderMessage(
        event: DavetimEvent,
        guest: Guest? = null
    ): String {
        val greeting = if (guest != null) "Sayın ${guest.fullName}," else "Değerli Misafirimiz,"
        val deadlineNote = event.rsvpDeadline?.takeIf { it.isNotBlank() }
            ?.let { " Son LCV tarihi: $it." }
            .orEmpty()
        val invUrl = QrAndMediaUtils.buildInvitationUrl(event.shareToken)
        return "$greeting ${event.hostNames} olarak ${event.eventDate} tarihindeki ${event.eventType} davetimizde sizi aramızda görmekten mutluluk duyarız. Mekân: ${event.venueName} (${event.startTime}). Masa düzenimizi netleştirebilmemiz için katılım durumunuzu paylaşabilir misiniz?$deadlineNote Davetiye: $invUrl"
    }

    fun computeBudgetMetrics(
        config: BudgetConfig?,
        expenses: List<ExpenseItem>,
        tasks: List<PrepTask> = emptyList()
    ): BudgetSummaryMetrics {
        val totalBudgetTl = config?.totalBudgetTl?.coerceAtLeast(0L) ?: 0L
        val thresholdPercent = config?.warningThresholdPercent?.coerceIn(10L, 100L) ?: 85L

        val totalPlanned = expenses.sumOf { it.plannedAmountTl.coerceAtLeast(0L) }
        val totalActual = expenses.sumOf { it.actualAmountTl.coerceAtLeast(0L) }
        val committedTotal = expenses.sumOf { it.effectiveCostTl().coerceAtLeast(0L) }
        val totalPaid = expenses.sumOf { item ->
            if (item.resolvedPaymentStatus() == ExpensePaymentStatus.PAID) {
                if (item.paidAmountTl > 0L) item.paidAmountTl else item.effectiveCostTl()
            } else {
                item.paidAmountTl.coerceIn(0L, item.effectiveCostTl())
            }
        }
        val totalPending = (committedTotal - totalPaid).coerceAtLeast(0L)
        val remaining = totalBudgetTl - committedTotal
        val usedPercent = if (totalBudgetTl <= 0L) 0 else {
            ((committedTotal.toDouble() / totalBudgetTl.toDouble()) * 100.0).toInt().coerceAtLeast(0)
        }
        val isOverBudget = totalBudgetTl > 0L && committedTotal > totalBudgetTl
        val isThresholdReached = totalBudgetTl > 0L && usedPercent >= thresholdPercent

        val taskEstimated = tasks.filter { !it.isDone() }.sumOf { it.estimatedCostTl.coerceAtLeast(0L) }

        val breakdowns = BudgetCategory.entries.map { cat ->
            val items = expenses.filter { it.resolvedCategory() == cat }
            BudgetCategoryBreakdown(
                category = cat,
                plannedTl = items.sumOf { it.plannedAmountTl.coerceAtLeast(0L) },
                actualTl = items.sumOf { it.effectiveCostTl().coerceAtLeast(0L) },
                paidTl = items.sumOf { item ->
                    if (item.resolvedPaymentStatus() == ExpensePaymentStatus.PAID) {
                        if (item.paidAmountTl > 0L) item.paidAmountTl else item.effectiveCostTl()
                    } else {
                        item.paidAmountTl.coerceIn(0L, item.effectiveCostTl())
                    }
                },
                itemCount = items.size
            )
        }

        return BudgetSummaryMetrics(
            totalBudgetTl = totalBudgetTl,
            warningThresholdPercent = thresholdPercent,
            totalPlannedTl = totalPlanned,
            totalActualTl = totalActual,
            totalPaidTl = totalPaid,
            totalPendingTl = totalPending,
            committedTotalTl = committedTotal,
            remainingTl = remaining,
            usedPercent = usedPercent,
            isThresholdReached = isThresholdReached,
            isOverBudget = isOverBudget,
            taskEstimatedCostTl = taskEstimated,
            categoryBreakdowns = breakdowns
        )
    }
}
