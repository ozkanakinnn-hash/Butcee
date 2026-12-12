package com.careloop.shared.logic

import com.careloop.shared.compat.System
import com.careloop.shared.compat.format
import com.careloop.shared.model.epochMillis

import com.careloop.shared.model.DoseLog
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.Medication
import com.careloop.shared.model.MedicationLot
import com.careloop.shared.compat.Calendar
import com.careloop.shared.compat.GregorianCalendar
import com.careloop.shared.compat.TimeZone
import com.careloop.shared.compat.UUID
import kotlin.math.ceil

/**
 * Doz başına stok defteri planı (idempotent): doz kaydı, kendisi için stoktan düşülmüş miktarı
 * (`stockApplied`) ve hangi partilerden düşüldüğünü (`stockLots`) taşır. Stok yalnızca
 * hedef − uygulanmış farkı kadar değişir; aynı doz iki cihazdan onaylansa da stok bir kez düşer.
 */
data class DoseStockPlan(
    val previousQuantity: Long,
    val newQuantity: Long,
    val delta: Long,
    val newApplied: Long,
    val newAppliedLots: Map<String, Long>,
    val updatedLots: List<MedicationLot>,
    val reason: String?
)

data class StockTransitionResult(
    val previousQuantity: Long,
    val newQuantity: Long,
    val delta: Long,
    val reason: String?
)

data class LotMutationResult(
    val updatedLots: List<MedicationLot>,
    val totalQuantity: Long,
    val activeExpiryDate: String,
    val activeBatchNumber: String,
    val appliedDelta: Long
)

data class LotSummary(
    val totalQuantity: Long,
    val nearestExpiryDate: String,
    val nearestBatchNumber: String
)

data class DayAdherencePoint(
    val dateKey: String,
    val scheduledCount: Int,
    val takenCount: Int,
    val skippedCount: Int,
    val missedCount: Int
)

enum class MedicationFilterOption {
    ALL,
    ACTIVE,
    LOW_STOCK,
    EXPIRING_SOON,
    AS_NEEDED,
    ARCHIVED
}

data class GroupedMedications(
    val activeScheduled: List<Medication> = emptyList(),
    val lowStock: List<Medication> = emptyList(),
    val expiringSoon: List<Medication> = emptyList(),
    val asNeeded: List<Medication> = emptyList(),
    val archived: List<Medication> = emptyList()
)

data class ParsedBarcodePayload(
    val rawValue: String,
    val formatLabel: String,
    val gtinOrCode: String,
    val expiryDateIso: String = "",
    val batchNumber: String = "",
    val serialNumber: String = "",
    val isCheckDigitValid: Boolean? = null,
    val isVerifiedPackageCode: Boolean = false
)

data class WizardValidationResult(
    val isValid: Boolean,
    val errorKeys: List<String> = emptyList(),
    val normalizedTimes: List<String> = emptyList()
)

object MedicationStockMath {
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun normalizeDigitsToAscii(raw: String): String = RegionalFormatter.normalizeDigitsToAscii(raw)

    fun isStrictIsoDate(raw: String): Boolean {
        val clean = normalizeDigitsToAscii(raw).trim()
        if (!ISO_DATE_REGEX.matches(clean)) return false
        val parts = clean.split("-")
        val y = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val d = parts[2].toIntOrNull() ?: return false
        if (y !in 1900..2150 || m !in 1..12 || d !in 1..31) return false
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            isLenient = false
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return try {
            cal.timeInMillis
            true
        } catch (_: Exception) {
            false
        }
    }

    fun estimateDepletionDays(med: Medication): Int? {
        if (!med.active || med.archived || med.frequencyType == "as_needed" || med.scheduledTimes.isEmpty()) {
            return null
        }
        val intakesPerDay = when (med.frequencyType) {
            "weekly" -> {
                val activeDays = med.daysOfWeek.size
                if (activeDays <= 0) return null
                (activeDays / 7.0) * med.scheduledTimes.size
            }
            else -> med.scheduledTimes.size.toDouble()
        }
        val dailyUnits = intakesPerDay * med.doseAmountPerIntake.coerceAtLeast(1L)
        if (dailyUnits <= 0.0) return null
        return ceil(med.stockQuantity.toDouble() / dailyUnits).toInt().coerceAtLeast(0)
    }

    fun computeTotalUnits(boxCount: Long, unitsPerBox: Long): Long =
        (boxCount.coerceIn(0L, 100L) * unitsPerBox.coerceIn(1L, 1000L)).coerceIn(0L, 10000L)

    fun isLowStock(med: Medication): Boolean =
        med.active && !med.archived && med.stockQuantity <= med.lowStockThreshold

