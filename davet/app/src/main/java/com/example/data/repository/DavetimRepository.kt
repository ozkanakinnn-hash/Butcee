package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AiPersonalizationProfile
import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.SubscriptionPackage
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.model.VoiceMemory
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

interface DavetimDataGateway {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureUserProfile(displayName: String?, email: String?): Result<Unit>
    suspend fun updatePrivacyPreferences(
        kvkkAiConsent: Boolean,
        dataRetentionDays: Long,
        selectedPlan: String? = null
    ): Result<Unit>
    fun observeAiPersonalizationProfile(userId: String): Flow<AiPersonalizationProfile?>
    suspend fun saveAiPersonalizationProfile(
        enabled: Boolean,
        preferredStyleTone: String,
        preferredBudgetTier: String,
        guestCommunicationTone: String,
        customPreferenceNote: String
    ): Result<Unit>
    suspend fun deleteAiPersonalizationProfile(): Result<Unit>
    fun observePackages(): Flow<List<SubscriptionPackage>>
    fun observeEvents(userId: String): Flow<List<DavetimEvent>>
    suspend fun createEvent(
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String = "editorial",
        textPlacement: String = "center",
        eventProgram: String? = null,
        seedDefaultTasks: Boolean = true
    ): Result<String>
    suspend fun updateInvitationDesign(
        eventId: String,
        title: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String = "editorial",
        textPlacement: String = "center",
        eventProgram: String? = null
    ): Result<Unit>
    suspend fun toggleAlbumAccess(eventId: String, albumOpen: Boolean): Result<Unit>
    suspend fun deleteEventCascade(eventId: String): Result<Unit>
    suspend fun deleteAllUserData(): Result<Unit>

