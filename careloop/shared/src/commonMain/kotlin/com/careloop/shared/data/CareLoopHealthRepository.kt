package com.careloop.shared.data

import com.careloop.shared.model.ActivityLogEntry
import com.careloop.shared.model.Appointment
import com.careloop.shared.model.CaregiverAlert
import com.careloop.shared.model.DailyRoutineLog
import com.careloop.shared.model.DoseLog
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.EmergencyCard
import com.careloop.shared.model.Medication
import com.careloop.shared.model.MedicationLot
import com.careloop.shared.model.PatientProfile
import com.careloop.shared.model.StockHistoryEntry
import com.careloop.shared.model.SymptomMoodLog
import com.careloop.shared.model.VitalMeasurement
import com.careloop.shared.logic.MedicationStockMath
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import com.careloop.shared.compat.System
import com.careloop.shared.model.epochMillis
import com.careloop.shared.model.timestampOfMillis
import com.google.firebase.serialization.setData
import com.google.firebase.serialization.updateData
import com.google.firebase.serialization.toObject
import com.google.firebase.serialization.toObjects
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.careloop.shared.compat.UUID

private const val MAX_SCHEDULE_HISTORY = 20

class CareLoopHealthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun isDeviceOnline(): Boolean =
        CarePlatform.isOnline()

    private suspend fun com.google.android.gms.tasks.Task<*>.awaitIfOnline() {
        if (isDeviceOnline()) await()
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private inline fun <reified T : Any> observeSubcollection(
        patientId: String,
        subcollection: String,
        uid: String
    ): Flow<List<T>> = flow {
        val path = "patientProfiles/$patientId/$subcollection"
        emitAll(
            db.collection("patientProfiles")
                .document(patientId)
                .collection(subcollection)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects<T>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    /** Aile aktivite geçmişi: yalnız viewerUids içinde olunan son 50 kayıt (kurallar yetki iptalinde okumayı kapatır). */
    fun observeActivityLog(patientId: String, uid: String): Flow<List<ActivityLogEntry>> = flow {
        val path = "patientProfiles/$patientId/activityLog"
        emitAll(
            db.collection("patientProfiles")
                .document(patientId)
                .collection("activityLog")
                .whereArrayContains("viewerUids", uid)
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects<ActivityLogEntry>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMedications(patientId: String, uid: String): Flow<List<Medication>> =
        observeSubcollection(patientId, "medications", uid)

    fun observeDoseLogs(patientId: String, uid: String): Flow<List<DoseLog>> =
        observeSubcollection(patientId, "doseLogs", uid)

    fun observeStockHistory(patientId: String, uid: String): Flow<List<StockHistoryEntry>> =
        observeSubcollection(patientId, "stockHistory", uid)

    fun observeVitals(patientId: String, uid: String): Flow<List<VitalMeasurement>> =
        observeSubcollection(patientId, "vitalMeasurements", uid)

    fun observeAppointments(patientId: String, uid: String): Flow<List<Appointment>> =
        observeSubcollection(patientId, "appointments", uid)

    fun observeSymptomLogs(patientId: String, uid: String): Flow<List<SymptomMoodLog>> =
        observeSubcollection(patientId, "symptomLogs", uid)

    fun observeRoutineLogs(patientId: String, uid: String): Flow<List<DailyRoutineLog>> =
        observeSubcollection(patientId, "routineLogs", uid)

    fun observeAlerts(patientId: String, uid: String): Flow<List<CaregiverAlert>> =
        observeSubcollection(patientId, "caregiverAlerts", uid)

    fun observeHasPendingWrites(
        patientId: String,
        subcollection: String,
        uid: String
    ): Flow<Boolean> = flow {
        emitAll(
            db.collection("patientProfiles")
                .document(patientId)
                .collection(subcollection)
                .whereArrayContains("authorizedUids", uid)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.metadata.hasPendingWrites() }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    fun observeEmergencyCard(patient: PatientProfile, uid: String): Flow<EmergencyCard?> = flow {
        val path = "patientProfiles/${patient.id}/emergencyCard"
        val query = if (patient.ownerUid == uid) {
            db.collection("patientProfiles").document(patient.id)
                .collection("emergencyCard")
                .whereEqualTo("ownerUid", uid)
        } else {
            db.collection("patientProfiles").document(patient.id)
                .collection("emergencyCard")
                .whereArrayContains("sharedWithUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects<EmergencyCard>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveMedication(patient: PatientProfile, med: Medication): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isCreate = med.id.isBlank()
        val medId = if (isCreate) "med_${UUID.randomUUID().toString().take(12)}" else med.id
        val docRef = db.collection("patientProfiles").document(patient.id)
            .collection("medications").document(medId)
        return try {
            val effectiveArchived = med.archived
            val effectiveActive = if (effectiveArchived) false else med.active
            val safeStock = med.stockQuantity.coerceIn(0L, 10000L)
            val resolvedLots = if (med.lots.isNotEmpty()) {
                med.lots.take(20).map { lot ->
                    lot.copy(
                        lotId = lot.lotId.ifBlank { "lot_${UUID.randomUUID().toString().take(8)}" },
                        quantity = lot.quantity.coerceIn(0L, 10000L),
                        expiryDate = lot.expiryDate.trim().take(32),
                        batchNumber = lot.batchNumber.trim().take(40)
                    )
                }
            } else if (safeStock > 0L || med.expiryDate.isNotBlank() || med.batchNumber.isNotBlank()) {
                listOf(
                    MedicationLot(
                        lotId = "lot_default",
                        quantity = safeStock,
                        expiryDate = med.expiryDate.trim().take(32),
                        batchNumber = med.batchNumber.trim().take(40),
                        addedEpochMs = System.currentTimeMillis()
                    )
                )
            } else emptyList()
            // Parti toplamı her zaman stok miktarına eşit tutulur (Firestore kuralı da bunu doğrular)
            val lotMaps = serializeLots(
                MedicationStockMath.normalizeLotsToTotal(resolvedLots, safeStock, med.expiryDate.trim().take(32), med.batchNumber.trim().take(40))
            )
            val lotSummary = MedicationStockMath.summarizeLots(resolvedLots)
            val effectiveExpiry = (lotSummary.nearestExpiryDate.ifBlank { med.expiryDate.trim() }).take(32)
            val effectiveBatch = (lotSummary.nearestBatchNumber.ifBlank { med.batchNumber.trim() }).take(40)
            val payload = mutableMapOf<String, Any?>(
                "patientId" to patient.id,
                "ownerUid" to patient.ownerUid,
                "authorizedUids" to patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) },
                "name" to med.name.trim().take(100),
                "dosage" to med.dosage.trim().take(60),
                "dosageUnit" to med.dosageUnit.trim().take(24),
                "medType" to med.medType.trim().ifBlank { "tablet" }.take(24),
                "shapeType" to med.shapeType.trim().ifBlank { "pill_oval" }.take(32),
                "colorToken" to med.colorToken.trim().ifBlank { "teal" }.take(24),
                "appearanceTag" to med.appearanceTag.trim().take(80),
                "frequencyType" to med.frequencyType,
                "scheduledTimes" to med.scheduledTimes.take(12),
                "daysOfWeek" to med.daysOfWeek.take(7),
                "startDate" to med.startDate.take(32),
                "endDate" to med.endDate.trim().take(32),
                "instructions" to med.instructions.trim().take(300),
                "photoUri" to med.photoUri.trim().take(500),
                "boxCount" to med.boxCount.coerceIn(0L, 100L),
                "unitsPerBox" to med.unitsPerBox.coerceIn(1L, 1000L),
                "stockQuantity" to safeStock,
                "lowStockThreshold" to med.lowStockThreshold.coerceIn(0L, 500L),
                "doseAmountPerIntake" to med.doseAmountPerIntake.coerceIn(1L, 50L),
                "expiryDate" to effectiveExpiry,
                "batchNumber" to effectiveBatch,
                "lots" to lotMaps,
                "barcodeRaw" to med.barcodeRaw.trim().take(128),
                "barcodeFormat" to med.barcodeFormat.trim().take(32),
                "reminderEnabled" to med.reminderEnabled,
                "notifyCaregiverOnMiss" to med.notifyCaregiverOnMiss,
                "escalationMinutes" to med.escalationMinutes.coerceIn(5L, 240L),
                "active" to effectiveActive,
                "archived" to effectiveArchived,
                "archivedAtEpochMs" to med.archivedAtEpochMs.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isCreate) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                val batch = db.batch()
                batch.setData(docRef, payload.filterValues { it != null }.mapValues { it.value!! })
                val historyId = "stk_${UUID.randomUUID().toString().take(12)}"
                val historyRef = db.collection("patientProfiles").document(patient.id)
                    .collection("stockHistory").document(historyId)
                batch.setData(
                    historyRef,
                    mapOf(
                        "patientId" to patient.id,
                        "medicationId" to medId,
                        "medicationName" to med.name.trim().take(100),
                        "ownerUid" to patient.ownerUid,
                        "authorizedUids" to patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) },
                        "delta" to safeStock,
                        "previousQuantity" to 0L,
                        "newQuantity" to safeStock,
                        "reason" to "initial",
                        "opId" to "init_$medId",
                        "actorUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().awaitIfOnline()
            } else {
                // Stok ve partiler doğrudan üzerine yazılmaz: başka cihazın güncel stoku korunur, değişiklik
                // geçmişe kaydedilir (adjustMedicationStock, işlem içinde ve deterministik kimlikle).
                val updateMap = payload.filterKeys { it != "patientId" && it != "ownerUid" && it != "stockQuantity" && it != "lots" }
                    .filterValues { it != null }
                    .mapValues { it.value!! }
                val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
                val cachedStock = cached?.getLong("stockQuantity")
                val cachedLots = cached?.get("lots")
                val planSource = cached ?: runCatching { docRef.get().await() }.getOrNull()
                val historyUpdate = planSource?.let { snap ->
                    val oldTimes = (snap.get("scheduledTimes") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val oldDays = (snap.get("daysOfWeek") as? List<*>)?.filterIsInstance<Number>()?.map { it.toLong() }.orEmpty()
                    val oldFreq = snap.getString("frequencyType").orEmpty().ifBlank { "daily" }
                    val newTimes = med.scheduledTimes.take(12)
                    val newDays = med.daysOfWeek.take(7)
                    if (oldTimes == newTimes && oldDays == newDays && oldFreq == med.frequencyType) return@let null
                    val existing = (snap.get("scheduleHistory") as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
                    val entry = mapOf(
                        "until" to todayIso(),
                        "scheduledTimes" to oldTimes.take(12),
                        "daysOfWeek" to oldDays.take(7),
                        "frequencyType" to oldFreq
                    )
                    mapOf("scheduleHistory" to (existing + entry).takeLast(MAX_SCHEDULE_HISTORY))
                }.orEmpty()
                docRef.updateData(updateMap + historyUpdate).awaitIfOnline()
                if (cachedStock == null || cachedStock != safeStock || cachedLots != lotMaps) {
                    adjustMedicationStock(patient, med.copy(id = medId), safeStock, "manual_verify",
                        MedicationStockMath.normalizeLotsToTotal(resolvedLots, safeStock)).getOrThrow()
                }
            }
            Result.success(medId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun archiveMedication(
        patientId: String,
        medId: String,
        archived: Boolean
    ): Result<Unit> {
        val path = "patientProfiles/$patientId/medications/$medId"
        return try {
            requireUid()
            db.document(path).updateData(
                mapOf(
                    "archived" to archived,
                    "active" to !archived,
                    "archivedAtEpochMs" to if (archived) System.currentTimeMillis() else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedication(patientId: String, medId: String): Result<Unit> {
        val path = "patientProfiles/$patientId/medications/$medId"
        return try {
            requireUid()
            db.document(path).delete().awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    data class DoseActionOutcome(
        val stockWasZero: Boolean = false,
        val finalStock: Long = 0L
    )

    /** Doz kaydındaki stok defteri: uygulanmış miktar, parti dağılımı, revizyon (eski kayıtlarda tahmin). */
    private data class DoseLedger(val applied: Long, val lots: Map<String, Long>, val rev: Long, val hasLedger: Boolean)

    private fun readDoseLedger(logSnap: DocumentSnapshot?, doseAmt: Long): DoseLedger {
        if (logSnap == null || !logSnap.exists()) return DoseLedger(0L, emptyMap(), 0L, false)
        val rev = logSnap.getLong("stockRev") ?: 0L
        if (logSnap.contains("stockApplied")) {
            val lots = (logSnap.get("stockLots") as? Map<*, *>)?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val q = (v as? Number)?.toLong() ?: return@mapNotNull null
                key to q
            }?.toMap().orEmpty()
            return DoseLedger((logSnap.getLong("stockApplied") ?: 0L).coerceIn(0L, 50L), lots, rev, true)
        }
        val prev = DoseStatus.fromRaw(logSnap.getString("status"))
        return DoseLedger(MedicationStockMath.legacyAppliedAmount(prev, doseAmt), emptyMap(), rev, false)
    }

    private fun todayIso(): String =
        com.careloop.shared.compat.SimpleDateFormat("yyyy-MM-dd").format(com.careloop.shared.compat.Date())

    private fun ledgerFields(applied: Long, lots: Map<String, Long>, rev: Long, pending: Boolean): Map<String, Any> = mapOf(
        "stockApplied" to applied.coerceIn(0L, 50L),
        "stockLots" to lots.entries.take(20).associate { it.key.take(40) to it.value.coerceIn(0L, 50L) },
        "stockRev" to rev.coerceAtLeast(0L),
        "stockPending" to pending
    )

    private fun stockHistoryMap(
        patient: PatientProfile, medId: String, medName: String, authUids: List<String>, uid: String,
        delta: Long, prev: Long, next: Long, reason: String, opId: String, doseLogId: String? = null
    ): Map<String, Any> = (doseLogId?.let { mapOf("doseLogId" to it) } ?: emptyMap<String, Any>()) + mapOf(
        "patientId" to patient.id,
        "medicationId" to medId,
        "medicationName" to medName.take(100),
        "ownerUid" to patient.ownerUid,
        "authorizedUids" to authUids,
        "delta" to delta,
        "previousQuantity" to prev,
        "newQuantity" to next,
        "reason" to reason,
        "opId" to opId.take(120),
        "actorUid" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    )

    /**
     * Doz işlemi. Çevrimiçi: tek Firestore işleminde doz durumu + stok defteri + parti + geçmiş birlikte yazılır;
     * stok yalnızca (hedef − uygulanmış) kadar değişir, geçmiş belgesi deterministik kimlik taşır → aynı doz iki
     * cihazdan onaylansa da stok bir kez düşer. Çevrimdışı: yalnız doz durumu `stockPending = true` ile kuyruğa
     * yazılır (stok değişmez); bağlantı gelince [reconcilePendingDoseStock] uzlaştırır. Doz kaydı asla silinmez.
     */
    suspend fun recordDoseAction(
        patient: PatientProfile,
        med: Medication,
        dateKey: String,
        scheduledTime: String,
        scheduledEpochMs: Long,
        newStatus: DoseStatus,
        existingLog: DoseLog? = null,
        snoozeUntilMs: Long? = null,
        lowStockAlertTitle: String = "",
        lowStockAlertDetail: String = ""
    ): Result<DoseActionOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val logId = existingLog?.id?.takeIf { it.isNotBlank() }
            ?: MedicationStockMath.doseLogId(med.id, dateKey, scheduledTime)
        val patientRef = db.collection("patientProfiles").document(patient.id)
        val logRef = patientRef.collection("doseLogs").document(logId)
        val medRef = patientRef.collection("medications").document(med.id)
        val alertRef = patientRef.collection("caregiverAlerts").document("low_${med.id}_$dateKey")
        val escAlertRef = patientRef.collection("caregiverAlerts")
            .document("esc_${med.id}_${dateKey}_${scheduledTime.replace(":", "")}")
        val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }

        suspend fun offline(): Result<DoseActionOutcome> = Result.success(
            enqueueDoseActionOffline(uid, patient, med, dateKey, scheduledTime, scheduledEpochMs, newStatus,
                existingLog, snoozeUntilMs, logRef, medRef, escAlertRef, authUids)
        )

        return try {
            if (!isDeviceOnline()) return offline()
            val outcome = db.runTransaction { tx ->
                // Firestore işleminde tüm okumalar yazmalardan önce
                val logSnap = tx.get(logRef)
                val medSnap = tx.get(medRef)
                val alertSnap = if (newStatus == DoseStatus.TAKEN && lowStockAlertTitle.isNotBlank()) tx.get(alertRef) else null
                val escAlertSnap = if (uid == patient.ownerUid &&
                    (newStatus == DoseStatus.TAKEN || newStatus == DoseStatus.SKIPPED)) tx.get(escAlertRef) else null

                val logExists = logSnap.exists()
                val prevStatus = if (logExists) DoseStatus.fromRaw(logSnap.getString("status")) else null
                val doseAmt = (medSnap.getLong("doseAmountPerIntake") ?: med.doseAmountPerIntake).coerceIn(1L, 50L)
                val ledger = readDoseLedger(logSnap, doseAmt)

                var finalStock = med.stockQuantity.coerceIn(0L, 10000L)
                var stockWasZero = newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN && finalStock <= 0L
                var newLedger = ledger
                if (medSnap.exists()) {
                    val freshStock = (medSnap.getLong("stockQuantity") ?: med.stockQuantity).coerceIn(0L, 10000L)
                    val freshExpiry = (medSnap.getString("expiryDate") ?: med.expiryDate).take(32)
                    val freshBatch = (medSnap.getString("batchNumber") ?: med.batchNumber).take(40)
                    val freshThreshold = (medSnap.getLong("lowStockThreshold") ?: med.lowStockThreshold).coerceIn(0L, 500L)
                    stockWasZero = newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN && freshStock <= 0L
                    val plan = MedicationStockMath.planDoseStock(
                        status = newStatus, doseAmountPerIntake = doseAmt,
                        alreadyApplied = ledger.applied, appliedLots = ledger.lots,
                        currentStock = freshStock,
                        lots = extractLotsFromSnapshot(medSnap, freshStock, freshExpiry, freshBatch),
                        fallbackExpiry = freshExpiry, fallbackBatch = freshBatch, todayIso = todayIso()
                    )
                    finalStock = plan.newQuantity
                    if (plan.delta != 0L && plan.reason != null) {
                        val rev = ledger.rev + 1
                        val summary = MedicationStockMath.summarizeLots(plan.updatedLots)
                        tx.updateData(medRef, mapOf(
                            "lastStockOpId" to MedicationStockMath.doseLedgerOpId(logId, rev),
                            "stockQuantity" to plan.newQuantity,
                            "lots" to serializeLots(plan.updatedLots),
                            "expiryDate" to summary.nearestExpiryDate.ifBlank { freshExpiry },
                            "batchNumber" to summary.nearestBatchNumber.ifBlank { freshBatch },
                            "updatedAt" to FieldValue.serverTimestamp()
                        ))
                        val opId = MedicationStockMath.doseLedgerOpId(logId, rev)
                        tx.setData(patientRef.collection("stockHistory").document(opId), stockHistoryMap(
                            patient, med.id, med.name, authUids, uid, plan.delta, plan.previousQuantity,
                            plan.newQuantity, plan.reason, opId, doseLogId = logId))
                        newLedger = DoseLedger(plan.newApplied, plan.newAppliedLots, rev, true)
                    }
                    if (newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN &&
                        plan.newQuantity <= freshThreshold && lowStockAlertTitle.isNotBlank() &&
                        alertSnap != null && !alertSnap.exists()) {
                        tx.setData(alertRef, mapOf(
                            "patientId" to patient.id,
                            "patientName" to patient.fullName.take(80),
                            "ownerUid" to patient.ownerUid,
                            "authorizedUids" to authUids,
                            "alertType" to "low_stock",
                            "referenceId" to med.id,
                            "title" to lowStockAlertTitle.take(140),
                            "detail" to lowStockAlertDetail.take(300),
                            "acknowledged" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ))
                    }
                }
                val ledgerMap = ledgerFields(newLedger.applied, newLedger.lots, newLedger.rev, pending = false)
                if (!logExists) {
                    val createMap = mutableMapOf<String, Any?>(
                        "patientId" to patient.id,
                        "medicationId" to med.id,
                        "medicationName" to med.name.take(100),
                        "dosage" to med.dosage.take(60),
                        "ownerUid" to patient.ownerUid,
                        "authorizedUids" to authUids,
                        "dateKey" to dateKey,
                        "scheduledTime" to scheduledTime,
                        "scheduledEpochMs" to scheduledEpochMs,
                        "status" to newStatus.value,
                        "snoozeUntilEpochMs" to snoozeUntilMs,
                        "actorUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }.mapValues { it.value!! } + ledgerMap
                    tx.setData(logRef, createMap)
                } else if (prevStatus != newStatus || newStatus == DoseStatus.SNOOZED || newLedger != ledger ||
                    logSnap.getBoolean("stockPending") == true || !ledger.hasLedger) {
                    val updateMap = mutableMapOf<String, Any?>(
                        "status" to newStatus.value,
                        "snoozeUntilEpochMs" to snoozeUntilMs,
                        "actorUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }.mapValues { it.value!! } + ledgerMap
                    tx.updateData(logRef, updateMap)
                }
                if (escAlertSnap != null && escAlertSnap.exists() && escAlertSnap.getBoolean("acknowledged") != true) {
                    tx.updateData(escAlertRef, mapOf("acknowledged" to true, "updatedAt" to FieldValue.serverTimestamp()))
                }
                DoseActionOutcome(stockWasZero = stockWasZero, finalStock = finalStock)
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) return offline()
            handleFirestoreError(e, OperationType.WRITE, logRef.path)
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logRef.path)
            Result.failure(e)
        }
    }

    /** Çevrimdışı doz: stoka dokunmadan doz durumunu kalıcı kuyruğa yazar (stockPending = true). */
    private suspend fun enqueueDoseActionOffline(
        uid: String,
        patient: PatientProfile,
        med: Medication,
        dateKey: String,
        scheduledTime: String,
        scheduledEpochMs: Long,
        newStatus: DoseStatus,
        existingLog: DoseLog?,
        snoozeUntilMs: Long?,
        logRef: com.google.firebase.firestore.DocumentReference,
        medRef: com.google.firebase.firestore.DocumentReference,
        escAlertRef: com.google.firebase.firestore.DocumentReference,
        authUids: List<String>
    ): DoseActionOutcome {
        val cachedLogSnap = runCatching { logRef.get(Source.CACHE).await() }.getOrNull()
        val cachedMedSnap = runCatching { medRef.get(Source.CACHE).await() }.getOrNull()
        val logExists = cachedLogSnap?.exists() ?: (existingLog != null)
        val prevStatus = when {
            cachedLogSnap?.exists() == true -> DoseStatus.fromRaw(cachedLogSnap.getString("status"))
            existingLog != null -> DoseStatus.fromRaw(existingLog.status)
            else -> null
        }
        val currentStock = (cachedMedSnap?.getLong("stockQuantity") ?: med.stockQuantity).coerceIn(0L, 10000L)
        val doseAmt = (cachedMedSnap?.getLong("doseAmountPerIntake") ?: med.doseAmountPerIntake).coerceIn(1L, 50L)
        val ledger = if (cachedLogSnap?.exists() == true) readDoseLedger(cachedLogSnap, doseAmt)
            else DoseLedger(MedicationStockMath.legacyAppliedAmount(prevStatus, doseAmt), emptyMap(), 0L, false)
        // Kullanıcıya gösterilecek tahmini stok (sunucuya yazılmaz)
        val preview = MedicationStockMath.planDoseStock(
            newStatus, doseAmt, ledger.applied, ledger.lots, currentStock,
            extractLotsFromSnapshot(cachedMedSnap, currentStock, med.expiryDate, med.batchNumber), todayIso = todayIso()
        )
        val stockWasZero = newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN && currentStock <= 0L

        val batch = db.batch()
        // Defter alanları yoksa (yeni ya da eski kayıt) tahmini başlangıç değeriyle yazılır; revizyon değişmez
        val ledgerInit: Map<String, Any> = if (ledger.hasLedger) mapOf("stockPending" to true)
            else ledgerFields(ledger.applied, emptyMap(), ledger.rev, pending = true)
        if (!logExists) {
            val createMap = mutableMapOf<String, Any?>(
                "patientId" to patient.id,
                "medicationId" to med.id,
                "medicationName" to med.name.take(100),
                "dosage" to med.dosage.take(60),
                "ownerUid" to patient.ownerUid,
                "authorizedUids" to authUids,
                "dateKey" to dateKey,
                "scheduledTime" to scheduledTime,
                "scheduledEpochMs" to scheduledEpochMs,
                "status" to newStatus.value,
                "snoozeUntilEpochMs" to snoozeUntilMs,
                "actorUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! } + ledgerFields(0L, emptyMap(), 0L, pending = true)
            batch.setData(logRef, createMap)
        } else {
            val updateMap = mutableMapOf<String, Any?>(
                "status" to newStatus.value,
                "snoozeUntilEpochMs" to snoozeUntilMs,
                "actorUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! } + ledgerInit
            batch.updateData(logRef, updateMap)
        }
        if (uid == patient.ownerUid && (newStatus == DoseStatus.TAKEN || newStatus == DoseStatus.SKIPPED)) {
            val escSnap = runCatching { escAlertRef.get(Source.CACHE).await() }.getOrNull()
            if (escSnap != null && escSnap.exists() && escSnap.getBoolean("acknowledged") != true) {
                batch.updateData(escAlertRef, mapOf("acknowledged" to true, "updatedAt" to FieldValue.serverTimestamp()))
            }
        }
        // Firestore kalıcı önbelleğine yazılır; bağlantı gelince senkronize olur
        batch.commit()
        return DoseActionOutcome(stockWasZero = stockWasZero, finalStock = preview.newQuantity)
    }

    /**
     * Bekleyen (çevrimdışı) doz ve stok işlemlerini uzlaştırır. Her biri ayrı işlemde, taze veriyle ve
     * deterministik kimlikle uygulanır; iki cihaz aynı anda çalıştırsa da sonuç tektir. Döner: uygulanan sayısı.
     */
    suspend fun reconcilePendingStock(
        patient: PatientProfile,
        pendingDoseLogIds: List<String>,
        pendingStockOpIds: List<String>
    ): Int {
        val uid = auth.currentUser?.uid ?: return 0
        if (!isDeviceOnline()) return 0
        val patientRef = db.collection("patientProfiles").document(patient.id)
        val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
        var applied = 0
        for (logId in pendingDoseLogIds.distinct().take(50)) {
            val logRef = patientRef.collection("doseLogs").document(logId)
            runCatching {
                db.runTransaction { tx ->
                    val logSnap = tx.get(logRef)
                    if (!logSnap.exists() || logSnap.getBoolean("stockPending") != true) return@runTransaction false
                    val medId = logSnap.getString("medicationId").orEmpty()
                    val medRef = patientRef.collection("medications").document(medId.ifBlank { "_" })
                    val medSnap = tx.get(medRef)
                    val status = DoseStatus.fromRaw(logSnap.getString("status"))
                    val doseAmt = (medSnap.getLong("doseAmountPerIntake") ?: 1L).coerceIn(1L, 50L)
                    val ledger = readDoseLedger(logSnap, doseAmt)
                    var newLedger = ledger
                    if (medSnap.exists()) {
                        val stock = (medSnap.getLong("stockQuantity") ?: 0L).coerceIn(0L, 10000L)
                        val exp = medSnap.getString("expiryDate").orEmpty().take(32)
                        val bat = medSnap.getString("batchNumber").orEmpty().take(40)
                        val plan = MedicationStockMath.planDoseStock(status, doseAmt, ledger.applied, ledger.lots, stock,
                            extractLotsFromSnapshot(medSnap, stock, exp, bat), exp, bat, todayIso())
                        if (plan.delta != 0L && plan.reason != null) {
                            val rev = ledger.rev + 1
                            val summary = MedicationStockMath.summarizeLots(plan.updatedLots)
                            tx.updateData(medRef, mapOf(
                                "lastStockOpId" to MedicationStockMath.doseLedgerOpId(logId, rev),
                                "stockQuantity" to plan.newQuantity,
                                "lots" to serializeLots(plan.updatedLots),
                                "expiryDate" to summary.nearestExpiryDate.ifBlank { exp },
                                "batchNumber" to summary.nearestBatchNumber.ifBlank { bat },
                                "updatedAt" to FieldValue.serverTimestamp()
                            ))
                            val opId = MedicationStockMath.doseLedgerOpId(logId, rev)
                            tx.setData(patientRef.collection("stockHistory").document(opId), stockHistoryMap(
                                patient, medId, logSnap.getString("medicationName").orEmpty().ifBlank { medId },
                                authUids, uid, plan.delta, plan.previousQuantity, plan.newQuantity, plan.reason, opId, doseLogId = logId))
                            newLedger = DoseLedger(plan.newApplied, plan.newAppliedLots, rev, true)
                        }
                    }
                    tx.updateData(logRef, ledgerFields(newLedger.applied, newLedger.lots, newLedger.rev, pending = false) +
                        mapOf("updatedAt" to FieldValue.serverTimestamp()))
                    true
                }.await()
            }.onSuccess { if (it) applied++ }
        }
        for (opId in pendingStockOpIds.distinct().take(50)) {
            val histRef = patientRef.collection("stockHistory").document(opId)
            runCatching {
                db.runTransaction { tx ->
                    val h = tx.get(histRef)
                    if (!h.exists() || h.getBoolean("pending") != true) return@runTransaction false
                    val medRef = patientRef.collection("medications").document(h.getString("medicationId").orEmpty().ifBlank { "_" })
                    val medSnap = tx.get(medRef)
                    if (!medSnap.exists()) {
                        tx.updateData(histRef, mapOf("pending" to false, "delta" to 0L, "previousQuantity" to 0L, "newQuantity" to 0L))
                        return@runTransaction true
                    }
                    val stock = (medSnap.getLong("stockQuantity") ?: 0L).coerceIn(0L, 10000L)
                    val exp = medSnap.getString("expiryDate").orEmpty().take(32)
                    val bat = medSnap.getString("batchNumber").orEmpty().take(40)
                    val reason = h.getString("reason").orEmpty()
                    val target = if (reason == "manual_verify") (h.getLong("targetQuantity") ?: stock)
                        else stock + (h.getLong("delta") ?: 0L)
                    val next = target.coerceIn(0L, 10000L)
                    val lots = MedicationStockMath.normalizeLotsToTotal(
                        extractLotsFromSnapshot(medSnap, stock, exp, bat), stock, exp, bat)
                    val newLots = MedicationStockMath.normalizeLotsToTotal(
                        MedicationStockMath.applyFefoDelta(lots, next - stock, exp, bat), next, exp, bat)
                    val summary = MedicationStockMath.summarizeLots(newLots)
                    tx.updateData(medRef, mapOf(
                        "lastStockOpId" to opId,
                        "stockQuantity" to next,
                        "lots" to serializeLots(newLots),
                        "expiryDate" to summary.nearestExpiryDate.ifBlank { exp },
                        "batchNumber" to summary.nearestBatchNumber.ifBlank { bat },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                    tx.updateData(histRef, mapOf("pending" to false, "delta" to next - stock,
                        "previousQuantity" to stock, "newQuantity" to next))
                    true
                }.await()
            }.onSuccess { if (it) applied++ }
        }
        return applied
    }

    /**
     * Manuel stok düzeltmesi / yenileme. Çevrimiçi: işlemde mutlak hedef yazılır (parti toplamı = stok).
     * Çevrimdışı: stoka dokunulmaz, deterministik kimlikli `pending` geçmiş kaydı kuyruğa yazılır;
     * [reconcilePendingStock] bağlantı gelince uygular (refill göreli, manual_verify mutlak).
     */
    suspend fun adjustMedicationStock(
        patient: PatientProfile,
        med: Medication,
        newQuantity: Long,
        reason: String,
        updatedLots: List<MedicationLot>? = null,
        opKey: String = UUID.randomUUID().toString().take(12)
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeNew = if (updatedLots != null) {
            MedicationStockMath.summarizeLots(updatedLots).totalQuantity.coerceIn(0L, 10000L)
        } else {
            newQuantity.coerceIn(0L, 10000L)
        }
        val patientRef = db.collection("patientProfiles").document(patient.id)
        val medRef = patientRef.collection("medications").document(med.id)
        val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
        val opId = "adj_${med.id}_${reason}_$opKey".take(120)
        val histRef = patientRef.collection("stockHistory").document(opId)

        fun enqueueOffline() {
            val prev = med.stockQuantity.coerceIn(0L, 10000L)
            histRef.setData(stockHistoryMap(patient, med.id, med.name, authUids, uid, safeNew - prev, prev, safeNew, reason, opId) +
                mapOf("pending" to true, "targetQuantity" to safeNew))
        }

        return try {
            if (!isDeviceOnline()) { enqueueOffline(); return Result.success(Unit) }
            db.runTransaction { tx ->
                if (tx.get(histRef).exists()) return@runTransaction null // aynı işlem tekrar gönderildi
                val medSnap = tx.get(medRef)
                val freshPrev = (medSnap.getLong("stockQuantity") ?: med.stockQuantity).coerceIn(0L, 10000L)
                val freshExpiry = (medSnap.getString("expiryDate") ?: med.expiryDate).take(32)
                val freshBatch = (medSnap.getString("batchNumber") ?: med.batchNumber).take(40)
                val freshLots = extractLotsFromSnapshot(medSnap, freshPrev, freshExpiry, freshBatch)
                val delta = safeNew - freshPrev
                val targetLots = MedicationStockMath.normalizeLotsToTotal(
                    updatedLots ?: MedicationStockMath.applyFefoDelta(
                        MedicationStockMath.normalizeLotsToTotal(freshLots, freshPrev, freshExpiry, freshBatch),
                        delta, freshExpiry, freshBatch),
                    safeNew, freshExpiry, freshBatch)
                if (delta == 0L && serializeLots(targetLots) == serializeLots(
                        MedicationStockMath.normalizeLotsToTotal(freshLots, freshPrev, freshExpiry, freshBatch))) {
                    return@runTransaction null
                }
                val summary = MedicationStockMath.summarizeLots(targetLots)
                tx.updateData(medRef, mapOf(
                    "lastStockOpId" to histRef.id,
                    "stockQuantity" to safeNew,
                    "lots" to serializeLots(targetLots),
                    "expiryDate" to summary.nearestExpiryDate.ifBlank { freshExpiry },
                    "batchNumber" to summary.nearestBatchNumber.ifBlank { freshBatch },
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
                tx.setData(histRef, stockHistoryMap(patient, med.id, med.name, authUids, uid, delta, freshPrev, safeNew, reason, opId))
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) { enqueueOffline(); return Result.success(Unit) }
            handleFirestoreError(e, OperationType.UPDATE, medRef.path)
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, medRef.path)
            Result.failure(e)
        }
    }

    suspend fun addVitalMeasurement(
        patient: PatientProfile,
        type: String,
        primaryValue: Double,
        secondaryValue: Double?,
        unit: String,
        source: String,
        note: String,
        thresholdExceeded: Boolean,
        alertTitle: String = "",
        alertDetail: String = "",
        measuredEpochMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val vitalId = "vit_${UUID.randomUUID().toString().take(12)}"
        val docRef = db.collection("patientProfiles").document(patient.id)
            .collection("vitalMeasurements").document(vitalId)
        return try {
            val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
            val payload = mutableMapOf<String, Any?>(
                "patientId" to patient.id,
                "ownerUid" to patient.ownerUid,
                "authorizedUids" to authUids,
                "type" to type,
                "primaryValue" to primaryValue,
                "secondaryValue" to secondaryValue,
                "unit" to unit.take(20),
                "source" to source.trim().ifBlank { "Manual" }.take(60),
                "note" to note.trim().take(300).ifBlank { null },
                "thresholdExceeded" to thresholdExceeded,
                "measuredEpochMs" to measuredEpochMs.coerceAtLeast(1L),
                "actorUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }

            val batch = db.batch()
            batch.setData(docRef, payload)
            if (thresholdExceeded && alertTitle.isNotBlank()) {
                val alertId = "thr_$vitalId"
                batch.setData(
                    db.collection("patientProfiles").document(patient.id)
                        .collection("caregiverAlerts").document(alertId),
                    mapOf(
                        "patientId" to patient.id,
                        "patientName" to patient.fullName.take(80),
                        "ownerUid" to patient.ownerUid,
                        "authorizedUids" to authUids,
                        "alertType" to "threshold_notice",
                        "referenceId" to vitalId,
                        "title" to alertTitle.take(140),
                        "detail" to alertDetail.take(300),
                        "acknowledged" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateVitalMeasurement(
        patient: PatientProfile,
        vital: VitalMeasurement
    ): Result<Unit> {
        val path = "patientProfiles/${patient.id}/vitalMeasurements/${vital.id}"
        return try {
            requireUid()
            val updateMap = mapOf<String, Any>(
                "type" to vital.type,
                "primaryValue" to vital.primaryValue,
                "unit" to vital.unit.take(20),
                "source" to vital.source.trim().ifBlank { "Manual" }.take(60),
                "note" to vital.note.trim().take(300),
                "thresholdExceeded" to vital.thresholdExceeded,
                "measuredEpochMs" to vital.measuredEpochMs.coerceAtLeast(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).let { base ->
                if (vital.secondaryValue != null) base + ("secondaryValue" to vital.secondaryValue) else base
            }
            db.document(path).updateData(updateMap).awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVitalMeasurement(patientId: String, vitalId: String): Result<Unit> {
        val path = "patientProfiles/$patientId/vitalMeasurements/$vitalId"
        return try {
            requireUid()
            db.document(path).delete().awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSymptomMoodLog(
        patient: PatientProfile,
        log: SymptomMoodLog
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isCreate = log.id.isBlank()
        val logId = if (isCreate) "sym_${UUID.randomUUID().toString().take(12)}" else log.id
        val docRef = db.collection("patientProfiles").document(patient.id)
            .collection("symptomLogs").document(logId)
        return try {
            val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
            val cleanSymptoms = log.symptoms.map { it.trim().take(40) }.filter { it.isNotBlank() }.distinct().take(12)
            if (isCreate) {
                val createMap = mutableMapOf<String, Any?>(
                    "patientId" to patient.id,
                    "ownerUid" to patient.ownerUid,
                    "authorizedUids" to authUids,
                    "mood" to log.mood.ifBlank { "normal" },
                    "symptoms" to cleanSymptoms,
                    "otherSymptomText" to log.otherSymptomText.trim().take(120).ifBlank { null },
                    "severity" to log.severity.coerceIn(1L, 5L),
                    "recordedEpochMs" to log.recordedEpochMs.coerceAtLeast(1L),
                    "note" to log.note.trim().take(400).ifBlank { null },
                    "actorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.setData(createMap).awaitIfOnline()
            } else {
                val updateMap = mapOf<String, Any>(
                    "mood" to log.mood.ifBlank { "normal" },
                    "symptoms" to cleanSymptoms,
                    "otherSymptomText" to log.otherSymptomText.trim().take(120),
                    "severity" to log.severity.coerceIn(1L, 5L),
                    "recordedEpochMs" to log.recordedEpochMs.coerceAtLeast(1L),
                    "note" to log.note.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.updateData(updateMap).awaitIfOnline()
            }
            Result.success(logId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSymptomMoodLog(patientId: String, logId: String): Result<Unit> {
        val path = "patientProfiles/$patientId/symptomLogs/$logId"
        return try {
            requireUid()
            db.document(path).delete().awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDailyRoutine(
        patient: PatientProfile,
        dateKey: String,
        waterMl: Long,
        walkMinutes: Long,
        activityDone: Boolean,
        activityNote: String,
        existingLog: DailyRoutineLog?
    ): Result<Unit> {
        return try {
            requireUid()
            val logId = existingLog?.id?.takeIf { it.isNotBlank() } ?: "rt_$dateKey"
            val docRef = db.collection("patientProfiles").document(patient.id)
                .collection("routineLogs").document(logId)
            if (existingLog == null) {
                val createMap = mutableMapOf<String, Any?>(
                    "patientId" to patient.id,
                    "ownerUid" to patient.ownerUid,
                    "authorizedUids" to patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) },
                    "dateKey" to dateKey,
                    "waterMl" to waterMl.coerceIn(0L, 15000L),
                    "walkMinutes" to walkMinutes.coerceIn(0L, 1440L),
                    "activityDone" to activityDone,
                    "activityNote" to activityNote.trim().take(200).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.setData(createMap).awaitIfOnline()
            } else {
                val updateMap = mutableMapOf<String, Any?>(
                    "waterMl" to waterMl.coerceIn(0L, 15000L),
                    "walkMinutes" to walkMinutes.coerceIn(0L, 1440L),
                    "activityDone" to activityDone,
                    "activityNote" to activityNote.trim().take(200).ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.updateData(updateMap).awaitIfOnline()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "patientProfiles/${patient.id}/routineLogs/$dateKey")
            Result.failure(e)
        }
    }

    suspend fun saveAppointment(patient: PatientProfile, appt: Appointment): Result<String> {
        return try {
            requireUid()
            val isCreate = appt.id.isBlank()
            val apptId = if (isCreate) "apt_${UUID.randomUUID().toString().take(12)}" else appt.id
            val docRef = db.collection("patientProfiles").document(patient.id)
                .collection("appointments").document(apptId)
            val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
            val checklistMaps = appt.prepChecklist.take(30).map { item ->
                mapOf(
                    "id" to item.id.ifBlank { "chk_${UUID.randomUUID().toString().take(6)}" },
                    "label" to item.label.trim().take(120),
                    "checked" to item.checked
                )
            }
            if (isCreate) {
                val payload = mutableMapOf<String, Any?>(
                    "patientId" to patient.id,
                    "ownerUid" to patient.ownerUid,
                    "authorizedUids" to authUids,
                    "doctorName" to appt.doctorName.trim().take(100),
                    "clinicName" to appt.clinicName.trim().take(120),
                    "address" to appt.address.trim().take(240).ifBlank { null },
                    "specialty" to appt.specialty.trim().take(80),
                    "appointmentEpochMs" to appt.appointmentEpochMs,
                    "nextCheckupDate" to appt.nextCheckupDate.trim().take(32).ifBlank { null },
                    "notes" to appt.notes.trim().take(500).ifBlank { null },
                    "questions" to appt.questions.trim().take(600).ifBlank { null },
                    "prepChecklist" to checklistMaps,
                    "reminderEnabled" to appt.reminderEnabled,
                    "completed" to appt.completed,
                    "actorUid" to auth.currentUser?.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.setData(payload).awaitIfOnline()
            } else {
                val updateMap = mapOf<String, Any>(
                    "doctorName" to appt.doctorName.trim().take(100),
                    "clinicName" to appt.clinicName.trim().take(120),
                    "address" to appt.address.trim().take(240),
                    "specialty" to appt.specialty.trim().take(80),
                    "appointmentEpochMs" to appt.appointmentEpochMs,
                    "nextCheckupDate" to appt.nextCheckupDate.trim().take(32),
                    "notes" to appt.notes.trim().take(500),
                    "questions" to appt.questions.trim().take(600),
                    "prepChecklist" to checklistMaps,
                    "reminderEnabled" to appt.reminderEnabled,
                    "completed" to appt.completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                ) + (auth.currentUser?.uid?.let { mapOf("actorUid" to it) } ?: emptyMap())
                docRef.updateData(updateMap).awaitIfOnline()
            }
            Result.success(apptId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "patientProfiles/${patient.id}/appointments")
            Result.failure(e)
        }
    }

    suspend fun deleteAppointment(patientId: String, apptId: String): Result<Unit> {
        val path = "patientProfiles/$patientId/appointments/$apptId"
        return try {
            requireUid()
            db.document(path).delete().awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEmergencyCard(
        patient: PatientProfile,
        card: EmergencyCard,
        existsInDb: Boolean
    ): Result<Unit> {
        return try {
            requireUid()
            val docRef = db.collection("patientProfiles").document(patient.id)
                .collection("emergencyCard").document("primary")
            if (!existsInDb) {
                val createMap = mutableMapOf<String, Any?>(
                    "patientId" to patient.id,
                    "ownerUid" to patient.ownerUid,
                    "contactName" to card.contactName.trim().take(80),
                    "contactPhone" to card.contactPhone.trim().take(40),
                    "contactRelation" to card.contactRelation.trim().take(40).ifBlank { null },
                    "allergies" to card.allergies.trim().take(500),
                    "healthNotes" to card.healthNotes.trim().take(600).ifBlank { null },
                    "importantInfo" to card.importantInfo.trim().take(600).ifBlank { null },
                    "sharedWithUids" to card.sharedWithUids.take(10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.setData(createMap).awaitIfOnline()
            } else {
                val updateMap = mutableMapOf<String, Any?>(
                    "contactName" to card.contactName.trim().take(80),
                    "contactPhone" to card.contactPhone.trim().take(40),
                    "contactRelation" to card.contactRelation.trim().take(40).ifBlank { null },
                    "allergies" to card.allergies.trim().take(500),
                    "healthNotes" to card.healthNotes.trim().take(600).ifBlank { null },
                    "importantInfo" to card.importantInfo.trim().take(600).ifBlank { null },
                    "sharedWithUids" to card.sharedWithUids.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.updateData(updateMap).awaitIfOnline()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "patientProfiles/${patient.id}/emergencyCard/primary")
            Result.failure(e)
        }
    }

    suspend fun createOrAcknowledgeEscalationAlert(
        patient: PatientProfile,
        alertId: String,
        referenceId: String,
        title: String,
        detail: String
    ): Result<Unit> {
        return try {
            requireUid()
            val docRef = db.collection("patientProfiles").document(patient.id)
                .collection("caregiverAlerts").document(alertId)
            val snap = if (isDeviceOnline()) {
                docRef.get().await()
            } else {
                runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            }
            if (snap == null || !snap.exists()) {
                val authUids = patient.authorizedUids.ifEmpty { listOf(patient.ownerUid) }
                docRef.setData(
                    mapOf(
                        "patientId" to patient.id,
                        "patientName" to patient.fullName.take(80),
                        "ownerUid" to patient.ownerUid,
                        "authorizedUids" to authUids,
                        "alertType" to "dose_not_confirmed",
                        "referenceId" to referenceId,
                        "title" to title.take(140),
                        "detail" to detail.take(300),
                        "acknowledged" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitIfOnline()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "patientProfiles/${patient.id}/caregiverAlerts/$alertId")
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(patientId: String, alertId: String): Result<Unit> {
        val path = "patientProfiles/$patientId/caregiverAlerts/$alertId"
        return try {
            requireUid()
            db.document(path).updateData(
                mapOf("acknowledged" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun serializeLots(lots: List<MedicationLot>): List<Map<String, Any>> =
        lots.take(MedicationStockMath.MAX_LOTS).map { lot ->
            mapOf(
                "lotId" to lot.lotId.ifBlank { "lot_${UUID.randomUUID().toString().take(8)}" },
                "quantity" to lot.quantity.coerceIn(0L, 10000L),
                "expiryDate" to lot.expiryDate.trim().take(32),
                "batchNumber" to lot.batchNumber.trim().take(40),
                "addedEpochMs" to lot.addedEpochMs.coerceAtLeast(0L),
                "boxCount" to lot.boxCount.coerceIn(0L, 100L),
                "unitsPerBox" to lot.unitsPerBox.coerceIn(0L, 1000L)
            )
        }

    private fun extractLotsFromSnapshot(
        snap: DocumentSnapshot?,
        fallbackQty: Long,
        fallbackExpiry: String,
        fallbackBatch: String
    ): List<MedicationLot> {
        val raw = snap?.get("lots") as? List<*>
        val parsed = raw?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            MedicationLot(
                lotId = (m["lotId"] as? String).orEmpty(),
                quantity = (m["quantity"] as? Number)?.toLong() ?: 0L,
                expiryDate = (m["expiryDate"] as? String).orEmpty(),
                batchNumber = (m["batchNumber"] as? String).orEmpty(),
                addedEpochMs = (m["addedEpochMs"] as? Number)?.toLong() ?: 0L,
                boxCount = (m["boxCount"] as? Number)?.toLong() ?: 1L,
                unitsPerBox = (m["unitsPerBox"] as? Number)?.toLong() ?: 0L
            )
        }.orEmpty()
        return if (parsed.isNotEmpty()) parsed
        else if (fallbackQty > 0L || fallbackExpiry.isNotBlank() || fallbackBatch.isNotBlank()) {
            listOf(MedicationLot("lot_default", fallbackQty, fallbackExpiry, fallbackBatch, 0L))
        } else emptyList()
    }
}