    fun daysUntilExpiry(
        expiryDate: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int? {
        val clean = normalizeDigitsToAscii(expiryDate).trim()
        if (!isStrictIsoDate(clean)) return null
        val parts = clean.split("-")
        val y = parts[0].toInt()
        val m = parts[1].toInt()
        val d = parts[2].toInt()

        val todayKey = MedicationScheduleHelper.dateKeyForEpochMs(nowEpochMs, timeZone)
        val todayParts = todayKey.split("-")
        val ty = todayParts[0].toInt()
        val tm = todayParts[1].toInt()
        val td = todayParts[2].toInt()

        val expCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        val todayCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(ty, tm - 1, td, 0, 0, 0)
        }
        val diffMs = expCal.timeInMillis - todayCal.timeInMillis
        return (diffMs / 86_400_000L).toInt()
    }

    fun isExpired(
        expiryDate: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val days = daysUntilExpiry(expiryDate, nowEpochMs, timeZone) ?: return false
        return days < 0
    }

    fun isExpiringSoon(
        expiryDate: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        withinDays: Int = 30,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val days = daysUntilExpiry(expiryDate, nowEpochMs, timeZone) ?: return false
        return days <= withinDays
    }

    /**
     * Returns normalized FEFO-ordered lots (earliest valid expiry date first; undated lots last).
     * Bridges legacy single-batch Medication documents cleanly when [Medication.lots] is empty.
     */
    fun effectiveLots(med: Medication): List<MedicationLot> {
        val raw = if (med.lots.isNotEmpty()) {
            med.lots
        } else if (med.stockQuantity > 0L || med.batchNumber.isNotBlank() || med.expiryDate.isNotBlank()) {
            listOf(
                MedicationLot(
                    lotId = "lot_primary",
                    quantity = med.stockQuantity.coerceIn(0L, 10000L),
                    expiryDate = med.expiryDate,
                    batchNumber = med.batchNumber,
                    addedEpochMs = 0L,
                    boxCount = med.boxCount.coerceIn(0L, 100L),
                    unitsPerBox = med.unitsPerBox.coerceIn(0L, 1000L)
                )
            )
        } else {
            emptyList()
        }
        return sortFefo(raw)
    }

    private fun sortFefo(lots: List<MedicationLot>): List<MedicationLot> =
        lots.sortedWith(
            compareBy<MedicationLot> { it.expiryDate.isBlank() || !isStrictIsoDate(it.expiryDate) }
                .thenBy { if (isStrictIsoDate(it.expiryDate)) it.expiryDate else "9999-12-31" }
                .thenBy { it.addedEpochMs }
                .thenBy { it.batchNumber.lowercase() }
                .thenBy { it.lotId }
        )

    fun applyFefoDelta(
        lots: List<MedicationLot>,
        delta: Long,
        fallbackExpiry: String = "",
        fallbackBatch: String = "",
        maxStock: Long = 10000L
    ): List<MedicationLot> {
        val baseLots = if (lots.isNotEmpty()) {
            lots.map { it.copy(quantity = it.quantity.coerceIn(0L, maxStock)) }
        } else if (delta > 0L || fallbackExpiry.isNotBlank() || fallbackBatch.isNotBlank()) {
            listOf(
                MedicationLot(
                    lotId = "lot_default",
                    quantity = 0L,
                    expiryDate = fallbackExpiry,
                    batchNumber = fallbackBatch
                )
            )
        } else {
            emptyList()
        }
        if (baseLots.isEmpty()) return emptyList()
        val mutable = sortFefo(baseLots).toMutableList()
        if (delta < 0L) {
            var toDeduct = (-delta).coerceAtLeast(0L)
            for (idx in mutable.indices) {
                if (toDeduct <= 0L) break
                val lot = mutable[idx]
                if (lot.quantity <= 0L) continue
                val take = minOf(lot.quantity, toDeduct)
                mutable[idx] = lot.copy(quantity = lot.quantity - take)
                toDeduct -= take
            }
        } else if (delta > 0L) {
            val currentTotal = mutable.sumOf { it.quantity }
            val headroom = (maxStock - currentTotal).coerceAtLeast(0L)
            val toAdd = minOf(delta, headroom)
            if (toAdd > 0L) {
                val targetIdx = mutable.indexOfFirst {
                    (fallbackBatch.isNotBlank() && it.batchNumber == fallbackBatch) ||
                        (fallbackExpiry.isNotBlank() && it.expiryDate == fallbackExpiry)
                }.takeIf { it >= 0 } ?: 0
                val target = mutable[targetIdx]
                mutable[targetIdx] = target.copy(quantity = (target.quantity + toAdd).coerceAtMost(maxStock))
            }
        }
        return sortFefo(mutable)
    }

