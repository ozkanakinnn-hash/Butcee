// PORT-MANUAL: Android PdfDocument çizimi yerine HTML → PDF (iOS köprüsü).
package com.careloop.shared.reports

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*

data class ReportConfig(
    val rangeDays: Int = 30,
    val startEpochMs: Long? = null,
    val endEpochMs: Long? = null,
    val isPreVisit30Day: Boolean = false,
    val includeMedicationStats: Boolean = true,
    val includeVitals: Boolean = true,
    val includeCharts: Boolean = true,
    val includeSymptomsMood: Boolean = true,
    val includeRoutines: Boolean = true,
    val includeAppointments: Boolean = true,
    val includePersonalNotes: Boolean = true
)

data class ReportDocumentData(
    val title: String,
    val subtitle: String,
    val disclaimer: String,
    val adherenceSummaryLine: String,
    val medicationsHeading: String,
    val medicationLines: List<String>,
    val vitalsHeading: String,
    val vitalLines: List<String>,
    val appointmentsHeading: String,
    val appointmentLines: List<String>,
    val safeFileName: String,
    val symptomsHeading: String = "",
    val symptomLines: List<String> = emptyList(),
    val routinesHeading: String = "",
    val routineLines: List<String> = emptyList(),
    val adherencePct: Int = 0,
    val chartBpPoints: List<Pair<Float, Float>> = emptyList(),
    val chartGlucosePoints: List<Float> = emptyList(),
    val includeCharts: Boolean = false,
    val showMedicationsSection: Boolean = true,
    val showVitalsSection: Boolean = true,
    val showSymptomsSection: Boolean = false,
    val showRoutinesSection: Boolean = false,
    val showAppointmentsSection: Boolean = true
)

object CareLoopPdfGenerator {

    fun buildSafeFileName(fullName: String): String {
        val sanitized = fullName.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_')
        val stem = sanitized.ifBlank { "Member" }.take(48)
        return "CareLoop_${stem}_Report.pdf"
    }

    /**
     * Legacy-compatible signature kept intact for existing callers & LocalizationTest.
     */
    fun buildReportData(
        patient: PatientProfile,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        vitals: List<VitalMeasurement>,
        appointments: List<Appointment>,
        strings: LocalizedStrings,
        use24Hour: Boolean,
        tempUnit: String,
        glucoseUnit: String,
        isPreVisit30Day: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
        weightUnit: String = "kg",
        rangeDays: Int = 30
    ): ReportDocumentData = buildCustomReportData(
        patient = patient,
        permissions = ActiveCarePermissions(isOwner = true),
        medications = medications,
        doseLogs = doseLogs,
        vitals = vitals,
        appointments = appointments,
        symptomLogs = emptyList(),
        routineLogs = emptyList(),
        strings = strings,
        use24Hour = use24Hour,
        tempUnit = tempUnit,
        glucoseUnit = glucoseUnit,
        weightUnit = weightUnit,
        config = ReportConfig(
            rangeDays = if (isPreVisit30Day) 30 else rangeDays.coerceIn(1, 365),
            isPreVisit30Day = isPreVisit30Day,
            includeSymptomsMood = false,
            includeRoutines = false,
            includeCharts = false
        ),
        nowEpochMs = nowEpochMs
    )

