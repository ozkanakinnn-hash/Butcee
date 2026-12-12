package com.careloop.shared

import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.MedicationLot
import com.careloop.shared.logic.MedicationStockMath
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

/** Çoklu cihaz / çevrimdışı aynı doz onayı ve çoklu parti (FEFO) stok defteri testleri. */
class DoseStockLedgerTest {
    private val lots = listOf(
        MedicationLot("A", 3, "2027-01-31", "B1"),
        MedicationLot("B", 10, "2027-06-30", "B2")
    )

    @Test
    fun deterministicIds() {
        assertEquals("m1_2026-12-11_0800", MedicationStockMath.doseLogId("m1", "2026-12-11", "08:00"))
        assertEquals("dose_m1_2026-12-11_0800_r2", MedicationStockMath.doseLedgerOpId("m1_2026-12-11_0800", 2))
    }

    @Test
    fun sameDoseConfirmedTwiceDeductsOnce() {
        val first = MedicationStockMath.planDoseStock(DoseStatus.TAKEN, 2, 0, emptyMap(), 13, lots)
        assertEquals(11, first.newQuantity)
        assertEquals(-2, first.delta)
        assertEquals(2, first.newApplied)
        assertEquals("dose_taken", first.reason)
        // İkinci cihaz aynı dozu tekrar onaylar: defter zaten 2 → stok değişmez
        val second = MedicationStockMath.planDoseStock(
            DoseStatus.TAKEN, 2, first.newApplied, first.newAppliedLots, first.newQuantity, first.updatedLots)
        assertEquals(0, second.delta)
        assertNull(second.reason)
        assertEquals(11, second.newQuantity)
    }

    @Test
    fun fefoDeductsAcrossLotsAndUndoReturnsToSameLots() {
        val take = MedicationStockMath.planDoseStock(DoseStatus.TAKEN, 5, 0, emptyMap(), 13, lots)
        assertEquals(mapOf("A" to 3L, "B" to 2L), take.newAppliedLots)
        assertEquals(0L, take.updatedLots.first { it.lotId == "A" }.quantity)
        val undo = MedicationStockMath.planDoseStock(
            DoseStatus.SKIPPED, 5, take.newApplied, take.newAppliedLots, take.newQuantity, take.updatedLots)
        assertEquals(13, undo.newQuantity)
        assertEquals("dose_undo", undo.reason)
        assertEquals(0, undo.newApplied)
        assertTrue(undo.newAppliedLots.isEmpty())
        assertEquals(3L, undo.updatedLots.first { it.lotId == "A" }.quantity)
        assertEquals(10L, undo.updatedLots.first { it.lotId == "B" }.quantity)
        // Yeniden onay: tekrar bir kez düşer
        val retake = MedicationStockMath.planDoseStock(
            DoseStatus.TAKEN, 5, undo.newApplied, undo.newAppliedLots, undo.newQuantity, undo.updatedLots)
        assertEquals(8, retake.newQuantity)
    }

    @Test
    fun insufficientStockRecordsOnlyActualDeduction() {
        val p = MedicationStockMath.planDoseStock(DoseStatus.TAKEN, 4, 0, emptyMap(), 1, listOf(MedicationLot("A", 1)))
        assertEquals(0, p.newQuantity)
        assertEquals(1, p.newApplied)
        val undo = MedicationStockMath.planDoseStock(DoseStatus.SKIPPED, 4, p.newApplied, p.newAppliedLots, 0, p.updatedLots)
        assertEquals(1, undo.newQuantity) // yalnız gerçekten düşülen iade edilir
    }

    @Test
    fun expiredLotsUsedLast() {
        val withExpired = listOf(MedicationLot("OLD", 5, "2026-01-01"), MedicationLot("NEW", 5, "2027-01-01"))
        val p = MedicationStockMath.planDoseStock(DoseStatus.TAKEN, 2, 0, emptyMap(), 10, withExpired, todayIso = "2026-12-11")
        assertEquals(mapOf("NEW" to 2L), p.newAppliedLots)
        assertTrue(MedicationStockMath.isLotExpired(withExpired[0], "2026-12-11"))
    }