    fun applyFefoDelta(
        med: Medication,
        delta: Long,
        preferredBatch: String = "",
        preferredExpiry: String = "",
        maxStock: Long = 10000L
    ): LotMutationResult {
        val initial = effectiveLots(med)
        val prevTotal = initial.sumOf { it.quantity.coerceIn(0L, maxStock) }.coerceIn(0L, maxStock)
        val sortedAfter = applyFefoDelta(
            lots = initial,
            delta = delta,
            fallbackExpiry = preferredExpiry.ifBlank { med.expiryDate },
            fallbackBatch = preferredBatch.ifBlank { med.batchNumber },
            maxStock = maxStock
        )
        val total = sortedAfter.sumOf { it.quantity }.coerceIn(0L, maxStock)
        val active = sortedAfter.firstOrNull { it.quantity > 0L } ?: sortedAfter.firstOrNull()
        return LotMutationResult(
            updatedLots = sortedAfter,
            totalQuantity = total,
            activeExpiryDate = active?.expiryDate ?: med.expiryDate,
            activeBatchNumber = active?.batchNumber ?: med.batchNumber,
            appliedDelta = total - prevTotal
        )
    }

    fun addOrMergeLot(
        existingLots: List<MedicationLot>,
        newLot: MedicationLot,
        maxStock: Long = 10000L
    ): List<MedicationLot> {
        val cleanExp = normalizeDigitsToAscii(newLot.expiryDate).trim()
        val cleanBatch = newLot.batchNumber.trim().take(40)
        val cleanQty = newLot.quantity.coerceIn(0L, maxStock)
        val currentTotal = existingLots.sumOf { it.quantity.coerceAtLeast(0L) }
        val allowedAdd = minOf(cleanQty, (maxStock - currentTotal).coerceAtLeast(0L))
        val mutable = existingLots.map { it.copy(quantity = it.quantity.coerceIn(0L, maxStock)) }.toMutableList()

        val matchIdx = mutable.indexOfFirst {
            it.batchNumber.equals(cleanBatch, ignoreCase = true) && it.expiryDate == cleanExp &&
                (cleanBatch.isNotBlank() || cleanExp.isNotBlank())
        }
        if (matchIdx >= 0) {
            val prev = mutable[matchIdx]
            mutable[matchIdx] = prev.copy(
                quantity = (prev.quantity + allowedAdd).coerceAtMost(maxStock),
                boxCount = (prev.boxCount + newLot.boxCount.coerceAtLeast(0L)).coerceAtMost(100L),
                unitsPerBox = newLot.unitsPerBox.takeIf { it > 0L } ?: prev.unitsPerBox
            )
        } else {
            mutable.add(
                newLot.copy(
                    lotId = newLot.lotId.ifBlank { "lot_${UUID.randomUUID().toString().take(8)}" },
                    quantity = allowedAdd,
                    expiryDate = cleanExp,
                    batchNumber = cleanBatch,
                    addedEpochMs = if (newLot.addedEpochMs > 0L) newLot.addedEpochMs else System.currentTimeMillis(),
                    boxCount = newLot.boxCount.coerceIn(0L, 100L),
                    unitsPerBox = newLot.unitsPerBox.coerceIn(0L, 1000L)
                )
            )
        }
        return sortFefo(mutable)
    }

    fun summarizeLots(
        lots: List<MedicationLot>,
        fallbackExpiry: String = "",
        fallbackBatch: String = ""
    ): LotSummary {
        if (lots.isEmpty()) return LotSummary(0L, fallbackExpiry, fallbackBatch)
        val sorted = sortFefo(lots)
        val total = sorted.sumOf { it.quantity.coerceAtLeast(0L) }.coerceIn(0L, 10000L)
        val active = sorted.firstOrNull { it.quantity > 0L } ?: sorted.first()
        return LotSummary(
            totalQuantity = total,
            nearestExpiryDate = active.expiryDate.ifBlank { fallbackExpiry },
            nearestBatchNumber = active.batchNumber.ifBlank { fallbackBatch }
        )
    }

    /** Firestore kuralları parti listesini en fazla bu kadar elemanla doğrular. */
    const val MAX_LOTS = 16

    /** Mantıksal doz için deterministik kimlik (rastgele UUID/zaman damgası yok). */
    fun doseLogId(medId: String, dateKey: String, scheduledTime: String): String =
        "${medId}_${dateKey}_${scheduledTime.replace(":", "")}"