    fun observeGuests(userId: String, eventId: String): Flow<List<Guest>>
    suspend fun addGuest(
        eventId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit>
    suspend fun updateGuest(
        eventId: String,
        guestId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit>
    suspend fun updateGuestRsvp(eventId: String, guestId: String, rsvpStatus: RsvpStatus): Result<Unit>
    suspend fun deleteGuest(eventId: String, guestId: String): Result<Unit>

    fun observeTasks(userId: String, eventId: String): Flow<List<PrepTask>>
    suspend fun addTask(
        eventId: String,
        title: String,
        category: String,
        dueDateLabel: String?,
        description: String? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        status: TaskStatus = TaskStatus.PENDING,
        dueDateMillis: Long = 0L,
        estimatedCostTl: Long = 0L
    ): Result<Unit>
    suspend fun updateTask(
        eventId: String,
        taskId: String,
        title: String,
        description: String?,
        category: String,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateLabel: String?,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ): Result<Unit>
    suspend fun updateTaskStatus(eventId: String, taskId: String, status: TaskStatus): Result<Unit>
    suspend fun toggleTaskCompleted(eventId: String, taskId: String, completed: Boolean): Result<Unit>
    suspend fun deleteTask(eventId: String, taskId: String): Result<Unit>

    fun observeBudgetConfig(userId: String, eventId: String): Flow<BudgetConfig?>
    suspend fun upsertBudgetConfig(
        eventId: String,
        totalBudgetTl: Long,
        warningThresholdPercent: Long,
        notes: String?
    ): Result<Unit>

    fun observeExpenses(userId: String, eventId: String): Flow<List<ExpenseItem>>
    suspend fun addExpense(
        eventId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ): Result<Unit>
    suspend fun updateExpense(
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
    ): Result<Unit>
    suspend fun toggleExpensePaymentStatus(
        eventId: String,
        expenseId: String,
        paymentStatus: ExpensePaymentStatus,
        paidAmountTl: Long
    ): Result<Unit>
    suspend fun deleteExpense(eventId: String, expenseId: String): Result<Unit>

    fun observeMemories(userId: String, eventId: String): Flow<List<MemoryItem>>
    suspend fun addMemory(
        eventId: String,
        guestName: String?,
        guestMessage: String?,
        mediaType: String,
        localFileUri: String,
        fileName: String,
        fileSizeBytes: Long,
        sha256Hash: String?
    ): Result<String>
    suspend fun updateMemoryAiTags(
        eventId: String,
        memoryId: String,
        aiCategory: String,
        blurryFlag: Boolean,
        bestShotFlag: Boolean,
        aiSummary: String?
    ): Result<Unit>
    suspend fun toggleMemoryApproval(
        eventId: String,
        memoryId: String,
        approved: Boolean
    ): Result<Unit>
    suspend fun deleteMemory(eventId: String, memoryId: String): Result<Unit>

    fun observeVoiceNotes(userId: String, eventId: String): Flow<List<VoiceMemory>>
    suspend fun addVoiceNote(
        eventId: String,
        guestName: String,
        noteText: String?,
        localAudioPath: String,
        durationSeconds: Long
    ): Result<Unit>
    suspend fun deleteVoiceNote(eventId: String, noteId: String): Result<Unit>
}

class DavetimRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : DavetimDataGateway {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Devam etmek için Google hesabınızla giriş yapmalısınız.")
    }

    private fun generateShareToken(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val random = SecureRandom()
        return "dvt_" + (1..16).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.cleanMap(): Map<String, Any> =
        filterValues { it != null } as Map<String, Any>

    // --- USER PROFILE & KVKK ---

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Yetkisiz profil erişimi." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfile(displayName: String?, email: String?): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = (displayName?.trim()?.takeIf { it.isNotBlank() } ?: "Organizatör").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
                    "selectedPlan" to "starter",
                    "kvkkAiConsent" to false,
                    "dataRetentionDays" to 365L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).cleanMap()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePrivacyPreferences(
        kvkkAiConsent: Boolean,
        dataRetentionDays: Long,
        selectedPlan: String?
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "kvkkAiConsent" to kvkkAiConsent,
                "dataRetentionDays" to dataRetentionDays.coerceIn(30L, 3650L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (selectedPlan != null && selectedPlan in listOf("starter", "premium", "enterprise")) {
                updates["selectedPlan"] = selectedPlan
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AI PERSONALIZATION PROFILE ---

    override fun observeAiPersonalizationProfile(userId: String): Flow<AiPersonalizationProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Yetkisiz AI profil erişimi." }
        val path = "users/$uid/preferences/$AI_PROFILE_DOC_ID"
        emitAll(
            db.collection("users").document(uid)
                .collection("preferences").document(AI_PROFILE_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        AiPersonalizationProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override suspend fun saveAiPersonalizationProfile(
        enabled: Boolean,
        preferredStyleTone: String,
        preferredBudgetTier: String,
        guestCommunicationTone: String,
        customPreferenceNote: String
    ): Result<Unit> {
        var path = "users/preferences/$AI_PROFILE_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("preferences").document(AI_PROFILE_DOC_ID)
            path = docRef.path

            val safeStyle = preferredStyleTone.trim().ifEmpty { "Romantik & Editoryal" }.take(80)
            val safeBudgetTier = preferredBudgetTier.trim().let {
                if (it in listOf("Ekonomik", "Dengeli", "Premium")) it else "Dengeli"
            }
            val safeCommTone = guestCommunicationTone.trim().ifEmpty { "Samimi ve zarif" }.take(80)
            val safeNote = customPreferenceNote.trim().take(300)

            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "enabled" to enabled,
                        "preferredStyleTone" to safeStyle,
                        "preferredBudgetTier" to safeBudgetTier,
                        "guestCommunicationTone" to safeCommTone,
                        "customPreferenceNote" to safeNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "enabled" to enabled,
                        "preferredStyleTone" to safeStyle,
                        "preferredBudgetTier" to safeBudgetTier,
                        "guestCommunicationTone" to safeCommTone,
                        "customPreferenceNote" to safeNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAiPersonalizationProfile(): Result<Unit> {
        var path = "users/preferences/$AI_PROFILE_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("preferences").document(AI_PROFILE_DOC_ID)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val AI_PROFILE_DOC_ID = "aiProfile"
    }

    // --- PACKAGES (DATABASE-MANAGED PRICING) ---

    override fun observePackages(): Flow<List<SubscriptionPackage>> = flow {
        requireUserId()
        val path = "packages"
        emitAll(
            db.collection("packages")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(SubscriptionPackage::class.java)
                    list.ifEmpty { DavetimCatalog.defaultPackages }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, auth.currentUser?.uid ?: "")
                    emit(DavetimCatalog.defaultPackages)
                }
        )
    }

    // --- EVENTS ---

    override fun observeEvents(userId: String): Flow<List<DavetimEvent>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Yetkisiz organizasyon erişimi." }
        val path = "users/$uid/events"
        emitAll(
            db.collection("users").document(uid).collection("events")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DavetimEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun createEvent(
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        textPlacement: String,
        eventProgram: String?,
        seedDefaultTasks: Boolean
    ): Result<String> {
        var path = "users/events"
        return try {
            val uid = requireUserId()
            val eventRef = db.collection("users").document(uid).collection("events").document()
            path = eventRef.path

            val cleanTitle = title.trim().take(100)
            val cleanHosts = hostNames.trim().take(120)
            val cleanVenue = venueName.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Organizasyon başlığı boş bırakılamaz." }
            require(cleanHosts.isNotEmpty()) { "Organizasyon sahibi isimleri zorunludur." }
            require(cleanVenue.isNotEmpty()) { "Mekân adı zorunludur." }

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "eventType" to eventType.trim().ifEmpty { "Düğün" }.take(40),
                "hostNames" to cleanHosts,
                "eventDate" to eventDate.trim().ifEmpty { "Yakında" }.take(40),
                "eventDateMillis" to eventDateMillis.coerceAtLeast(0L),
                "startTime" to startTime.trim().ifEmpty { "19:00" }.take(20),
                "venueName" to cleanVenue,
                "address" to address?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "mapsUrl" to mapsUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "invitationMessage" to invitationMessage?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "contactInfo" to contactInfo?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
                "rsvpDeadline" to rsvpDeadline?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                "templateCategory" to templateCategory.trim().ifEmpty { "Çiçekli" }.take(50),
                "accentColorHex" to accentColorHex.trim().ifEmpty { "#C4964C" }.take(20),
                "coverImageUri" to coverImageUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "fontStyleKey" to fontStyleKey.trim().ifEmpty { "editorial" }.take(40),
                "textPlacement" to textPlacement.trim().ifEmpty { "center" }.take(20),
                "eventProgram" to eventProgram?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                "shareToken" to generateShareToken(),
                "albumOpen" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()

            eventRef.set(payload).await()

            if (seedDefaultTasks) {
                val batch = db.batch()
                DavetimCatalog.defaultPrepTasksForCategory(eventType).forEach { (taskTitle, category) ->
                    val taskRef = eventRef.collection("tasks").document()
                    batch.set(
                        taskRef,
                        mapOf(
                            "userId" to uid,
                            "eventId" to eventRef.id,
                            "title" to taskTitle,
                            "category" to category,
                            "completed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            Result.success(eventRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateInvitationDesign(
        eventId: String,
        title: String,
        hostNames: String,
        eventDate: String,
        eventDateMillis: Long,
        startTime: String,
        venueName: String,
        address: String?,
        mapsUrl: String?,
        invitationMessage: String?,
        contactInfo: String?,
        rsvpDeadline: String?,
        templateCategory: String,
        accentColorHex: String,
        coverImageUri: String?,
        fontStyleKey: String,
        textPlacement: String,
        eventProgram: String?
    ): Result<Unit> {
        var path = "users/events/$eventId"
        return try {
            val uid = requireUserId()
            require(eventId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("events").document(eventId)
            path = docRef.path

            val cleanTitle = title.trim().ifEmpty { hostNames.trim().ifEmpty { "Organizasyon" } }.take(100)
            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "hostNames" to hostNames.trim().ifEmpty { "Davet Sahibi" }.take(120),
                "eventDate" to eventDate.trim().ifEmpty { "Yakında" }.take(40),
                "eventDateMillis" to eventDateMillis.coerceAtLeast(0L),
                "startTime" to startTime.trim().ifEmpty { "19:00" }.take(20),
                "venueName" to venueName.trim().ifEmpty { "Davet Alanı" }.take(120),
                "address" to (address?.trim()?.take(300)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "mapsUrl" to (mapsUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "invitationMessage" to (invitationMessage?.trim()?.take(1000)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "contactInfo" to (contactInfo?.trim()?.take(120)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "rsvpDeadline" to (rsvpDeadline?.trim()?.take(60)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "templateCategory" to templateCategory.trim().ifEmpty { "Çiçekli" }.take(50),
                "accentColorHex" to accentColorHex.trim().ifEmpty { "#C4964C" }.take(20),
                "coverImageUri" to (coverImageUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "fontStyleKey" to fontStyleKey.trim().ifEmpty { "editorial" }.take(40),
                "textPlacement" to textPlacement.trim().ifEmpty { "center" }.take(20),
                "eventProgram" to (eventProgram?.trim()?.take(600)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleAlbumAccess(eventId: String, albumOpen: Boolean): Result<Unit> {
        var path = "users/events/$eventId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("events").document(eventId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "albumOpen" to albumOpen,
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

    override suspend fun deleteEventCascade(eventId: String): Result<Unit> {
        var path = "users/events/$eventId"
        return try {
            val uid = requireUserId()
            val eventRef = db.collection("users").document(uid).collection("events").document(eventId)
            path = eventRef.path
            for (sub in listOf("guests", "tasks", "budgets", "expenses", "memories", "voiceNotes")) {
                val docs = eventRef.collection(sub).get().await()
                if (!docs.isEmpty) {
                    val batch = db.batch()
                    docs.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            eventRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val events = userRef.collection("events").get().await()
            for (eventDoc in events.documents) {
                deleteEventCascade(eventDoc.id).getOrThrow()
            }
            val prefs = userRef.collection("preferences").get().await()
            if (!prefs.isEmpty) {
                val batch = db.batch()
                prefs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- GUESTS ---

    override fun observeGuests(userId: String, eventId: String): Flow<List<Guest>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/guests"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("guests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Guest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun addGuest(
        eventId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit> {
        var path = "users/events/$eventId/guests"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Misafir adı boş bırakılamaz." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("guests").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventId" to eventId,
                "fullName" to cleanName,
                "phone" to phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                "rsvpStatus" to rsvpStatus.name,
                "partySize" to partySize.coerceIn(1L, 20L),
                "groupTag" to groupTag?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "tableNumber" to tableNumber?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                "note" to note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateGuest(
        eventId: String,
        guestId: String,
        fullName: String,
        phone: String?,
        rsvpStatus: RsvpStatus,
        partySize: Long,
        groupTag: String?,
        tableNumber: String?,
        note: String?
    ): Result<Unit> {
        var path = "users/events/$eventId/guests/$guestId"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Misafir adı boş bırakılamaz." }
            require(guestId.isNotBlank()) { "Geçersiz misafir kimliği." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("guests").document(guestId)
            path = docRef.path
            val updates = mapOf<String, Any>(
                "fullName" to cleanName,
                "rsvpStatus" to rsvpStatus.name,
                "partySize" to partySize.coerceIn(1L, 20L),
                "phone" to (phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "groupTag" to (groupTag?.trim()?.take(40)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "tableNumber" to (tableNumber?.trim()?.take(20)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "note" to (note?.trim()?.take(300)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateGuestRsvp(
        eventId: String,
        guestId: String,
        rsvpStatus: RsvpStatus
    ): Result<Unit> {
        var path = "users/events/$eventId/guests/$guestId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("guests").document(guestId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "rsvpStatus" to rsvpStatus.name,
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

    override suspend fun deleteGuest(eventId: String, guestId: String): Result<Unit> {
        var path = "users/events/$eventId/guests/$guestId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("guests").document(guestId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PREP TASKS ---

    override fun observeTasks(userId: String, eventId: String): Flow<List<PrepTask>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/tasks"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PrepTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.completed }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun addTask(
        eventId: String,
        title: String,
        category: String,
        dueDateLabel: String?,
        description: String?,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ): Result<Unit> {
        var path = "users/events/$eventId/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Görev başlığı boş olamaz." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("tasks").document()
            path = docRef.path
            val isCompleted = status == TaskStatus.COMPLETED
            val payload = mapOf(
                "userId" to uid,
                "eventId" to eventId,
                "title" to cleanTitle,
                "description" to description?.trim()?.take(400)?.takeIf { it.isNotEmpty() },
                "category" to category.trim().ifEmpty { "Genel" }.take(40),
                "priority" to priority.name,
                "status" to status.name,
                "completed" to isCompleted,
                "dueDateLabel" to dueDateLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "dueDateMillis" to dueDateMillis.coerceAtLeast(0L),
                "estimatedCostTl" to estimatedCostTl.coerceIn(0L, 100_000_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTask(
        eventId: String,
        taskId: String,
        title: String,
        description: String?,
        category: String,
        priority: TaskPriority,
        status: TaskStatus,
        dueDateLabel: String?,
        dueDateMillis: Long,
        estimatedCostTl: Long
    ): Result<Unit> {
        var path = "users/events/$eventId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Görev başlığı boş olamaz." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("tasks").document(taskId)
            path = docRef.path
            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "description" to (description?.trim()?.take(400)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "category" to category.trim().ifEmpty { "Genel" }.take(40),
                "priority" to priority.name,
                "status" to status.name,
                "completed" to (status == TaskStatus.COMPLETED),
                "dueDateLabel" to (dueDateLabel?.trim()?.take(40)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "dueDateMillis" to dueDateMillis.coerceAtLeast(0L),
                "estimatedCostTl" to estimatedCostTl.coerceIn(0L, 100_000_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTaskStatus(
        eventId: String,
        taskId: String,
        status: TaskStatus
    ): Result<Unit> {
        var path = "users/events/$eventId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("tasks").document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "completed" to (status == TaskStatus.COMPLETED),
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

    override suspend fun toggleTaskCompleted(
        eventId: String,
        taskId: String,
        completed: Boolean
    ): Result<Unit> {
        var path = "users/events/$eventId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("tasks").document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "status" to if (completed) TaskStatus.COMPLETED.name else TaskStatus.PENDING.name,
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

    override suspend fun deleteTask(eventId: String, taskId: String): Result<Unit> {
        var path = "users/events/$eventId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("tasks").document(taskId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BUDGET & EXPENSES ---

    override fun observeBudgetConfig(userId: String, eventId: String): Flow<BudgetConfig?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/budgets/summary"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("budgets").document("summary")
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        BudgetConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override suspend fun upsertBudgetConfig(
        eventId: String,
        totalBudgetTl: Long,
        warningThresholdPercent: Long,
        notes: String?
    ): Result<Unit> {
        var path = "users/events/$eventId/budgets/summary"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("budgets").document("summary")
            path = docRef.path
            val safeBudget = totalBudgetTl.coerceIn(0L, 1_000_000_000L)
            val safeThreshold = warningThresholdPercent.coerceIn(10L, 100L)
            val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mapOf<String, Any>(
                    "totalBudgetTl" to safeBudget,
                    "warningThresholdPercent" to safeThreshold,
                    "notes" to (cleanNotes ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "eventId" to eventId,
                    "totalBudgetTl" to safeBudget,
                    "warningThresholdPercent" to safeThreshold,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).cleanMap()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override fun observeExpenses(userId: String, eventId: String): Flow<List<ExpenseItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/expenses"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("expenses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ExpenseItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun addExpense(
        eventId: String,
        title: String,
        category: BudgetCategory,
        plannedAmountTl: Long,
        actualAmountTl: Long,
        paidAmountTl: Long,
        paymentStatus: ExpensePaymentStatus,
        vendorName: String?,
        note: String?
    ): Result<Unit> {
        var path = "users/events/$eventId/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Harcama kalemi adı boş olamaz." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("expenses").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventId" to eventId,
                "title" to cleanTitle,
                "category" to category.name,
                "plannedAmountTl" to plannedAmountTl.coerceIn(0L, 500_000_000L),
                "actualAmountTl" to actualAmountTl.coerceIn(0L, 500_000_000L),
                "paidAmountTl" to paidAmountTl.coerceIn(0L, 500_000_000L),
                "paymentStatus" to paymentStatus.name,
                "vendorName" to vendorName?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
                "note" to note?.trim()?.take(400)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateExpense(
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
    ): Result<Unit> {
        var path = "users/events/$eventId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Harcama kalemi adı boş olamaz." }
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("expenses").document(expenseId)
            path = docRef.path
            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.name,
                "plannedAmountTl" to plannedAmountTl.coerceIn(0L, 500_000_000L),
                "actualAmountTl" to actualAmountTl.coerceIn(0L, 500_000_000L),
                "paidAmountTl" to paidAmountTl.coerceIn(0L, 500_000_000L),
                "paymentStatus" to paymentStatus.name,
                "vendorName" to (vendorName?.trim()?.take(120)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "note" to (note?.trim()?.take(400)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleExpensePaymentStatus(
        eventId: String,
        expenseId: String,
        paymentStatus: ExpensePaymentStatus,
        paidAmountTl: Long
    ): Result<Unit> {
        var path = "users/events/$eventId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("expenses").document(expenseId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "paymentStatus" to paymentStatus.name,
                    "paidAmountTl" to paidAmountTl.coerceIn(0L, 500_000_000L),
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

    override suspend fun deleteExpense(eventId: String, expenseId: String): Result<Unit> {
        var path = "users/events/$eventId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("expenses").document(expenseId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MEMORIES (PHOTOS & VIDEOS) ---

    override fun observeMemories(userId: String, eventId: String): Flow<List<MemoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/memories"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("memories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun addMemory(
        eventId: String,
        guestName: String?,
        guestMessage: String?,
        mediaType: String,
        localFileUri: String,
        fileName: String,
        fileSizeBytes: Long,
        sha256Hash: String?
    ): Result<String> {
        var path = "users/events/$eventId/memories"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("memories").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventId" to eventId,
                "guestName" to guestName?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "guestMessage" to guestMessage?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "mediaType" to if (mediaType == "VIDEO") "VIDEO" else "PHOTO",
                "localFileUri" to localFileUri.take(500),
                "fileName" to fileName.take(150),
                "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 104_857_600L),
                "sha256Hash" to sha256Hash?.take(128)?.takeIf { it.isNotEmpty() },
                "aiCategory" to "Genel",
                "blurryFlag" to false,
                "bestShotFlag" to false,
                "organizerApproved" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMemoryAiTags(
        eventId: String,
        memoryId: String,
        aiCategory: String,
        blurryFlag: Boolean,
        bestShotFlag: Boolean,
        aiSummary: String?
    ): Result<Unit> {
        var path = "users/events/$eventId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("memories").document(memoryId)
            path = docRef.path
            val updates = mapOf(
                "aiCategory" to aiCategory.trim().ifEmpty { "Genel" }.take(40),
                "blurryFlag" to blurryFlag,
                "bestShotFlag" to bestShotFlag,
                "aiSummary" to aiSummary?.trim()?.take(250)?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleMemoryApproval(
        eventId: String,
        memoryId: String,
        approved: Boolean
    ): Result<Unit> {
        var path = "users/events/$eventId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("memories").document(memoryId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "organizerApproved" to approved,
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

    override suspend fun deleteMemory(eventId: String, memoryId: String): Result<Unit> {
        var path = "users/events/$eventId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("memories").document(memoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VOICE NOTES ---

    override fun observeVoiceNotes(userId: String, eventId: String): Flow<List<VoiceMemory>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/events/$eventId/voiceNotes"
        emitAll(
            db.collection("users").document(uid).collection("events").document(eventId)
                .collection("voiceNotes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VoiceMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun addVoiceNote(
        eventId: String,
        guestName: String,
        noteText: String?,
        localAudioPath: String,
        durationSeconds: Long
    ): Result<Unit> {
        var path = "users/events/$eventId/voiceNotes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("voiceNotes").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventId" to eventId,
                "guestName" to guestName.trim().ifEmpty { "Misafir" }.take(80),
                "noteText" to noteText?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "localAudioPath" to localAudioPath.take(500),
                "durationSeconds" to durationSeconds.coerceIn(0L, 600L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).cleanMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteVoiceNote(eventId: String, noteId: String): Result<Unit> {
        var path = "users/events/$eventId/voiceNotes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("events").document(eventId)
                .collection("voiceNotes").document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
