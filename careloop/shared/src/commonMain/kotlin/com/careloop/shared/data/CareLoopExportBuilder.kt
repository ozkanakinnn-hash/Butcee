package com.careloop.shared.data

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*

/**
 * Builds a complete, structured JSON portability bundle for KVKK/GDPR user export.
 * Explicitly excludes local PINs, cryptographic salts/hashes, FCM tokens, and active invite secrets.
 */
object CareLoopExportBuilder {

    fun buildJson(
        state: CareLoopDashboardState,
        isGuestMode: Boolean = false,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 2)
        root.put("mode", if (isGuestMode) "guest_test" else "cloud_account")
        root.put("exportedAtEpochMs", exportedAtEpochMs)

        val accountObj = JSONObject()
        state.userAccount?.let { acc ->
            accountObj.put("userId", acc.userId)
            accountObj.put("displayName", acc.displayName)
            accountObj.put("email", acc.email)
            accountObj.put("birthDate", acc.birthDate)
            accountObj.put("locale", acc.locale)
            accountObj.put("followDeviceLocale", acc.followDeviceLocale)
            accountObj.put("themeMode", acc.themeMode)
            accountObj.put("uiMode", acc.uiMode)
            accountObj.put("use24Hour", acc.use24Hour)
            accountObj.put("tempUnit", acc.tempUnit)
            accountObj.put("glucoseUnit", acc.glucoseUnit)
            accountObj.put("currencyCode", acc.currencyCode)
            accountObj.put("timezone", acc.timezone)
            accountObj.put("subscriptionTier", acc.subscriptionTier)
            accountObj.put("subscriptionStatus", acc.subscriptionStatus)
            accountObj.put("subscriptionPlatform", acc.subscriptionPlatform)
            accountObj.put("hideMedNamesOnLockScreen", acc.hideMedNamesOnLockScreen)
            accountObj.put("activePatientId", acc.activePatientId)
            accountObj.put("onboardingCompleted", acc.onboardingCompleted)
        }
        root.put("userAccount", accountObj)

        root.put(
            "familySpaces",
            JSONArray(state.familySpaces.map { fam ->
                JSONObject()
                    .put("id", fam.id)
                    .put("ownerUid", fam.ownerUid)
                    .put("name", fam.name)
                    .put("memberUids", JSONArray(fam.memberUids))
            })
        )

        root.put(
            "patientProfiles",
            JSONArray(state.patientProfiles.map { pat ->
                JSONObject()
                    .put("id", pat.id)
                    .put("ownerUid", pat.ownerUid)
                    .put("familySpaceId", pat.familySpaceId)
                    .put("fullName", pat.fullName)
                    .put("birthDate", pat.birthDate)
                    .put("uiMode", pat.uiMode)
                    .put("caregiverUids", JSONArray(pat.caregiverUids))
                    .put("authorizedUids", JSONArray(pat.authorizedUids))
                    .put("waterGoalMl", pat.waterGoalMl)
                    .put("walkGoalMin", pat.walkGoalMin)
                    .put("bpSysMax", pat.bpSysMax)
                    .put("bpDiaMax", pat.bpDiaMax)
                    .put("glucoseMaxMgDl", pat.glucoseMaxMgDl)
                    .put("spo2Min", pat.spo2Min)
                    .put("tempMaxC", pat.tempMaxC)
            })
        )