    /** Stok defteri hareketi için deterministik belge kimliği: aynı revizyon iki kez yazılamaz. */
    fun doseLedgerOpId(logId: String, revision: Long): String = "dose_${logId}_r$revision"

    /** Eski (defter alanı olmayan) kayıtlar için daha önce düşülmüş varsayılan miktar. */
    fun legacyAppliedAmount(previousStatus: DoseStatus?, doseAmountPerIntake: Long): Long =
        if (previousStatus == DoseStatus.TAKEN) doseAmountPerIntake.coerceIn(1L, 50L) else 0L

    fun isLotExpired(lot: MedicationLot, todayIso: String): Boolean =
        todayIso.isNotBlank() && isStrictIsoDate(lot.expiryDate) && lot.expiryDate < todayIso

    /**
     * Parti listesini toplam stokla tutarlı hale getirir: boş/yinelenen parti kimliklerini deterministik
     * düzeltir, parti toplamı stoktan farklıysa farkı FEFO ile kapatır. Kayıtlı parti bilgisi korunur.
     */
    fun normalizeLotsToTotal(
        lots: List<MedicationLot>,
        total: Long,
        fallbackExpiry: String = "",
        fallbackBatch: String = "",
        maxStock: Long = 10000L
    ): List<MedicationLot> {
        val safeTotal = total.coerceIn(0L, maxStock)
        val seen = HashSet<String>()
        // Kural motoru sınırı: en fazla MAX_LOTS parti; fazlası (FEFO'da en sondakiler) son partiye birleştirilir
        val ordered = sortFefo(lots)
        val capped = if (ordered.size <= MAX_LOTS) ordered else {
            val head = ordered.take(MAX_LOTS - 1)
            val tail = ordered.drop(MAX_LOTS - 1)
            head + tail.first().copy(quantity = tail.sumOf { it.quantity.coerceAtLeast(0L) }.coerceAtMost(maxStock))
        }
        val cleaned = capped.mapIndexed { idx, lot ->
            var id = lot.lotId.trim().take(40)
            if (id.isBlank() || !seen.add(id)) {
                id = "lot_auto_$idx"
                while (!seen.add(id)) id += "x"
            }
            lot.copy(lotId = id, quantity = lot.quantity.coerceIn(0L, maxStock))
        }
        if (cleaned.isEmpty()) {
            return if (safeTotal > 0L) {
                listOf(MedicationLot(lotId = "lot_primary", quantity = safeTotal, expiryDate = fallbackExpiry, batchNumber = fallbackBatch))
            } else emptyList()
        }
        val sum = cleaned.sumOf { it.quantity }
        if (sum == safeTotal) return sortFefo(cleaned)
        val adjusted = applyFefoDelta(cleaned, safeTotal - sum, fallbackExpiry, fallbackBatch, maxStock)
        val adjSum = adjusted.sumOf { it.quantity }
        // Üst sınır nedeniyle fark kapanmadıysa (ör. toplam > maxStock) en büyük partiden kırp
        return if (adjSum == safeTotal) adjusted else applyFefoDelta(adjusted, safeTotal - adjSum, maxStock = maxStock)
    }