    fun buildCustomReportData(
        patient: PatientProfile,
        permissions: ActiveCarePermissions = ActiveCarePermissions(isOwner = true),
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        vitals: List<VitalMeasurement>,
        appointments: List<Appointment>,
        symptomLogs: List<SymptomMoodLog>,
        routineLogs: List<DailyRoutineLog>,
        strings: LocalizedStrings,
        use24Hour: Boolean,
        tempUnit: String,
        glucoseUnit: String,
        weightUnit: String = "kg",
        config: ReportConfig = ReportConfig(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): ReportDocumentData {
        val effectiveDays = if (config.isPreVisit30Day) 30 else config.rangeDays.coerceIn(1, 365)
        val endMs = config.endEpochMs ?: nowEpochMs
        val startMs = config.startEpochMs ?: (endMs - effectiveDays.toLong() * 24L * 3600_000L)

        val allowMeds = permissions.isOwner || permissions.canViewMeds
        val allowDoseLogs = permissions.isOwner || permissions.canViewDoseLogs
        val allowVitals = permissions.isOwner || permissions.canViewVitals
        val allowAppts = permissions.isOwner || permissions.canViewAppointments
        val allowSymptoms = permissions.isOwner || permissions.canViewSymptoms
        val bmiAllowed = HealthAnalyticsCalculator.isAdultEligibleForBmi(patient, nowEpochMs)

        val filteredLogs = if (allowDoseLogs) {
            doseLogs.filter { it.scheduledEpochMs in startMs..endMs }
        } else emptyList()

        val filteredVitals = if (allowVitals) {
            vitals
                .filter { it.measuredEpochMs in startMs..endMs }
                .filter { bmiAllowed || VitalType.fromRaw(it.type) != VitalType.BMI }
                .sortedByDescending { it.measuredEpochMs }
        } else emptyList()

        val filteredAppointments = if (allowAppts) {
            appointments
                .filter { it.appointmentEpochMs >= startMs }
                .sortedByDescending { it.appointmentEpochMs }
        } else emptyList()

        val filteredSymptoms = if (allowSymptoms) {
            symptomLogs
                .filter { it.recordedEpochMs in startMs..endMs }
                .sortedByDescending { it.recordedEpochMs }
        } else emptyList()

        val startKey = RegionalFormatter.dateKeyForEpochMs(startMs)
        val endKey = RegionalFormatter.dateKeyForEpochMs(endMs)
        val filteredRoutines = if (allowVitals) {
            routineLogs
                .filter { it.dateKey in startKey..endKey }
                .sortedByDescending { it.dateKey }
        } else emptyList()

        val summary = HealthAnalyticsCalculator.computePeriodAdherence(
            medications = if (allowMeds) medications else emptyList(),
            doseLogs = filteredLogs,
            startEpochMs = startMs,
            endEpochMs = endMs,
            nowEpochMs = nowEpochMs
        )

        val takenCount = filteredLogs.count { it.status == DoseStatus.TAKEN.value }
        val skippedCount = filteredLogs.count { it.status == DoseStatus.SKIPPED.value }
        val snoozedCount = filteredLogs.count { it.status == DoseStatus.SNOOZED.value }
        val notConfirmedCount = filteredLogs.count { it.status == DoseStatus.NOT_CONFIRMED.value }
        val totalDenominator = if (medications.isEmpty()) filteredLogs.size else summary.scheduledCount
        val takenForDisplay = if (medications.isEmpty()) takenCount else summary.takenCount
        val adherencePct = if (totalDenominator > 0) (takenForDisplay * 100) / totalDenominator else 0

        val reportTitle = if (config.isPreVisit30Day) strings.get("pre_visit_summary") else strings.get("monthly_report")
        val disclaimer = if (config.isPreVisit30Day) strings.get("pre_visit_disclaimer") else strings.get("report_disclaimer")
        val adherenceNumbers = RegionalFormatter.wrapLtrIfRtl("$adherencePct% ($takenForDisplay/$totalDenominator)", strings.language)
        val adherenceLine =
            "${strings.get("adherence_rate")}: $adherenceNumbers  |  " +
                "${strings.get("badge_skipped")}: $skippedCount  |  " +
                "${strings.get("badge_snoozed")}: $snoozedCount  |  " +
                "${strings.get("badge_not_confirmed")}: $notConfirmedCount"

        val medLines = if (!allowMeds || medications.isEmpty()) {
            listOf(strings.get("empty_meds"))
        } else {
            buildList {
                medications.forEach { med ->
                    val dosage = RegionalFormatter.wrapLtrIfRtl(med.dosage, strings.language)
                    val perMed = summary.perMedication.firstOrNull { it.medicationId == med.id }
                    val adhPart = if (perMed != null && perMed.scheduledCount > 0) {
                        " • ${perMed.adherencePercent}% (${perMed.takenCount}/${perMed.scheduledCount})"
                    } else ""
                    add("• ${med.name} ($dosage) — ${strings.get("stock_remaining", med.stockQuantity.toInt())}$adhPart")
                    if (config.includePersonalNotes && med.instructions.isNotBlank()) {
                        add("  ${med.instructions}")
                    }
                }
            }
        }

        val vitalLines = if (filteredVitals.isEmpty()) {
            listOf(strings.get("empty_vitals"))
        } else {
            filteredVitals.take(40).map { v ->
                val label = when (VitalType.fromRaw(v.type)) {
                    VitalType.BLOOD_PRESSURE -> "${strings.get("blood_pressure")}: " +
                        RegionalFormatter.wrapLtrIfRtl("${v.primaryValue.toInt()}/${(v.secondaryValue ?: 0.0).toInt()} mmHg", strings.language)
                    VitalType.BLOOD_GLUCOSE -> "${strings.get("blood_glucose")}: ${RegionalFormatter.formatGlucose(v.primaryValue, glucoseUnit, strings.language)}"
                    VitalType.HEART_RATE -> "${strings.get("heart_rate")}: ${RegionalFormatter.formatNumber(v.primaryValue, 0, strings.language)} bpm"
                    VitalType.SPO2 -> "${strings.get("oxygen_saturation")}: ${RegionalFormatter.formatNumber(v.primaryValue, 0, strings.language)}%"
                    VitalType.TEMPERATURE -> "${strings.get("body_temperature")}: ${RegionalFormatter.formatTemperature(v.primaryValue, tempUnit, strings.language)}"
                    VitalType.WEIGHT -> "${strings.get("body_weight")}: ${RegionalFormatter.formatWeight(v.primaryValue, weightUnit, strings.language)}"
                    VitalType.HEIGHT -> "${strings.get("vital_height")}: ${RegionalFormatter.formatHeight(v.primaryValue, strings.language)}"
                    VitalType.BMI -> "${strings.get("vital_bmi")}: ${RegionalFormatter.formatBmi(v.primaryValue, strings.language)}"
                    VitalType.SLEEP_HOURS -> "${strings.get("vital_sleep")}: ${RegionalFormatter.formatSleepHours(v.primaryValue, strings.language)}"
                }
                val dt = "${RegionalFormatter.formatShortDate(v.measuredEpochMs, strings.language)} ${RegionalFormatter.formatTime(v.measuredEpochMs, use24Hour, strings.language)}"
                val notePart = if (config.includePersonalNotes && v.note.isNotBlank()) " — ${v.note}" else ""
                "• $dt — $label (${v.source})$notePart"
            }
        }

        val symptomLines = if (filteredSymptoms.isEmpty()) {
            listOf(strings.get("symptom_empty_state"))
        } else {
            filteredSymptoms.take(30).map { sym ->
                val dt = "${RegionalFormatter.formatShortDate(sym.recordedEpochMs, strings.language)} ${RegionalFormatter.formatTime(sym.recordedEpochMs, use24Hour, strings.language)}"
                val moodLabel = strings.get("mood_${sym.mood}")
                val symLabels = sym.symptoms.joinToString(", ") { strings.get("sym_$it") }
                val other = if (sym.otherSymptomText.isNotBlank()) " (${sym.otherSymptomText})" else ""
                val notePart = if (config.includePersonalNotes && sym.note.isNotBlank()) " — ${sym.note}" else ""
                "• $dt — $moodLabel | ${strings.get("symptom_severity_short", sym.severity.toInt())}" +
                    (if (symLabels.isNotBlank()) " | $symLabels$other" else "") + notePart
            }
        }

        val routineLines = if (filteredRoutines.isEmpty()) {
            listOf(strings.get("routine_empty_state"))
        } else {
            val avgWater = filteredRoutines.map { it.waterMl }.average().toInt()
            val avgWalk = filteredRoutines.map { it.walkMinutes }.average().toInt()
            buildList {
                add("• ${strings.get("water_intake")}: ${RegionalFormatter.formatNumber(avgWater.toDouble(), 0, strings.language)} ml / ${strings.get("chart_avg")}")
                add("• ${strings.get("walk_minutes")}: ${RegionalFormatter.formatNumber(avgWalk.toDouble(), 0, strings.language)} min / ${strings.get("chart_avg")}")
                filteredRoutines.take(14).forEach { r ->
                    val notePart = if (config.includePersonalNotes && r.activityNote.isNotBlank()) " — ${r.activityNote}" else ""
                    add("  ${r.dateKey}: ${r.waterMl} ml, ${r.walkMinutes} min$notePart")
                }
            }
        }

        val apptLines = if (filteredAppointments.isEmpty()) {
            listOf(strings.get("empty_appointments"))
        } else {
            buildList {
                filteredAppointments.take(20).forEach { apt ->
                    val dt = RegionalFormatter.formatDate(apt.appointmentEpochMs, strings.language)
                    val addrPart = if (apt.address.isNotBlank()) " (${apt.address})" else ""
                    add("• $dt — ${apt.doctorName} (${apt.specialty}) @ ${apt.clinicName}$addrPart")
                    if (config.includePersonalNotes && apt.questions.isNotBlank()) {
                        add("  ${strings.get("appt_questions_label")}: ${apt.questions}")
                    }
                    if (config.includePersonalNotes && apt.notes.isNotBlank()) {
                        add("  ${apt.notes}")
                    }
                }
            }
        }

        val bpChartPts = filteredVitals
            .filter { VitalType.fromRaw(it.type) == VitalType.BLOOD_PRESSURE }
            .sortedBy { it.measuredEpochMs }
            .takeLast(14)
            .map { it.primaryValue.toFloat() to (it.secondaryValue ?: 0.0).toFloat() }
        val glucoseChartPts = filteredVitals
            .filter { VitalType.fromRaw(it.type) == VitalType.BLOOD_GLUCOSE }
            .sortedBy { it.measuredEpochMs }
            .takeLast(14)
            .map { it.primaryValue.toFloat() }

        val dateRangeLabel = "${RegionalFormatter.formatShortDate(startMs, strings.language)} – ${RegionalFormatter.formatShortDate(endMs, strings.language)}"

        return ReportDocumentData(
            title = "${strings.get("app_name")} — $reportTitle",
            subtitle = "${patient.fullName}  •  $dateRangeLabel",
            disclaimer = disclaimer,
            adherenceSummaryLine = adherenceLine,
            medicationsHeading = strings.get("today_medications"),
            medicationLines = medLines,
            vitalsHeading = strings.get("vitals_title"),
            vitalLines = vitalLines,
            appointmentsHeading = strings.get("appointments_title"),
            appointmentLines = apptLines,
            safeFileName = buildSafeFileName(patient.fullName),
            symptomsHeading = strings.get("health_section_symptoms"),
            symptomLines = symptomLines,
            routinesHeading = strings.get("health_section_routines"),
            routineLines = routineLines,
            adherencePct = adherencePct,
            chartBpPoints = bpChartPts,
            chartGlucosePoints = glucoseChartPts,
            includeCharts = config.includeCharts && (allowDoseLogs || allowVitals),
            showMedicationsSection = config.includeMedicationStats && (allowMeds || allowDoseLogs),
            showVitalsSection = config.includeVitals && allowVitals,
            showSymptomsSection = config.includeSymptomsMood && allowSymptoms,
            showRoutinesSection = config.includeRoutines && allowVitals,
            showAppointmentsSection = config.includeAppointments && allowAppts
        )
    }

    /**
     * Legacy-compatible overload kept intact for existing callers & tests.
     */
    /** Rapor verisinden yazdırılabilir HTML üretir (iOS'ta UIPrintPageRenderer ile PDF'e çevrilir). */
    fun buildHtml(data: ReportDocumentData, strings: LocalizedStrings): String {
        val rtl = strings.language.isRtl
        fun esc(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        fun rows(lines: List<String>) = if (lines.isEmpty()) "<p class='muted'>—</p>" else
            "<table>" + lines.joinToString("") { line ->
                val cells = line.split(" • ", " | ").map { esc(it.trim()) }
                "<tr>" + cells.joinToString("") { "<td>$it</td>" } + "</tr>"
            } + "</table>"
        fun section(show: Boolean, heading: String, body: String) = if (!show) "" else "<h2>${esc(heading)}</h2>$body"
        val chart = if (!data.includeCharts) "" else {
            val pct = data.adherencePct.coerceIn(0, 100)
            "<div class='bar'><div class='fill' style='width:$pct%'></div></div><p class='muted'>${esc(strings.get("adherence_rate"))}: $pct%</p>"
        }
        return buildString {
            append("<!DOCTYPE html><html dir='${if (rtl) "rtl" else "ltr"}'><head><meta charset='utf-8'><style>")
            append("body{font-family:-apple-system,Helvetica,Arial,sans-serif;color:#223034;font-size:10.5pt;margin:0}")
            append(".banner{background:#008F83;color:#fff;border-radius:14px;padding:14px 18px;margin-bottom:12px}")
            append(".banner h1{font-size:18pt;margin:0}.banner p{margin:4px 0 0;color:#E0F6F0;font-size:11pt}")
            append("h2{color:#103E46;font-size:13.5pt;border-bottom:2px solid #E8F7F3;padding-bottom:4px;margin-top:16px}")
            append("table{width:100%;border-collapse:collapse}td{padding:5px 6px;border-bottom:1px solid #E8F7F3;vertical-align:top}")
            append("tr:nth-child(even){background:#F4F8F7}.muted{color:#4F6268;font-size:9.5pt}")
            append(".bar{height:10px;background:#E8F7F3;border-radius:5px;overflow:hidden}.fill{height:10px;background:#008F83}")
            append("</style></head><body>")
            append("<div class='banner'><h1>${esc(data.title)}</h1><p>${esc(data.subtitle)}</p></div>")
            append("<p class='muted'>${esc(data.disclaimer)}</p>")
            append(chart)
            append(section(data.showMedicationsSection, data.medicationsHeading, "<p>${esc(data.adherenceSummaryLine)}</p>" + rows(data.medicationLines)))
            append(section(data.showVitalsSection, data.vitalsHeading, rows(data.vitalLines)))
            append(section(data.showSymptomsSection, data.symptomsHeading, rows(data.symptomLines)))
            append(section(data.showRoutinesSection, data.routinesHeading, rows(data.routineLines)))
            append(section(data.showAppointmentsSection, data.appointmentsHeading, rows(data.appointmentLines)))
            append("</body></html>")
        }
    }

    /**
     * Raporu PDF olarak uygulamanın geçici klasörüne yazar ve yolunu döner (herkese açık konuma yazılmaz).
     * Yalnız kullanıcı istediğinde çağrılır.
     */
    suspend fun generateCustomHealthReport(
        context: Context,
        patient: PatientProfile,
        permissions: ActiveCarePermissions = ActiveCarePermissions(isOwner = true),
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        vitals: List<VitalMeasurement>,
        appointments: List<Appointment>,
        symptomLogs: List<SymptomMoodLog>,
        routineLogs: List<DailyRoutineLog>,
        strings: LocalizedStrings,
        use24Hour: Boolean,
        tempUnit: String,
        glucoseUnit: String,
        weightUnit: String = "kg",
        config: ReportConfig = ReportConfig()
    ): String? {
        val data = buildCustomReportData(
            patient = patient, permissions = permissions, medications = medications, doseLogs = doseLogs,
            vitals = vitals, appointments = appointments, symptomLogs = symptomLogs, routineLogs = routineLogs,
            strings = strings, use24Hour = use24Hour, tempUnit = tempUnit, glucoseUnit = glucoseUnit,
            weightUnit = weightUnit, config = config
        )
        val bridge = Host.bridge ?: return null
        return bridge.renderPdfAwait(buildHtml(data, strings), data.safeFileName)
    }

    suspend fun sharePdfUri(context: Context, path: String, title: String): Boolean =
        Host.bridge?.shareFileAwait(path, title) ?: false
}