        root.put(
            "caregiverLinks",
            JSONObject()
                .put(
                    "asOwner",
                    JSONArray(state.caregiverLinksAsOwner.map { link ->
                        JSONObject()
                            .put("id", link.id)
                            .put("patientId", link.patientId)
                            .put("patientName", link.patientName)
                            .put("caregiverUid", link.caregiverUid)
                            .put("caregiverName", link.caregiverName)
                            .put("relationLabel", link.relationLabel)
                            .put("status", link.status)
                            .put("canViewMeds", link.canViewMeds)
                            .put("canEditMeds", link.canEditMeds)
                            .put("canViewDoseLogs", link.canViewDoseLogs)
                            .put("canViewVitals", link.canViewVitals)
                            .put("canViewAppointments", link.canViewAppointments)
                            .put("canViewReports", link.canViewReports)
                            .put("canReceiveAlerts", link.canReceiveAlerts)
                            .put("canViewEmergencyCard", link.canViewEmergencyCard)
                    })
                )
                .put(
                    "asCaregiver",
                    JSONArray(state.caregiverLinksAsCaregiver.map { link ->
                        JSONObject()
                            .put("id", link.id)
                            .put("patientId", link.patientId)
                            .put("patientName", link.patientName)
                            .put("patientOwnerUid", link.patientOwnerUid)
                            .put("relationLabel", link.relationLabel)
                            .put("status", link.status)
                    })
                )
        )

        root.put(
            "sentInvitations",
            JSONArray(state.sentInvitations.map { inv ->
                JSONObject()
                    .put("patientId", inv.patientId)
                    .put("patientName", inv.patientName)
                    .put("inviteType", inv.inviteType)
                    .put("targetEmail", inv.targetEmail)
                    .put("relationLabel", inv.relationLabel)
                    .put("status", inv.status)
                    .put("expiresAtEpochMs", inv.expiresAt?.epochMillis ?: JSONObject.NULL)
            })
        )

        root.put("activePatientId", state.activePatient?.id ?: "")
        root.put("activePatientName", state.activePatient?.fullName ?: "")

        root.put(
            "medications",
            JSONArray(state.medications.map { m ->
                JSONObject()
                    .put("id", m.id)
                    .put("patientId", m.patientId)
                    .put("name", m.name)
                    .put("dosage", m.dosage)
                    .put("dosageUnit", m.dosageUnit)
                    .put("medType", m.medType)
                    .put("shapeType", m.shapeType)
                    .put("colorToken", m.colorToken)
                    .put("appearanceTag", m.appearanceTag)
                    .put("frequencyType", m.frequencyType)
                    .put("scheduledTimes", JSONArray(m.scheduledTimes))
                    .put("daysOfWeek", JSONArray(m.daysOfWeek))
                    .put("startDate", m.startDate)
                    .put("endDate", m.endDate)
                    .put("instructions", m.instructions)
                    .put("boxCount", m.boxCount)
                    .put("unitsPerBox", m.unitsPerBox)
                    .put("stockQuantity", m.stockQuantity)
                    .put("lowStockThreshold", m.lowStockThreshold)
                    .put("doseAmountPerIntake", m.doseAmountPerIntake)
                    .put("expiryDate", m.expiryDate)
                    .put("batchNumber", m.batchNumber)
                    .put("lots", JSONArray(m.lots.map { l ->
                        JSONObject()
                            .put("lotId", l.lotId)
                            .put("quantity", l.quantity)
                            .put("expiryDate", l.expiryDate)
                            .put("batchNumber", l.batchNumber)
                    }))
                    .put("barcodeRaw", m.barcodeRaw)
                    .put("barcodeFormat", m.barcodeFormat)
                    .put("reminderEnabled", m.reminderEnabled)
                    .put("notifyCaregiverOnMiss", m.notifyCaregiverOnMiss)
                    .put("escalationMinutes", m.escalationMinutes)
                    .put("active", m.active)
                    .put("archived", m.archived)
            })
        )

        root.put(
            "doseLogs",
            JSONArray(state.doseLogs.map { log ->
                JSONObject()
                    .put("id", log.id)
                    .put("medicationId", log.medicationId)
                    .put("medicationName", log.medicationName)
                    .put("dosage", log.dosage)
                    .put("dateKey", log.dateKey)
                    .put("scheduledTime", log.scheduledTime)
                    .put("scheduledEpochMs", log.scheduledEpochMs)
                    .put("status", log.status)
                    .put("snoozeUntilEpochMs", log.snoozeUntilEpochMs)
                    .put("note", log.note)
            })
        )