    /**
     * Doz durumuna göre stok hareketini planlar. Saf fonksiyon: Firestore işlemi içinde, taze
     * verilerle çağrılır; aynı girdiler için hep aynı sonucu verir (tekrar işlemede delta = 0).
     * Süresi geçmiş partiler, geçerli parti varken düşümde en sona bırakılır.
     */
    fun planDoseStock(
        status: DoseStatus,
        doseAmountPerIntake: Long,
        alreadyApplied: Long,
        appliedLots: Map<String, Long>,
        currentStock: Long,
        lots: List<MedicationLot>,
        fallbackExpiry: String = "",
        fallbackBatch: String = "",
        todayIso: String = "",
        maxStock: Long = 10000L
    ): DoseStockPlan {
        val prev = currentStock.coerceIn(0L, maxStock)
        val base = normalizeLotsToTotal(lots, prev, fallbackExpiry, fallbackBatch, maxStock)
        val target = if (status == DoseStatus.TAKEN) doseAmountPerIntake.coerceIn(1L, 50L) else 0L
        val applied = alreadyApplied.coerceIn(0L, 50L)
        val ledger = appliedLots.filterValues { it > 0L }.toMutableMap()
        val mutable = base.toMutableList()
        var newApplied = applied
        var reason: String? = null

        if (target > applied) {
            var need = target - applied
            val order = mutable.indices.sortedWith(
                compareBy<Int> { isLotExpired(mutable[it], todayIso) }.thenBy { it }
            )
            for (i in order) {
                if (need <= 0L) break
                val lot = mutable[i]
                if (lot.quantity <= 0L) continue
                val take = minOf(lot.quantity, need)
                mutable[i] = lot.copy(quantity = lot.quantity - take)
                ledger[lot.lotId] = (ledger[lot.lotId] ?: 0L) + take
                need -= take
            }
            val taken = (target - applied) - need
            newApplied = applied + taken
            if (taken > 0L) reason = "dose_taken"
        } else if (target < applied) {
            var giveBack = minOf(applied - target, (maxStock - prev).coerceAtLeast(0L))
            val returned = giveBack
            for ((lotId, qty) in ledger.entries.sortedBy { it.key }.toList()) {
                if (giveBack <= 0L) break
                val idx = mutable.indexOfFirst { it.lotId == lotId }
                if (idx < 0) continue
                val r = minOf(qty, giveBack)
                mutable[idx] = mutable[idx].copy(quantity = mutable[idx].quantity + r)
                ledger[lotId] = qty - r
                giveBack -= r
            }
            if (giveBack > 0L) {
                if (mutable.isEmpty()) {
                    mutable.add(MedicationLot(lotId = "lot_default", quantity = 0L, expiryDate = fallbackExpiry, batchNumber = fallbackBatch))
                }
                mutable[0] = mutable[0].copy(quantity = mutable[0].quantity + giveBack)
                // Kalan iade, partisi silinmiş kayıtlardan düşülür
                var rest = giveBack
                for (k in ledger.keys.sorted()) {
                    if (rest <= 0L) break
                    val r = minOf(ledger[k] ?: 0L, rest)
                    ledger[k] = (ledger[k] ?: 0L) - r
                    rest -= r
                }
            }
            newApplied = applied - returned
            if (returned > 0L) reason = "dose_undo"
        }
        val updated = sortFefo(mutable)
        val next = updated.sumOf { it.quantity }.coerceIn(0L, maxStock)
        return DoseStockPlan(
            previousQuantity = prev,
            newQuantity = next,
            delta = next - prev,
            newApplied = newApplied,
            newAppliedLots = if (newApplied == 0L) emptyMap() else ledger.filterValues { it > 0L },
            updatedLots = updated,
            reason = reason
        )
    }

    fun computeDoseStockTransition(
        previousStatus: DoseStatus?,
        newStatus: DoseStatus,
        currentStock: Long,
        doseAmountPerIntake: Long,
        maxStock: Long = 10000L
    ): StockTransitionResult {
        val safeStock = currentStock.coerceIn(0L, maxStock)
        val safeDose = doseAmountPerIntake.coerceIn(1L, 50L)
        return when {
            newStatus == DoseStatus.TAKEN && previousStatus != DoseStatus.TAKEN -> {
                val next = (safeStock - safeDose).coerceAtLeast(0L)
                StockTransitionResult(
                    previousQuantity = safeStock,
                    newQuantity = next,
                    delta = next - safeStock,
                    reason = if (next != safeStock) "dose_taken" else null
                )
            }
            previousStatus == DoseStatus.TAKEN && newStatus != DoseStatus.TAKEN -> {
                val next = (safeStock + safeDose).coerceAtMost(maxStock)
                StockTransitionResult(
                    previousQuantity = safeStock,
                    newQuantity = next,
                    delta = next - safeStock,
                    reason = if (next != safeStock) "dose_undo" else null
                )
            }
            else -> StockTransitionResult(
                previousQuantity = safeStock,
                newQuantity = safeStock,
                delta = 0L,
                reason = null
            )
        }
    }

