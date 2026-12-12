package com.careloop.shared

import com.careloop.shared.model.Appointment
import com.careloop.shared.model.Medication
import com.careloop.shared.platform.Context
import com.careloop.shared.platform.LocalNotifications
import com.careloop.shared.platform.NotificationScheduler
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotificationSchedulerTest {
    private val ctx = Context()
    private val now = 1_797_000_000_000L

    @BeforeTest
    fun reset() = LocalNotifications.cancelAll()

    private fun med(id: String = "m1", active: Boolean = true) = Medication(
        id = id, patientId = "p1", name = "İlaç", dosage = "5 mg", scheduledTimes = listOf("08:00", "20:00"),
        startDate = "2026-01-01", active = active, reminderEnabled = true, escalationMinutes = 30
    )

    @Test
    fun schedulesTwoStagesPerSlotAndCancelsByMedication() {
        NotificationScheduler.scheduleMedicationReminders(ctx, med(), nowEpochMs = now, persistLocalSnapshot = false)
        val ids = LocalNotifications.scheduled.keys
        assertEquals(4, ids.size, "$ids")
        assertTrue(ids.all { it.startsWith("med_m1_s") })
        val (stage0, stage1) = ids.filter { it.startsWith("med_m1_s0_") }.sorted().map { LocalNotifications.scheduled.getValue(it).first }
        assertEquals(30 * 60_000L, stage1 - stage0)
        NotificationScheduler.cancelMedicationReminders(ctx, "m1")
        assertTrue(LocalNotifications.scheduled.isEmpty())
    }

    @Test
    fun inactiveMedicationIsNotScheduled() {
        NotificationScheduler.scheduleMedicationReminders(ctx, med(active = false), nowEpochMs = now, persistLocalSnapshot = false)
        assertTrue(LocalNotifications.scheduled.isEmpty())
    }

    @Test
    fun confirmingDoseRemovesTodaysSlotAndPlansNext() {
        NotificationScheduler.scheduleMedicationReminders(ctx, med(), nowEpochMs = now, persistLocalSnapshot = false)
        val firstSlot0 = LocalNotifications.scheduled.keys.filter { it.startsWith("med_m1_s0_") }.sorted()
        val dateKey = firstSlot0.first().removePrefix("med_m1_s0_").substringBeforeLast('_')
        NotificationScheduler.onDoseSlotConfirmed(ctx, med(), "08:00", 0, nowEpochMs = now, dateKey = dateKey)
        val after = LocalNotifications.scheduled.keys.filter { it.startsWith("med_m1_s0_") }
        assertTrue(after.none { it.contains("_${dateKey}_") }, "$after")
        assertEquals(2, after.size)
    }

    @Test
    fun appointmentGetsDayBeforeAndHourBefore() {
        val appt = Appointment(id = "a1", patientId = "p1", appointmentEpochMs = now + 3L * 24 * 3600_000L, reminderEnabled = true)
        NotificationScheduler.scheduleAppointmentReminders(ctx, appt, nowEpochMs = now)
        assertEquals(setOf("appt_a1_0", "appt_a1_1"), LocalNotifications.scheduled.keys.toSet())
        assertEquals(appt.appointmentEpochMs - 3600_000L, LocalNotifications.scheduled.getValue("appt_a1_1").first)
    }
}