        root.put(
            "stockHistory",
            JSONArray(state.stockHistory.map { s ->
                JSONObject()
                    .put("id", s.id)
                    .put("medicationId", s.medicationId)
                    .put("medicationName", s.medicationName)
                    .put("delta", s.delta)
                    .put("previousQuantity", s.previousQuantity)
                    .put("newQuantity", s.newQuantity)
                    .put("reason", s.reason)
                    .put("createdAtEpochMs", s.createdAt?.epochMillis ?: JSONObject.NULL)
            })
        )

        root.put(
            "vitals",
            JSONArray(state.vitals.map { v ->
                JSONObject()
                    .put("id", v.id)
                    .put("type", v.type)
                    .put("primaryValue", v.primaryValue)
                    .put("secondaryValue", v.secondaryValue ?: JSONObject.NULL)
                    .put("unit", v.unit)
                    .put("source", v.source)
                    .put("note", v.note)
                    .put("thresholdExceeded", v.thresholdExceeded)
                    .put("measuredEpochMs", v.measuredEpochMs)
                    .put("updatedAtEpochMs", v.updatedAt?.epochMillis ?: JSONObject.NULL)
            })
        )

        root.put(
            "appointments",
            JSONArray(state.appointments.map { a ->
                JSONObject()
                    .put("id", a.id)
                    .put("doctorName", a.doctorName)
                    .put("clinicName", a.clinicName)
                    .put("address", a.address)
                    .put("specialty", a.specialty)
                    .put("appointmentEpochMs", a.appointmentEpochMs)
                    .put("nextCheckupDate", a.nextCheckupDate)
                    .put("notes", a.notes)
                    .put("questions", a.questions)
                    .put("prepChecklist", JSONArray(a.prepChecklist.map { item ->
                        JSONObject()
                            .put("id", item.id)
                            .put("label", item.label)
                            .put("checked", item.checked)
                    }))
                    .put("reminderEnabled", a.reminderEnabled)
                    .put("completed", a.completed)
            })
        )

        root.put(
            "symptomLogs",
            JSONArray(state.symptomLogs.map { s ->
                JSONObject()
                    .put("id", s.id)
                    .put("mood", s.mood)
                    .put("symptoms", JSONArray(s.symptoms))
                    .put("otherSymptomText", s.otherSymptomText)
                    .put("severity", s.severity)
                    .put("recordedEpochMs", s.recordedEpochMs)
                    .put("note", s.note)
            })
        )

        root.put(
            "routineLogs",
            JSONArray(state.routineLogs.map { r ->
                JSONObject()
                    .put("id", r.id)
                    .put("dateKey", r.dateKey)
                    .put("waterMl", r.waterMl)
                    .put("walkMinutes", r.walkMinutes)
                    .put("activityDone", r.activityDone)
                    .put("activityNote", r.activityNote)
            })
        )

        val emergencyObj = state.emergencyCard?.let { card ->
            JSONObject()
                .put("contactName", card.contactName)
                .put("contactPhone", card.contactPhone)
                .put("contactRelation", card.contactRelation)
                .put("allergies", card.allergies)
                .put("healthNotes", card.healthNotes)
                .put("importantInfo", card.importantInfo)
                .put("sharedWithUids", JSONArray(card.sharedWithUids))
        } ?: JSONObject.NULL
        root.put("emergencyCard", emergencyObj)

        root.put(
            "caregiverAlerts",
            JSONArray(state.caregiverAlerts.map { al ->
                JSONObject()
                    .put("id", al.id)
                    .put("alertType", al.alertType)
                    .put("referenceId", al.referenceId)
                    .put("title", al.title)
                    .put("detail", al.detail)
                    .put("acknowledged", al.acknowledged)
            })
        )

        return root.toString(2)
    }
}