    fun computeAdherence7Day(
        med: Medication,
        doseLogs: List<DoseLog>,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<DayAdherencePoint> {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        return (0..6).map { idx ->
            val dayCal = (cal.clone() as Calendar).apply {
                if (idx > 0) add(Calendar.DAY_OF_YEAR, idx)
            }
            val dateMs = dayCal.timeInMillis
            val dateKey = MedicationScheduleHelper.dateKeyForEpochMs(dateMs, timeZone)
            val isoDow = MedicationScheduleHelper.isoDayOfWeek(dateMs, timeZone)
            // Gerektiğinde kullanılan ilaçlar düzenli uyuma dahil edilmez; henüz zamanı gelmemiş dozlar
            // planlanan/kaçırılan sayılmaz (yalnız zamanı geçmiş dozlar paydaya girer).
            val scheduledToday = if (med.frequencyType != "as_needed" &&
                MedicationScheduleHelper.isMedicationScheduledOnDate(med, dateKey, isoDow)) {
                med.scheduledTimes.count { time ->
                    MedicationScheduleHelper.computeScheduledEpochMsOnDate(time, dateKey, timeZone) <= nowEpochMs
                }
            } else 0
            val logsToday = doseLogs.filter { it.medicationId == med.id && it.dateKey == dateKey }
            val taken = logsToday.count { it.status == DoseStatus.TAKEN.value }
            val skipped = logsToday.count { it.status == DoseStatus.SKIPPED.value }
            val missed = logsToday.count { it.status == DoseStatus.NOT_CONFIRMED.value }
            val total = maxOf(scheduledToday, logsToday.size)
            DayAdherencePoint(
                dateKey = dateKey,
                scheduledCount = total,
                takenCount = taken,
                skippedCount = skipped,
                missedCount = missed
            )
        }
    }
}

object MedicationCategorizer {
    fun group(
        medications: List<Medication>,
        query: String = "",
        filter: MedicationFilterOption = MedicationFilterOption.ALL,
        nowEpochMs: Long = System.currentTimeMillis()
    ): GroupedMedications {
        val cleanQuery = query.trim().lowercase()
        val filtered = medications.filter { med ->
            cleanQuery.isEmpty() ||
                med.name.lowercase().contains(cleanQuery) ||
                med.dosage.lowercase().contains(cleanQuery) ||
                med.appearanceTag.lowercase().contains(cleanQuery) ||
                med.batchNumber.lowercase().contains(cleanQuery) ||
                med.lots.any { it.batchNumber.lowercase().contains(cleanQuery) } ||
                med.barcodeRaw.lowercase().contains(cleanQuery)
        }

        val isArchivedFn: (Medication) -> Boolean = { it.archived || !it.active }
        val nonArchived = filtered.filterNot(isArchivedFn)

        val archivedList = filtered.filter(isArchivedFn).sortedByDescending { it.archivedAtEpochMs }
        val lowStockList = nonArchived.filter { MedicationStockMath.isLowStock(it) }
            .sortedBy { it.stockQuantity }
        val expiringList = nonArchived.filter { med ->
            val lots = MedicationStockMath.effectiveLots(med)
            MedicationStockMath.isExpiringSoon(med.expiryDate, nowEpochMs) ||
                lots.any { it.quantity > 0L && MedicationStockMath.isExpiringSoon(it.expiryDate, nowEpochMs) }
        }.sortedBy { it.expiryDate }
        val asNeededList = nonArchived.filter { it.frequencyType == "as_needed" }
            .sortedBy { it.name.lowercase() }
        val activeScheduledList = nonArchived.filter { it.frequencyType != "as_needed" }
            .sortedBy { it.name.lowercase() }

        return when (filter) {
            MedicationFilterOption.ALL -> GroupedMedications(
                activeScheduled = activeScheduledList,
                lowStock = lowStockList,
                expiringSoon = expiringList,
                asNeeded = asNeededList,
                archived = archivedList
            )
            MedicationFilterOption.ACTIVE -> GroupedMedications(activeScheduled = activeScheduledList)
            MedicationFilterOption.LOW_STOCK -> GroupedMedications(lowStock = lowStockList)
            MedicationFilterOption.EXPIRING_SOON -> GroupedMedications(expiringSoon = expiringList)
            MedicationFilterOption.AS_NEEDED -> GroupedMedications(asNeeded = asNeededList)
            MedicationFilterOption.ARCHIVED -> GroupedMedications(archived = archivedList)
        }
    }
}

/**
 * Pure offline GS1 DataMatrix / QR / EAN-13 / EAN-8 / UPC-A / GTIN-14 barcode parser.
 * Extracts package identifier (GTIN / EAN / UPC), expiry date (AI 17), and batch/lot (AI 10),
 * and verifies GTIN Mod-10 check digits when applicable.
 * Strictly NEVER invents or infers medication names or clinical dosages.
 */
object BarcodeGs1Parser {
    private val GS1_PARENS_REGEX = Regex("\\((\\d{2,4})\\)([^()]+)")
    private val SYMBOLOGY_PREFIXES = listOf("]d2", "]C1", "]Q3", "]E0", "]e0", "]I1")

    fun isValidGtinCheckDigit(rawCode: String): Boolean {
        val digits = MedicationStockMath.normalizeDigitsToAscii(rawCode).filter(Char::isDigit)
        if (digits.length !in listOf(8, 12, 13, 14)) return false
        var sum = 0
        var weight = 3
        for (i in digits.length - 2 downTo 0) {
            val d = digits[i] - '0'
            sum += d * weight
            weight = if (weight == 3) 1 else 3
        }
        val expectedCheck = (10 - (sum % 10)) % 10
        val actualCheck = digits.last() - '0'
        return expectedCheck == actualCheck
    }

