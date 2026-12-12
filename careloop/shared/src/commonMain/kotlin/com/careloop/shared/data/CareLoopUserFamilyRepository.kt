package com.careloop.shared.data

import com.careloop.shared.model.CaregiverLink
import com.careloop.shared.model.CaregiverPermissionSet
import com.careloop.shared.model.FamilySpace
import com.careloop.shared.model.Invitation
import com.careloop.shared.model.PatientProfile
import com.careloop.shared.model.UserAccount
import com.careloop.shared.i18n.LanguageRegistry
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.careloop.shared.compat.TimeZone
import com.careloop.shared.compat.UUID

class CareLoopUserFamilyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val inviteRateLimiter = InviteRateLimiter()

    private fun isDeviceOnline(): Boolean =
        CarePlatform.isOnline()

    private suspend fun com.google.android.gms.tasks.Task<*>.awaitIfOnline() {
        if (isDeviceOnline()) await()
    }

    /** Sunucu onayını en fazla 20 sn bekler; yanıt gelmezse kayıt ekranı donmaz. */
    private suspend fun com.google.android.gms.tasks.Task<*>.awaitServer() {
        kotlinx.coroutines.withTimeout(20_000) { await() }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject<UserAccount>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeFamilySpaces(uid: String): Flow<List<FamilySpace>> = flow {
        val path = "familySpaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects<FamilySpace>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePatientProfiles(uid: String): Flow<List<PatientProfile>> = flow {
        val path = "patientProfiles"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects<PatientProfile>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLinksForOwner(uid: String): Flow<List<CaregiverLink>> = flow {
        val path = "caregiverLinks"
        emitAll(
            db.collection(path)
                .whereEqualTo("patientOwnerUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects<CaregiverLink>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLinksAsCaregiver(uid: String): Flow<List<CaregiverLink>> = flow {
        val path = "caregiverLinks"
        emitAll(
            db.collection(path)
                .whereEqualTo("caregiverUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects<CaregiverLink>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSentInvitations(uid: String): Flow<List<Invitation>> = flow {
        val path = "invitations"
        emitAll(
            db.collection(path)
                .whereEqualTo("inviterUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects<Invitation>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun completeOnboarding(
        displayName: String,
        birthDate: String,
        photoUri: String,
        familyName: String,
        uiMode: String,
        localeCode: String,
        followDeviceLocale: Boolean,
        themeMode: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val lang = LanguageRegistry.byCode(localeCode)
            val familyId = "fam_${uid.take(12)}_${UUID.randomUUID().toString().take(6)}"
            val patientId = "pat_${uid.take(12)}_${UUID.randomUUID().toString().take(6)}"

            val familyPayload = mapOf(
                "ownerUid" to uid,
                "name" to familyName.trim().ifBlank { "My Family Space" }.take(80),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("familySpaces").document(familyId).setData(familyPayload).awaitServer()

            val patientPayload = mutableMapOf<String, Any?>(
                "ownerUid" to uid,
                "familySpaceId" to familyId,
                "fullName" to displayName.trim().ifBlank { "Member" }.take(80),
                "birthDate" to birthDate.trim().take(32).ifBlank { null },
                "photoUri" to photoUri.trim().take(500).ifBlank { null },
                "uiMode" to uiMode,
                "caregiverUids" to emptyList<String>(),
                "authorizedUids" to listOf(uid),
                "waterGoalMl" to 2000L,
                "walkGoalMin" to 30L,
                "bpSysMax" to 140L,
                "bpDiaMax" to 90L,
                "glucoseMaxMgDl" to 180L,
                "spo2Min" to 94L,
                "tempMaxC" to 37.8,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            db.collection("patientProfiles").document(patientId).setData(patientPayload).awaitServer()

            val userAccount = UserAccount(
                userId = uid,
                displayName = displayName.trim().ifBlank { auth.currentUser?.displayName ?: "Member" }.take(80),
                email = auth.currentUser?.email.orEmpty(),
                photoUrl = photoUri.trim().ifBlank { auth.currentUser?.photoUrl?.toString().orEmpty() },
                birthDate = birthDate.trim(),
                locale = lang.code,
                followDeviceLocale = followDeviceLocale,
                themeMode = themeMode,
                uiMode = uiMode,
                use24Hour = lang.defaultUse24Hour,
                tempUnit = lang.defaultTempUnit,
                glucoseUnit = lang.defaultGlucoseUnit,
                weightUnit = "kg",
                currencyCode = lang.defaultCurrencyCode,
                timezone = TimeZone.getDefault().id,
                subscriptionTier = "free",
                isPremium = false,
                subscriptionStatus = "free",
                subscriptionPlatform = "none",
                activePatientId = patientId,
                onboardingCompleted = true
            )
            db.collection("users").document(uid).setData(userAccount.toCreateMap()).awaitServer()
            Result.success(patientId)
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Result.failure(IllegalStateException(
                "Sunucu yanıt vermedi (Firestore). İnternet bağlantısını kontrol edin; sorun sürerse Firebase'de Firestore veritabanı ve kuralları kurulu olmalı."
            ))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            val code = generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code?.name
            Result.failure(IllegalStateException("Profil kaydedilemedi" + (code?.let { " ($it)" } ?: "") + ": " + (e.message ?: e::class.simpleName)))
        }
    }

    suspend fun createAdditionalPatientProfile(
        familySpaceId: String,
        fullName: String,
        birthDate: String,
        photoUri: String,
        uiMode: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val patientId = "pat_${uid.take(10)}_${UUID.randomUUID().toString().take(6)}"
        return try {
            val payload = mutableMapOf<String, Any?>(
                "ownerUid" to uid,
                "familySpaceId" to familySpaceId,
                "fullName" to fullName.trim().ifBlank { "Family Member" }.take(80),
                "birthDate" to birthDate.trim().take(32).ifBlank { null },
                "photoUri" to photoUri.trim().take(500).ifBlank { null },
                "uiMode" to uiMode,
                "caregiverUids" to emptyList<String>(),
                "authorizedUids" to listOf(uid),
                "waterGoalMl" to 1800L,
                "walkGoalMin" to 25L,
                "bpSysMax" to 140L,
                "bpDiaMax" to 90L,
                "glucoseMaxMgDl" to 180L,
                "spo2Min" to 94L,
                "tempMaxC" to 37.8,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            db.collection("patientProfiles").document(patientId).setData(payload).await()
            Result.success(patientId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "patientProfiles/$patientId")
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).updateData(payload).awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePatientProfile(patientId: String, updates: Map<String, Any>): Result<Unit> {
        return try {
            requireUid()
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("patientProfiles").document(patientId).updateData(payload).awaitIfOnline()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "patientProfiles/$patientId")
            Result.failure(e)
        }
    }

    suspend fun createInvitation(
        patient: PatientProfile,
        inviterName: String,
        targetEmail: String,
        relationLabel: String,
        permissions: CaregiverPermissionSet
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = generateInviteCode()
        return try {
            val normalizedTarget = targetEmail.trim().lowercase().take(160).ifBlank { null }
            if (normalizedTarget != null && !EMAIL_REGEX.matches(normalizedTarget)) {
                return Result.failure(IllegalArgumentException("Invalid email address format"))
            }
            val expiresAt = timestampOfMillis(System.currentTimeMillis() + INVITE_TTL_MS)
            val payload = mutableMapOf<String, Any?>(
                "inviterUid" to uid,
                "inviterName" to inviterName.trim().ifBlank { "Member" }.take(80),
                "familySpaceId" to patient.familySpaceId,
                "patientId" to patient.id,
                "patientName" to patient.fullName.take(80),
                "inviteType" to "caregiver_to_patient",
                "targetEmail" to normalizedTarget,
                "relationLabel" to relationLabel.trim().take(40).ifBlank { "Caregiver" },
                "status" to "pending",
                "canViewMeds" to permissions.canViewMeds,
                "canEditMeds" to permissions.canEditMeds,
                "canViewDoseLogs" to permissions.canViewDoseLogs,
                "canViewVitals" to permissions.canViewVitals,
                "canViewAppointments" to permissions.canViewAppointments,
                "canViewReports" to permissions.canViewReports,
                "canReceiveAlerts" to permissions.canReceiveAlerts,
                "canViewEmergencyCard" to permissions.canViewEmergencyCard,
                "canConfirmDoses" to permissions.canConfirmDoses,
                "canManageStock" to permissions.canManageStock,
                "canAddVitals" to permissions.canAddVitals,
                "canManageAppointments" to permissions.canManageAppointments,
                "canViewSymptoms" to permissions.canViewSymptoms,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            db.collection("invitations").document(code).setData(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "invitations/$code")
            Result.failure(e)
        }
    }

    suspend fun revokeInvitation(inviteId: String): Result<Unit> {
        val path = "invitations/$inviteId"
        return try {
            requireUid()
            db.collection("invitations").document(inviteId).updateData(
                mapOf(
                    "status" to "revoked",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvitationByCode(
        rawCode: String,
        caregiverName: String,
        caregiverEmail: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val waitSec = inviteRateLimiter.checkAllowed()
        if (waitSec > 0L) {
            return Result.failure(IllegalStateException("Too many invite attempts. Please wait ${waitSec}s."))
        }
        val code = rawCode.trim().uppercase()
        return try {
            if (!code.matches(Regex("^[A-Z0-9_\\-]{8,32}$"))) {
                inviteRateLimiter.recordFailure()
                return Result.failure(IllegalArgumentException("Invalid invite code format"))
            }
            val inviteSnap = db.collection("invitations").document(code).get().await()
            if (!inviteSnap.exists()) {
                inviteRateLimiter.recordFailure()
                return Result.failure(IllegalArgumentException("Invite code not found"))
            }
            val invite = inviteSnap.toObject<Invitation>()
            if (invite == null) {
                inviteRateLimiter.recordFailure()
                return Result.failure(IllegalArgumentException("Invalid invitation"))
            }
            if (invite.status != "pending") {
                inviteRateLimiter.recordFailure()
                return Result.failure(IllegalStateException("Invitation is no longer active"))
            }
            val expMs = invite.expiresAt?.epochMillis
            if (expMs != null && expMs <= System.currentTimeMillis()) {
                inviteRateLimiter.recordFailure()
                return Result.failure(IllegalStateException("Invitation has expired"))
            }
            if (invite.inviterUid == uid) {
                return Result.failure(IllegalArgumentException("Cannot accept your own invitation"))
            }
            val resolvedEmail = (caregiverEmail.ifBlank { auth.currentUser?.email.orEmpty() }).trim()
            if (invite.targetEmail.isNotBlank() &&
                !invite.targetEmail.trim().equals(resolvedEmail, ignoreCase = true)
            ) {
                inviteRateLimiter.recordFailure()
                return Result.failure(SecurityException("This invitation is restricted to another email address"))
            }

            val linkId = "${invite.patientId}_$uid"
            val batch = db.batch()
            batch.updateData(
                db.collection("invitations").document(code),
                mapOf(
                    "status" to "accepted",
                    "acceptedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val linkPayload = mutableMapOf<String, Any?>(
                "patientId" to invite.patientId,
                "patientOwnerUid" to invite.inviterUid,
                "caregiverUid" to uid,
                "caregiverName" to caregiverName.trim().ifBlank { "Family Member" }.take(80),
                "caregiverEmail" to resolvedEmail.take(160).ifBlank { null },
                "patientName" to invite.patientName.take(80),
                "familySpaceId" to invite.familySpaceId,
                "inviteId" to code,
                "relationLabel" to invite.relationLabel.ifBlank { "Caregiver" }.take(40),
                "status" to "active",
                "canViewMeds" to invite.canViewMeds,
                "canEditMeds" to invite.canEditMeds,
                "canViewDoseLogs" to invite.canViewDoseLogs,
                "canViewVitals" to invite.canViewVitals,
                "canViewAppointments" to invite.canViewAppointments,
                "canViewReports" to invite.canViewReports,
                "canReceiveAlerts" to invite.canReceiveAlerts,
                "canViewEmergencyCard" to invite.canViewEmergencyCard,
                // Eski davetlerde ayrıntılı yetki yoksa bağlantıya yazılmaz (geriye dönük türetme)
                *listOfNotNull(invite.canConfirmDoses?.let { "canConfirmDoses" to it }).toTypedArray(),
                *listOfNotNull(invite.canManageStock?.let { "canManageStock" to it }).toTypedArray(),
                *listOfNotNull(invite.canAddVitals?.let { "canAddVitals" to it }).toTypedArray(),
                *listOfNotNull(invite.canManageAppointments?.let { "canManageAppointments" to it }).toTypedArray(),
                *listOfNotNull(invite.canViewSymptoms?.let { "canViewSymptoms" to it }).toTypedArray(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            batch.setData(db.collection("caregiverLinks").document(linkId), linkPayload)
            batch.updateData(
                db.collection("patientProfiles").document(invite.patientId),
                mapOf(
                    "caregiverUids" to FieldValue.arrayUnion(uid),
                    "authorizedUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.updateData(
                db.collection("familySpaces").document(invite.familySpaceId),
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "lastInviteId" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            inviteRateLimiter.recordSuccess()
            Result.success(invite.patientName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            inviteRateLimiter.recordFailure()
            handleFirestoreError(e, OperationType.WRITE, "invitations/$code")
            Result.failure(e)
        }
    }

    suspend fun syncSubcollectionAuthorizedUidsForOwner(patient: PatientProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (patient.ownerUid != uid) return Result.success(Unit)
        val expected = patient.authorizedUids
        val subcollections = listOf(
            "medications",
            "doseLogs",
            "stockHistory",
            "vitalMeasurements",
            "appointments",
            "symptomLogs",
            "routineLogs",
            "caregiverAlerts"
        )
        return try {
            val pendingUpdates = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            for (sub in subcollections) {
                val snap = db.collection("patientProfiles")
                    .document(patient.id)
                    .collection(sub)
                    .whereArrayContains("authorizedUids", uid)
                    .get()
                    .await()
                for (doc in snap.documents) {
                    val currentList = (doc.get("authorizedUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    if (currentList.toSet() != expected.toSet()) {
                        val updateMap = if (sub == "stockHistory" || sub == "vitalMeasurements") {
                            mapOf("authorizedUids" to expected)
                        } else {
                            mapOf("authorizedUids" to expected, "updatedAt" to FieldValue.serverTimestamp())
                        }
                        pendingUpdates.add(doc.reference to updateMap)
                    }
                }
            }
            pendingUpdates.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.updateData(ref, map) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "patientProfiles/${patient.id}/authorizedUidsSync")
            Result.failure(e)
        }
    }

    suspend fun updateCaregiverPermissions(
        linkId: String,
        permissions: CaregiverPermissionSet
    ): Result<Unit> {
        return try {
            requireUid()
            db.collection("caregiverLinks").document(linkId).updateData(
                mapOf(
                    "canViewMeds" to permissions.canViewMeds,
                    "canEditMeds" to permissions.canEditMeds,
                    "canViewDoseLogs" to permissions.canViewDoseLogs,
                    "canViewVitals" to permissions.canViewVitals,
                    "canViewAppointments" to permissions.canViewAppointments,
                    "canViewReports" to permissions.canViewReports,
                    "canReceiveAlerts" to permissions.canReceiveAlerts,
                    "canViewEmergencyCard" to permissions.canViewEmergencyCard,
                    "canConfirmDoses" to permissions.canConfirmDoses,
                    "canManageStock" to permissions.canManageStock,
                    "canAddVitals" to permissions.canAddVitals,
                    "canManageAppointments" to permissions.canManageAppointments,
                    "canViewSymptoms" to permissions.canViewSymptoms,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverLinks/$linkId")
            Result.failure(e)
        }
    }

    suspend fun revokeCaregiverAccess(link: CaregiverLink, patient: PatientProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            batch.updateData(
                db.collection("caregiverLinks").document(link.id),
                mapOf("status" to "revoked", "updatedAt" to FieldValue.serverTimestamp())
            )
            if (patient.ownerUid == uid) {
                batch.updateData(
                    db.collection("patientProfiles").document(patient.id),
                    mapOf(
                        "caregiverUids" to FieldValue.arrayRemove(link.caregiverUid),
                        "authorizedUids" to FieldValue.arrayRemove(link.caregiverUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            if (patient.ownerUid == uid) {
                val updatedPatient = patient.copy(
                    caregiverUids = patient.caregiverUids - link.caregiverUid,
                    authorizedUids = patient.authorizedUids - link.caregiverUid
                )
                val syncResult = syncSubcollectionAuthorizedUidsForOwner(updatedPatient)
                if (syncResult.isFailure) {
                    return syncResult
                }
                val cardRef = db.collection("patientProfiles").document(patient.id)
                    .collection("emergencyCard").document("primary")
                val cardSnap = cardRef.get().await()
                if (cardSnap.exists()) {
                    cardRef.updateData(
                        mapOf(
                            "sharedWithUids" to FieldValue.arrayRemove(link.caregiverUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverLinks/${link.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            // 1. Delete owned patient subcollections BEFORE deleting the parent patientProfiles doc
            val ownPatients = db.collection("patientProfiles")
                .whereArrayContains("authorizedUids", uid)
                .get()
                .await()

            val subcollectionNames = listOf(
                "medications",
                "doseLogs",
                "stockHistory",
                "vitalMeasurements",
                "appointments",
                "symptomLogs",
                "routineLogs",
                "emergencyCard",
                "caregiverAlerts"
            )
            val prePatientDeleteRefs = mutableListOf<DocumentReference>()
            val ownedPatientRefs = mutableListOf<DocumentReference>()

            for (patDoc in ownPatients.documents) {
                if (patDoc.getString("ownerUid") == uid) {
                    for (sub in subcollectionNames) {
                        val subQuery = if (sub == "emergencyCard") {
                            patDoc.reference.collection(sub)
                        } else {
                            patDoc.reference.collection(sub).whereArrayContains("authorizedUids", uid)
                        }
                        val subSnap = subQuery.get().await()
                        subSnap.documents.forEach { d ->
                            if (sub == "medications") {
                                CarePlatform.cancelMedicationReminders(d.id)
                            } else if (sub == "appointments") {
                                CarePlatform.cancelAppointmentReminders(d.id)
                            }
                            prePatientDeleteRefs.add(d.reference)
                        }
                    }
                    ownedPatientRefs.add(patDoc.reference)
                }
            }

            prePatientDeleteRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            ownedPatientRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            // 3. Delete owned caregiverLinks and revoke links where uid is caregiver
            val ownerLinks = db.collection("caregiverLinks")
                .whereEqualTo("patientOwnerUid", uid)
                .get()
                .await()
            ownerLinks.documents.map { it.reference }.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            val caregiverLinks = db.collection("caregiverLinks")
                .whereEqualTo("caregiverUid", uid)
                .get()
                .await()
            caregiverLinks.documents
                .filter { it.getString("status") != "revoked" }
                .chunked(400)
                .forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        batch.updateData(
                            doc.reference,
                            mapOf("status" to "revoked", "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    batch.commit().await()
                }

            // 4. Delete sent invitations & owned family spaces
            val sentInvites = db.collection("invitations")
                .whereEqualTo("inviterUid", uid)
                .get()
                .await()
            sentInvites.documents.map { it.reference }.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            val spaces = db.collection("familySpaces")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            spaces.documents
                .filter { it.getString("ownerUid") == uid }
                .map { it.reference }
                .chunked(400)
                .forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }

            // 5. Delete FCM tokens & user account document
            val tokenDocs = db.collection("users").document(uid)
                .collection("fcmTokens")
                .get()
                .await()
            tokenDocs.documents.map { it.reference }.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            db.collection("users").document(uid).delete().await()

            // 6. Clear device-local caches
            run {
                CarePlatform.clearLocalCaches()
            }

            // 7. Record server-side deletion audit/request before Auth deletion so Cloud Function verifies & finishes cleanly
            val delReqRef = db.collection("deletionRequests").document(uid)
            val delReqSnap = delReqRef.get().await()
            if (!delReqSnap.exists()) {
                delReqRef.setData(
                    mapOf(
                        "userId" to uid,
                        "status" to "requested",
                        "requestedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 8. Delete Firebase Auth account if session is recent; otherwise Cloud Function / sign-out completes cleanly
            try {
                auth.currentUser?.delete()?.await()
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                // Firestore wipe & deletionRequests/{uid} already completed; caller will sign out cleanly
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            append("CL")
            repeat(10) {
                append(chars[secureRandomInt(chars.length)])
            }
        }
    }

    companion object {
        private const val INVITE_TTL_MS = 48L * 3600_000L
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