    @Test
    fun ledgerInvariantDeltaEqualsAppliedChange() {
        val cases = listOf(0L to DoseStatus.TAKEN, 3L to DoseStatus.SKIPPED, 3L to DoseStatus.TAKEN, 0L to DoseStatus.SNOOZED)
        for ((applied, status) in cases) {
            val p = MedicationStockMath.planDoseStock(status, 3, applied, if (applied > 0) mapOf("A" to applied) else emptyMap(), 13, lots)
            assertEquals(applied - p.newApplied, p.delta)
            assertEquals(p.newQuantity, p.updatedLots.sumOf { it.quantity })
        }
    }

    @Test
    fun normalizeKeepsLotsConsistentWithTotal() {
        val dup = listOf(MedicationLot("X", 4), MedicationLot("X", 4), MedicationLot("", 2))
        val n = MedicationStockMath.normalizeLotsToTotal(dup, 7)
        assertEquals(7, n.sumOf { it.quantity })
        assertEquals(3, n.map { it.lotId }.toSet().size)
        assertEquals(listOf(MedicationLot("lot_primary", 5)), MedicationStockMath.normalizeLotsToTotal(emptyList(), 5))
        assertEquals(13, MedicationStockMath.normalizeLotsToTotal(lots, 13).sumOf { it.quantity })
    }

    @Test
    fun legacyTakenLogAssumesPreviousDeduction() {
        assertEquals(2, MedicationStockMath.legacyAppliedAmount(DoseStatus.TAKEN, 2))
        assertEquals(0, MedicationStockMath.legacyAppliedAmount(DoseStatus.SKIPPED, 2))
        assertEquals(0, MedicationStockMath.legacyAppliedAmount(null, 2))
    }
}

class Adherence7DayFutureSlotTest {
    @Test
    fun futureSlotsTodayAndAsNeededAreNotCounted() {
        val tz = com.careloop.shared.compat.TimeZone.getTimeZone("Europe/Istanbul")
        val now = com.careloop.shared.compat.GregorianCalendar(tz).apply { set(2026, 11, 11, 10, 0, 0) }.timeInMillis
        val med = com.careloop.shared.model.Medication(
            id = "m1", frequencyType = "daily", scheduledTimes = listOf("08:00", "20:00"),
            daysOfWeek = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), startDate = "2026-12-01"
        )
        val today = MedicationStockMath.computeAdherence7Day(med, emptyList(), now, tz).last()
        assertEquals(1, today.scheduledCount) // 20:00 henüz gelmedi
        val asNeeded = med.copy(frequencyType = "as_needed")
        assertEquals(0, MedicationStockMath.computeAdherence7Day(asNeeded, emptyList(), now, tz).last().scheduledCount)
    }
}

class SchedulePlanVersionTest {
    private fun med(history: List<com.careloop.shared.model.SchedulePlanVersion>) = com.careloop.shared.model.Medication(
        id = "m1", scheduledTimes = listOf("20:00"), daysOfWeek = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), frequencyType = "daily",
        scheduleHistory = history
    )

    @Test
    fun pastDaysUseThePlanThatWasInEffect() {
        val m = med(listOf(
            com.careloop.shared.model.SchedulePlanVersion("2026-12-05", listOf("08:00", "20:00"), listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), "daily"),
            com.careloop.shared.model.SchedulePlanVersion("2026-12-01", listOf("09:00"), listOf(1L), "weekly")
        ))
        val calc = com.careloop.shared.logic.HealthAnalyticsCalculator
        assertEquals(listOf("09:00"), calc.planForDate(m, "2026-11-30").scheduledTimes)
        assertEquals("weekly", calc.planForDate(m, "2026-11-30").frequencyType)
        assertEquals(listOf("08:00", "20:00"), calc.planForDate(m, "2026-12-03").scheduledTimes)
        assertEquals(listOf("20:00"), calc.planForDate(m, "2026-12-05").scheduledTimes)
        assertEquals(listOf("20:00"), calc.planForDate(med(emptyList()), "2020-01-01").scheduledTimes)
    }
}