    private fun stripSymbologyPrefix(input: String): String {
        for (prefix in SYMBOLOGY_PREFIXES) {
            if (input.startsWith(prefix)) {
                return input.removePrefix(prefix)
            }
        }
        return input
    }

    fun parse(rawInput: String, formatLabel: String = "BARCODE"): ParsedBarcodePayload? {
        val raw = MedicationStockMath.normalizeDigitsToAscii(rawInput).trim()
        if (raw.isEmpty()) return null

        val gs = '\u001D'
        val normalized = stripSymbologyPrefix(
            raw.replace("\r", "").replace("\n", "")
        )

        var gtin = ""
        var expiryIso = ""
        var batch = ""
        var serial = ""

        // Case 1: Human-readable parenthesized GS1 e.g. (01)08699514090012(17)270630(10)LOT123
        val parenMatches = GS1_PARENS_REGEX.findAll(normalized).toList()
        if (parenMatches.isNotEmpty()) {
            parenMatches.forEach { m ->
                val ai = m.groupValues[1]
                val valStr = m.groupValues[2].trim()
                when (ai) {
                    "01" -> gtin = valStr.filter(Char::isDigit).take(14)
                    "17" -> expiryIso = parseGs1YyMmDd(valStr)
                    "10" -> batch = valStr.take(40)
                    "21" -> serial = valStr.take(40)
                }
            }
            val codeOut = gtin.ifBlank { normalized.take(48) }
            val checkValid = if (codeOut.all(Char::isDigit) && codeOut.length in listOf(8, 12, 13, 14)) {
                isValidGtinCheckDigit(codeOut)
            } else null
            return ParsedBarcodePayload(
                rawValue = raw.take(128),
                formatLabel = formatLabel.take(32),
                gtinOrCode = codeOut,
                expiryDateIso = expiryIso,
                batchNumber = batch,
                serialNumber = serial,
                isCheckDigitValid = checkValid,
                isVerifiedPackageCode = checkValid == true
            )
        }

        // Case 2: Raw GS1 DataMatrix / GS1-128 stream using FNC1 (ASCII 29)
        if (normalized.startsWith("01") && normalized.length >= 16) {
            var cursor = 0
            while (cursor < normalized.length) {
                if (normalized[cursor] == gs) {
                    cursor++
                    continue
                }
                val rem = normalized.substring(cursor)
                when {
                    rem.startsWith("01") && rem.length >= 16 -> {
                        val candidate = rem.substring(2, 16)
                        if (candidate.all(Char::isDigit)) {
                            gtin = candidate
                        }
                        cursor += 16
                    }
                    rem.startsWith("17") && rem.length >= 8 -> {
                        expiryIso = parseGs1YyMmDd(rem.substring(2, 8))
                        cursor += 8
                    }
                    rem.startsWith("10") -> {
                        val nextGs = rem.indexOf(gs, startIndex = 2)
                        val chunk = if (nextGs > 0) rem.substring(2, nextGs) else rem.substring(2)
                        batch = chunk.take(40)
                        cursor += if (nextGs > 0) nextGs + 1 else rem.length
                    }
                    rem.startsWith("21") -> {
                        val nextGs = rem.indexOf(gs, startIndex = 2)
                        val chunk = if (nextGs > 0) rem.substring(2, nextGs) else rem.substring(2)
                        serial = chunk.take(40)
                        cursor += if (nextGs > 0) nextGs + 1 else rem.length
                    }
                    else -> {
                        val nextGs = rem.indexOf(gs)
                        cursor += if (nextGs >= 0) nextGs + 1 else rem.length
                    }
                }
            }
            if (gtin.isNotBlank()) {
                val checkValid = isValidGtinCheckDigit(gtin)
                return ParsedBarcodePayload(
                    rawValue = raw.take(128),
                    formatLabel = formatLabel.take(32),
                    gtinOrCode = gtin,
                    expiryDateIso = expiryIso,
                    batchNumber = batch,
                    serialNumber = serial,
                    isCheckDigitValid = checkValid,
                    isVerifiedPackageCode = checkValid
                )
            }
        }

        // Case 3: Standard retail barcode (EAN-13 / EAN-8 / UPC-A / plain QR)
        val numericCandidate = normalized.trim()
        val checkValid = if (numericCandidate.all(Char::isDigit) && numericCandidate.length in listOf(8, 12, 13, 14)) {
            isValidGtinCheckDigit(numericCandidate)
        } else null
        return ParsedBarcodePayload(
            rawValue = raw.take(128),
            formatLabel = formatLabel.take(32),
            gtinOrCode = numericCandidate.take(48),
            isCheckDigitValid = checkValid,
            isVerifiedPackageCode = checkValid == true
        )
    }

    internal fun parseGs1YyMmDd(raw6: String): String {
        val clean = MedicationStockMath.normalizeDigitsToAscii(raw6).filter(Char::isDigit)
        if (clean.length != 6) return ""
        val yy = clean.substring(0, 2).toIntOrNull() ?: return ""
        val mm = clean.substring(2, 4).toIntOrNull()?.takeIf { it in 1..12 } ?: return ""
        val rawDd = clean.substring(4, 6).toIntOrNull() ?: return ""
        val year = 2000 + yy
        val dd = if (rawDd == 0) {
            // GS1 rule: DD == 00 means last day of the month
            GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                clear()
                set(year, mm - 1, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
        } else {
            val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                clear()
                set(year, mm - 1, rawDd, 0, 0, 0)
            }
            try {
                cal.timeInMillis
            } catch (_: Exception) {
                return ""
            }
            rawDd
        }
        return "%04d-%02d-%02d".format(year, mm, dd)
    }
}

object MedicationWizardValidator {
    private val TIME_REGEX = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

    fun parseStrictTimes(raw: String): Pair<List<String>, Boolean> {
        val normalizedRaw = MedicationStockMath.normalizeDigitsToAscii(raw)
        val tokens = normalizedRaw.split(",", ";", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList<String>() to true
        val parsed = mutableListOf<String>()
        for (token in tokens) {
            val m = TIME_REGEX.matchEntire(token) ?: return emptyList<String>() to false
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            parsed.add("%02d:%02d".format(h, min))
        }
        return parsed.distinct().sorted() to true
    }

    fun validateStep1(name: String, dosageValue: String): WizardValidationResult {
        val errors = mutableListOf<String>()
        if (name.trim().isEmpty()) errors.add("med_err_name_required")
        if (dosageValue.trim().isEmpty()) errors.add("med_err_dosage_required")
        return WizardValidationResult(isValid = errors.isEmpty(), errorKeys = errors)
    }

    fun validateStep2(
        frequencyType: String,
        daysOfWeek: List<Int>,
        times: List<String>,
        manualTimeRaw: String,
        startDate: String,
        endDate: String
    ): WizardValidationResult {
        val errors = mutableListOf<String>()
        if (frequencyType == "weekly" && daysOfWeek.isEmpty()) {
            errors.add("med_err_weekday_required")
        }
        val (extraParsed, manualValid) = parseStrictTimes(manualTimeRaw)
        if (!manualValid) {
            errors.add("med_err_invalid_time")
        }
        val mergedTimes = (times.map { MedicationStockMath.normalizeDigitsToAscii(it).trim() } + extraParsed)
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        if (frequencyType != "as_needed" && mergedTimes.isEmpty()) {
            errors.add("med_err_time_required")
        }
        val startClean = MedicationStockMath.normalizeDigitsToAscii(startDate).trim()
        val endClean = MedicationStockMath.normalizeDigitsToAscii(endDate).trim()
        val startOk = MedicationStockMath.isStrictIsoDate(startClean)
        val endOk = endClean.isEmpty() || MedicationStockMath.isStrictIsoDate(endClean)
        if (!startOk) {
            errors.add("med_err_invalid_date")
        }
        if (endClean.isNotEmpty() && !endOk) {
            errors.add("med_err_invalid_date")
        }
        if (startOk && endClean.isNotEmpty() && endOk && endClean < startClean) {
            errors.add("med_err_date_order")
        }
        return WizardValidationResult(
            isValid = errors.isEmpty(),
            errorKeys = errors,
            normalizedTimes = if (frequencyType == "as_needed" && mergedTimes.isEmpty()) emptyList() else mergedTimes
        )
    }

    fun validateStep4(
        stockQuantity: Long?,
        doseAmountPerIntake: Long?,
        expiryDate: String
    ): WizardValidationResult {
        val errors = mutableListOf<String>()
        if (stockQuantity == null || stockQuantity < 0L || stockQuantity > 10000L) {
            errors.add("med_err_invalid_stock")
        }
        if (doseAmountPerIntake == null || doseAmountPerIntake < 1L || doseAmountPerIntake > 50L) {
            errors.add("med_err_invalid_stock")
        }
        val expClean = MedicationStockMath.normalizeDigitsToAscii(expiryDate).trim()
        if (expClean.isNotEmpty() && !MedicationStockMath.isStrictIsoDate(expClean)) {
            errors.add("med_err_invalid_date")
        }
        return WizardValidationResult(isValid = errors.isEmpty(), errorKeys = errors)
    }
}

