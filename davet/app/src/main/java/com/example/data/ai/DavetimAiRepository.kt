package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiPersonalizationProfile
import com.example.data.model.BudgetCategory
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.util.BudgetSummaryMetrics
import com.example.util.DavetimPreferences
import com.example.util.Mp4MemoryVideoGenerator
import com.example.util.QrAndMediaUtils
import com.example.util.Stage2InsightsAnalyzer
import com.example.util.VideoThemeStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.LatLng
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.ToolConfig
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.retrievalConfig
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "DavetimAiRepo"
private const val AI_TIMEOUT_MS = 60_000L

enum class AiChatModelOption(
    val modelId: String,
    val label: String,
    val badge: String,
    val description: String,
    val requiresBlaze: Boolean
) {
    BALANCED(
        modelId = "gemini-3.8-flash",
        label = "Dengeli",
        badge = "gemini-3.8-flash",
        description = "Günlük planlama, davet metni ve genel organizasyon sohbeti için varsayılan model.",
        requiresBlaze = false
    ),
    FAST(
        modelId = "gemini-3.5-flash-lite",
        label = "Hızlı",
        badge = "gemini-3.5-flash-lite",
        description = "Kısa yanıtlar, hızlı kontrol listeleri ve düşük gecikmeli sohbet.",
        requiresBlaze = false
    ),
    DEEP_REASONING(
        modelId = "gemini-4-argon",
        label = "Derin Düşünme",
        badge = "gemini-4-argon",
        description = "Karmaşık bütçe, akış planı ve çok aşamalı organizasyon stratejileri (Blaze).",
        requiresBlaze = true
    )
}

enum class AiAssistantRole(
    val title: String,
    val subtitle: String,
    val systemDirective: String
) {
    PLANNER(
        title = "Organizasyon Planlayıcı",
        subtitle = "Zaman çizelgesi, görev dağılımı ve akış",
        systemDirective = "Sen DAVETİM uygulamasının kıdemli organizasyon planlayıcısısın. " +
            "Düğün, nişan, kına ve özel davetlerde zaman çizelgesi, görev önceliklendirme, LCV takibi ve gün içi akış konularında " +
            "net, uygulanabilir, aksiyon odaklı Türkçe tavsiyeler ver."
    ),
    COPYWRITER(
        title = "Davetiye & Protokol Editörü",
        subtitle = "Üslup, davet metni ve misafir iletişimi",
        systemDirective = "Sen DAVETİM uygulamasının zarif Türkçe davetiye editörü ve protokol danışmanısın. " +
            "Yazım hatasız, samimi ve seçkin davet metinleri, WhatsApp hatırlatma mesajları ve masa düzeni protokol önerileri hazırla."
    ),
    VENUE_BUDGET(
        title = "Mekân & Bütçe Danışmanı",
        subtitle = "Mekân arama, ulaşım ve maliyet dengesi",
        systemDirective = "Sen DAVETİM uygulamasının mekân ve bütçe danışmanısın. " +
            "Misafir kapasitesi, mevsim koşulları, ulaşım kolaylığı ve bütçe optimizasyonu açısından pratik Türkçe öneriler sun. " +
            "Google Maps aracı etkinse mekânları gerçek harita verilerine dayandır."
    )
}

enum class AiImageAspectOption(
    val label: String,
    val aspectRatio: AspectRatio
) {
    SQUARE("1:1 Kare", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9 Yatay", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT_3_4("3:4 Davetiye", AspectRatio.PORTRAIT_3x4),
    STORY_9_16("9:16 Hikâye", AspectRatio.PORTRAIT_9x16)
}

enum class AiProposalStatus {
    PENDING,
    CONFIRMED,
    DISMISSED
}

sealed class AiActionProposal {
    abstract val id: String
    abstract val eventId: String
    abstract val summaryTitle: String
    abstract val summaryDetail: String
    abstract val status: AiProposalStatus

    abstract fun withStatus(newStatus: AiProposalStatus): AiActionProposal

    data class AddPrepTaskProposal(
        override val id: String = UUID.randomUUID().toString().take(8),
        override val eventId: String,
        val title: String,
        val category: String,
        val dueDateLabel: String?,
        val priority: TaskPriority = TaskPriority.MEDIUM,
        val estimatedCostTl: Long = 0L,
        override val status: AiProposalStatus = AiProposalStatus.PENDING
    ) : AiActionProposal() {
        override val summaryTitle: String = "Hazırlık Görevi Ekle"
        override val summaryDetail: String = buildString {
            append(title)
            append(" • Kategori: $category")
            if (priority != TaskPriority.MEDIUM) append(" • Öncelik: ${priority.labelTr}")
            if (!dueDateLabel.isNullOrBlank()) append(" • Tarih: $dueDateLabel")
            if (estimatedCostTl > 0L) append(" • Tahmini: ${Stage2InsightsAnalyzer.formatTl(estimatedCostTl)}")
        }

        override fun withStatus(newStatus: AiProposalStatus): AiActionProposal = copy(status = newStatus)
    }

    data class CompletePrepTaskProposal(
        override val id: String = UUID.randomUUID().toString().take(8),
        override val eventId: String,
        val taskId: String,
        val taskTitle: String,
        override val status: AiProposalStatus = AiProposalStatus.PENDING
    ) : AiActionProposal() {
        override val summaryTitle: String = "Görevi Tamamlandı İşaretle"
        override val summaryDetail: String = taskTitle

        override fun withStatus(newStatus: AiProposalStatus): AiActionProposal = copy(status = newStatus)
    }

    data class AssignGuestTableProposal(
        override val id: String = UUID.randomUUID().toString().take(8),
        override val eventId: String,
        val guest: Guest,
        val tableNumber: String,
        val tableLabel: String?,
        override val status: AiProposalStatus = AiProposalStatus.PENDING
    ) : AiActionProposal() {
        override val summaryTitle: String = "Misafiri Masaya Ata"
        override val summaryDetail: String = "${guest.fullName} (${guest.partySize} kişi) → ${tableLabel ?: "Masa $tableNumber"}"

        override fun withStatus(newStatus: AiProposalStatus): AiActionProposal = copy(status = newStatus)
    }

    data class AddExpenseProposal(
        override val id: String = UUID.randomUUID().toString().take(8),
        override val eventId: String,
        val title: String,
        val category: BudgetCategory,
        val plannedAmountTl: Long,
        val vendorName: String? = null,
        override val status: AiProposalStatus = AiProposalStatus.PENDING
    ) : AiActionProposal() {
        override val summaryTitle: String = "Bütçe Harcama Kalemi Ekle"
        override val summaryDetail: String = buildString {
            append("$title • ${category.labelTr}")
            if (plannedAmountTl > 0L) append(" • ${Stage2InsightsAnalyzer.formatTl(plannedAmountTl)}")
            if (!vendorName.isNullOrBlank()) append(" • $vendorName")
        }

        override fun withStatus(newStatus: AiProposalStatus): AiActionProposal = copy(status = newStatus)
    }
}

data class AiWorkspaceSnapshot(
    val allEvents: List<DavetimEvent> = emptyList(),
    val activeEvent: DavetimEvent? = null,
    val guests: List<Guest> = emptyList(),
    val tasks: List<PrepTask> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val tables: List<DavetimPreferences.EventTableConfig> = emptyList(),
    val budgetConfig: BudgetConfig? = null,
    val expenses: List<ExpenseItem> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis()
)

class AiWorkspaceToolDispatcher(
    private val snapshot: AiWorkspaceSnapshot
) {
    private val trLocale = Locale("tr", "TR")
    private val _collectedProposals = mutableListOf<AiActionProposal>()
    val collectedProposals: List<AiActionProposal>
        get() = _collectedProposals.toList()

    fun execute(name: String, args: Map<String, JsonElement>): JsonObject {
        return when (name) {
            "getEventOverview" -> handleGetEventOverview()
            "listEvents" -> handleListEvents()
            "getGuestStats" -> handleGetGuestStats(args["filterStatus"]?.jsonPrimitive?.contentOrNull)
            "listPendingRsvpGuests" -> handleListPendingRsvpGuests()
            "getPrepTaskStatus" -> handleGetPrepTaskStatus(args["filter"]?.jsonPrimitive?.contentOrNull)
            "getTablePlanSummary" -> handleGetTablePlanSummary()
            "getAlbumSummary" -> handleGetAlbumSummary()
            "getBudgetSummary" -> handleGetBudgetSummary()
            "proposePreparationTask" -> handleProposePreparationTask(
                title = args["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                category = args["category"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                dueDateLabel = args["dueDateLabel"]?.jsonPrimitive?.contentOrNull,
                priorityRaw = args["priority"]?.jsonPrimitive?.contentOrNull,
                estimatedCostTl = args["estimatedCostTl"]?.jsonPrimitive?.longOrNull ?: 0L
            )
            "proposeCompletePreparationTask" -> handleProposeCompletePreparationTask(
                taskQuery = args["taskTitleOrQuery"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
            "proposeAssignGuestTable" -> handleProposeAssignGuestTable(
                guestName = args["guestName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                tableNumber = args["tableNumber"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
            "proposeAddExpense" -> handleProposeAddExpense(
                title = args["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                categoryRaw = args["category"]?.jsonPrimitive?.contentOrNull,
                plannedAmountTl = args["plannedAmountTl"]?.jsonPrimitive?.longOrNull ?: 0L,
                vendorName = args["vendorName"]?.jsonPrimitive?.contentOrNull
            )
            else -> buildJsonObject {
                put("error", "Bilinmeyen araç çağrısı: $name")
            }
        }
    }

    private fun handleGetEventOverview(): JsonObject {
        val evt = snapshot.activeEvent ?: return buildJsonObject {
            put("hasActiveEvent", false)
            put("totalEventsCount", snapshot.allEvents.size)
            put("message", "Kullanıcının henüz oluşturulmuş aktif bir organizasyonu yok.")
        }
        val daysLeft = if (evt.eventDateMillis > 0L) {
            ((evt.eventDateMillis - snapshot.nowMillis) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
        } else null
        return buildJsonObject {
            put("hasActiveEvent", true)
            put("totalEventsCount", snapshot.allEvents.size)
            put("eventId", evt.id)
            put("title", evt.title)
            put("eventType", evt.eventType)
            put("hostNames", evt.hostNames)
            put("eventDate", evt.eventDate)
            put("startTime", evt.startTime)
            if (daysLeft != null) put("daysRemaining", daysLeft)
            put("venueName", evt.venueName)
            put("address", evt.address.orEmpty())
            put("albumOpen", evt.albumOpen)
            put("rsvpDeadline", evt.rsvpDeadline.orEmpty())
        }
    }

    private fun handleListEvents(): JsonObject {
        return buildJsonObject {
            put("count", snapshot.allEvents.size)
            put("events", buildJsonArray {
                snapshot.allEvents.forEach { evt ->
                    add(buildJsonObject {
                        put("id", evt.id)
                        put("title", evt.title)
                        put("eventType", evt.eventType)
                        put("hostNames", evt.hostNames)
                        put("eventDate", evt.eventDate)
                        put("venueName", evt.venueName)
                        put("isActive", evt.id == snapshot.activeEvent?.id)
                    })
                }
            })
        }
    }

    private fun handleGetGuestStats(filterStatusRaw: String?): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val guests = snapshot.guests
        val attending = guests.filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
        val declined = guests.filter { it.rsvpStatus == RsvpStatus.DECLINED.name }
        val pending = guests.filter { it.rsvpStatus == RsvpStatus.PENDING.name }
        val normalizedFilter = filterStatusRaw?.trim()?.uppercase(Locale.US)
        val filteredList = when (normalizedFilter) {
            RsvpStatus.ATTENDING.name -> attending
            RsvpStatus.DECLINED.name -> declined
            RsvpStatus.PENDING.name -> pending
            else -> guests
        }.take(25)

        return buildJsonObject {
            put("eventId", evt.id)
            put("totalRecords", guests.size)
            put("totalHeadsAllInvited", guests.sumOf { it.partySize })
            put("attendingRecords", attending.size)
            put("attendingHeads", attending.sumOf { it.partySize })
            put("declinedRecords", declined.size)
            put("declinedHeads", declined.sumOf { it.partySize })
            put("pendingRecords", pending.size)
            put("pendingHeads", pending.sumOf { it.partySize })
            put("guestsSample", buildJsonArray {
                filteredList.forEach { g ->
                    add(buildJsonObject {
                        put("fullName", g.fullName)
                        put("status", RsvpStatus.fromRaw(g.rsvpStatus).labelTr)
                        put("partySize", g.partySize)
                        put("group", g.groupTag.orEmpty())
                        put("tableNumber", g.tableNumber.orEmpty())
                    })
                }
            })
        }
    }

    private fun handleListPendingRsvpGuests(): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val pending = snapshot.guests.filter { it.rsvpStatus == RsvpStatus.PENDING.name }
        return buildJsonObject {
            put("eventId", evt.id)
            put("pendingCount", pending.size)
            put("pendingHeads", pending.sumOf { it.partySize })
            put("pendingGuests", buildJsonArray {
                pending.take(40).forEach { g ->
                    add(buildJsonObject {
                        put("fullName", g.fullName)
                        put("partySize", g.partySize)
                        put("hasPhone", !g.phone.isNullOrBlank())
                        put("group", g.groupTag.orEmpty())
                    })
                }
            })
        }
    }

    private fun handleGetPrepTaskStatus(filterRaw: String?): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val tasks = snapshot.tasks
        val completed = tasks.filter { it.isDone() }
        val pending = tasks.filter { !it.isDone() }
        val overdue = tasks.filter { it.isOverdue(snapshot.nowMillis) }
        val target = when (filterRaw?.lowercase(Locale.US)) {
            "completed" -> completed
            "pending" -> pending
            "overdue" -> overdue
            else -> tasks
        }
        return buildJsonObject {
            put("eventId", evt.id)
            put("totalTasks", tasks.size)
            put("completedCount", completed.size)
            put("pendingCount", pending.size)
            put("overdueCount", overdue.size)
            put("tasks", buildJsonArray {
                target.take(40).forEach { t ->
                    add(buildJsonObject {
                        put("title", t.title)
                        put("category", t.category)
                        put("priority", t.resolvedPriority().labelTr)
                        put("status", t.resolvedStatus().labelTr)
                        put("overdue", t.isOverdue(snapshot.nowMillis))
                        put("estimatedCostTl", t.estimatedCostTl)
                        put("dueDateLabel", t.dueDateLabel.orEmpty())
                        put("completed", t.isDone())
                    })
                }
            })
        }
    }

    private fun handleGetTablePlanSummary(): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val activeGuests = snapshot.guests.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
        val unseated = activeGuests.filter { it.tableNumber.isNullOrBlank() }
        return buildJsonObject {
            put("eventId", evt.id)
            put("tableCount", snapshot.tables.size)
            put("unseatedCount", unseated.size)
            put("unseatedHeads", unseated.sumOf { it.partySize })
            put("tables", buildJsonArray {
                snapshot.tables.forEach { tbl ->
                    val seatedHere = activeGuests.filter { it.tableNumber?.trim() == tbl.tableNumber }
                    val heads = seatedHere.sumOf { it.partySize.toInt() }
                    add(buildJsonObject {
                        put("tableNumber", tbl.tableNumber)
                        put("label", tbl.label)
                        put("capacity", tbl.capacity)
                        put("occupiedHeads", heads)
                        put("emptySeats", (tbl.capacity - heads).coerceAtLeast(0))
                        put("guests", JsonArray(seatedHere.map { JsonPrimitive(it.fullName) }))
                    })
                }
            })
        }
    }

    private fun handleGetAlbumSummary(): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val mems = snapshot.memories
        val categories = mems.groupingBy { it.aiCategory }.eachCount()
        return buildJsonObject {
            put("eventId", evt.id)
            put("albumOpen", evt.albumOpen)
            put("totalMemories", mems.size)
            put("photoCount", mems.count { it.mediaType == "PHOTO" })
            put("videoCount", mems.count { it.mediaType == "VIDEO" })
            put("approvedCount", mems.count { it.organizerApproved })
            put("pendingApprovalCount", mems.count { !it.organizerApproved })
            put("bestShotCount", mems.count { it.bestShotFlag })
            put("blurryCount", mems.count { it.blurryFlag })
            put("aiCategories", buildJsonObject {
                categories.forEach { (cat, count) -> put(cat, count) }
            })
        }
    }

    private fun handleGetBudgetSummary(): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val metrics = Stage2InsightsAnalyzer.computeBudgetMetrics(
            config = snapshot.budgetConfig,
            expenses = snapshot.expenses,
            tasks = snapshot.tasks
        )
        return buildJsonObject {
            put("eventId", evt.id)
            put("totalBudgetTl", metrics.totalBudgetTl)
            put("warningThresholdPercent", metrics.warningThresholdPercent)
            put("totalPlannedTl", metrics.totalPlannedTl)
            put("totalActualTl", metrics.totalActualTl)
            put("committedTotalTl", metrics.committedTotalTl)
            put("totalPaidTl", metrics.totalPaidTl)
            put("totalPendingTl", metrics.totalPendingTl)
            put("remainingTl", metrics.remainingTl)
            put("usedPercent", metrics.usedPercent)
            put("isThresholdReached", metrics.isThresholdReached)
            put("isOverBudget", metrics.isOverBudget)
            put("taskEstimatedCostTl", metrics.taskEstimatedCostTl)
            put("expenseCount", snapshot.expenses.size)
            put("disclaimer", Stage2InsightsAnalyzer.BUDGET_DISCLAIMER_TR)
            put("categories", buildJsonArray {
                metrics.categoryBreakdowns.filter { it.itemCount > 0 }.forEach { b ->
                    add(buildJsonObject {
                        put("category", b.category.labelTr)
                        put("plannedTl", b.plannedTl)
                        put("actualTl", b.actualTl)
                        put("paidTl", b.paidTl)
                        put("itemCount", b.itemCount)
                    })
                }
            })
        }
    }

    private fun handleProposePreparationTask(
        title: String,
        category: String,
        dueDateLabel: String?,
        priorityRaw: String? = null,
        estimatedCostTl: Long = 0L
    ): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return buildJsonObject { put("status", "invalid"); put("message", "Görev başlığı boş olamaz.") }
        }
        val norm = cleanTitle.lowercase(trLocale)
        val duplicateInDb = snapshot.tasks.any { it.title.trim().lowercase(trLocale) == norm }
        val duplicateInProposals = _collectedProposals.any {
            it is AiActionProposal.AddPrepTaskProposal &&
                it.eventId == evt.id &&
                it.title.trim().lowercase(trLocale) == norm
        }
        if (duplicateInDb || duplicateInProposals) {
            return buildJsonObject {
                put("status", "duplicate")
                put("message", "\"$cleanTitle\" görevi hazırlık listesinde zaten mevcut veya önerildi; mükerrer oluşturulmadı.")
            }
        }
        val cleanCategory = category.trim().ifBlank { "Genel" }
        val proposal = AiActionProposal.AddPrepTaskProposal(
            eventId = evt.id,
            title = cleanTitle,
            category = cleanCategory,
            dueDateLabel = dueDateLabel?.trim()?.takeIf { it.isNotBlank() },
            priority = TaskPriority.fromRaw(priorityRaw),
            estimatedCostTl = estimatedCostTl.coerceIn(0L, 100_000_000L)
        )
        _collectedProposals += proposal
        return buildJsonObject {
            put("status", "pending_user_confirmation")
            put("proposalId", proposal.id)
            put("message", "Kullanıcıya onay kartı sunuldu. Değişiklik kullanıcı onayladığında kaydedilecek.")
        }
    }

    private fun handleProposeCompletePreparationTask(taskQuery: String): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val q = taskQuery.trim().lowercase(trLocale)
        if (q.isEmpty()) {
            return buildJsonObject { put("status", "invalid"); put("message", "Görev adı belirtilmedi.") }
        }
        val match = snapshot.tasks.firstOrNull { it.title.trim().lowercase(trLocale) == q }
            ?: snapshot.tasks.firstOrNull { !it.completed && it.title.lowercase(trLocale).contains(q) }
            ?: snapshot.tasks.firstOrNull { it.title.lowercase(trLocale).contains(q) }
        if (match == null) {
            return buildJsonObject {
                put("status", "not_found")
                put("message", "\"$taskQuery\" ile eşleşen bir hazırlık görevi bulunamadı.")
            }
        }
        if (match.completed) {
            return buildJsonObject {
                put("status", "already_completed")
                put("message", "\"${match.title}\" görevi zaten tamamlanmış görünüyor.")
            }
        }
        val proposal = AiActionProposal.CompletePrepTaskProposal(
            eventId = evt.id,
            taskId = match.id,
            taskTitle = match.title
        )
        _collectedProposals += proposal
        return buildJsonObject {
            put("status", "pending_user_confirmation")
            put("proposalId", proposal.id)
            put("message", "\"${match.title}\" için tamamlama onayı kullanıcıya sunuldu.")
        }
    }

    private fun handleProposeAssignGuestTable(guestName: String, tableNumber: String): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val q = guestName.trim().lowercase(trLocale)
        val cleanTable = tableNumber.trim()
        if (q.isEmpty() || cleanTable.isEmpty()) {
            return buildJsonObject { put("status", "invalid"); put("message", "Misafir adı ve masa numarası gereklidir.") }
        }
        val guest = snapshot.guests.firstOrNull { it.fullName.trim().lowercase(trLocale) == q }
            ?: snapshot.guests.firstOrNull { it.fullName.lowercase(trLocale).contains(q) }
            ?: return buildJsonObject {
                put("status", "not_found")
                put("message", "\"$guestName\" adında kayıtlı misafir bulunamadı.")
            }
        val tableCfg = snapshot.tables.firstOrNull { it.tableNumber.equals(cleanTable, ignoreCase = true) }
        val proposal = AiActionProposal.AssignGuestTableProposal(
            eventId = evt.id,
            guest = guest,
            tableNumber = cleanTable,
            tableLabel = tableCfg?.label
        )
        _collectedProposals += proposal
        return buildJsonObject {
            put("status", "pending_user_confirmation")
            put("proposalId", proposal.id)
            put("message", "${guest.fullName} için Masa $cleanTable atama önerisi kullanıcı onayına sunuldu.")
        }
    }

    private fun handleProposeAddExpense(
        title: String,
        categoryRaw: String?,
        plannedAmountTl: Long,
        vendorName: String?
    ): JsonObject {
        val evt = snapshot.activeEvent ?: return noActiveEventJson()
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return buildJsonObject { put("status", "invalid"); put("message", "Harcama kalemi başlığı boş olamaz.") }
        }
        val norm = cleanTitle.lowercase(trLocale)
        val duplicateInDb = snapshot.expenses.any { it.title.trim().lowercase(trLocale) == norm }
        val duplicateInProposals = _collectedProposals.any {
            it is AiActionProposal.AddExpenseProposal &&
                it.eventId == evt.id &&
                it.title.trim().lowercase(trLocale) == norm
        }
        if (duplicateInDb || duplicateInProposals) {
            return buildJsonObject {
                put("status", "duplicate")
                put("message", "\"$cleanTitle\" harcama kalemi bütçede zaten mevcut veya önerildi.")
            }
        }
        val proposal = AiActionProposal.AddExpenseProposal(
            eventId = evt.id,
            title = cleanTitle.take(120),
            category = BudgetCategory.fromRaw(categoryRaw),
            plannedAmountTl = plannedAmountTl.coerceIn(0L, 500_000_000L),
            vendorName = vendorName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        )
        _collectedProposals += proposal
        return buildJsonObject {
            put("status", "pending_user_confirmation")
            put("proposalId", proposal.id)
            put("message", "Bütçe harcama kalemi önerisi kullanıcı onayına sunuldu.")
        }
    }

    private fun noActiveEventJson(): JsonObject = buildJsonObject {
        put("hasActiveEvent", false)
        put("message", "Aktif seçili bir organizasyon bulunamadı. Kullanıcıya önce bir organizasyon seçmesini veya oluşturmasını önerin.")
    }
}

fun classifyAiError(error: Throwable): String {
    if (error is CancellationException && error !is TimeoutCancellationException) {
        return "İşlem iptal edildi."
    }
    val chain = generateSequence(error) { it.cause }.toList()
    if (chain.any { it is TimeoutCancellationException || it is SocketTimeoutException }) {
        return "Yapay zekâ yanıtı 60 saniye içinde tamamlanamadı. Bağlantınızı kontrol edip tekrar deneyin."
    }
    if (chain.any { it is QuotaExceededException }) {
        return "AI kullanım kotası geçici olarak doldu. Biraz bekleyip tekrar deneyin veya daha hızlı modeli seçin."
    }
    if (chain.any { it is UnknownHostException || it is IOException }) {
        return "İnternet bağlantısına ulaşılamıyor. Ağ bağlantınızı kontrol edip tekrar deneyin."
    }
    val raw = chain.mapNotNull { it.message }.joinToString(" | ").lowercase(Locale.US)
    return when {
        "403" in raw || "app check" in raw || "appcheck" in raw || "permission_denied" in raw ->
            "Güvenlik doğrulaması (App Check) tamamlanamadı. Uygulamayı güncelleyip internet bağlantınızla tekrar deneyin."
        "quota" in raw || "429" in raw || "resource_exhausted" in raw ->
            "AI istek limiti aşıldı. Kısa süre sonra tekrar deneyin."
        "api key" in raw || "unauthenticated" in raw || "401" in raw ->
            "AI servis yetkilendirmesi başarısız oldu. Oturumunuzu kontrol edip tekrar deneyin."
        "network" in raw || "unable to resolve host" in raw || "failed to connect" in raw ->
            "Ağ bağlantısı kurulamadı. Lütfen internetinizi kontrol edin."
        "boş yanıt" in raw || "empty" in raw ->
            "Yapay zekâ bu istek için anlamlı bir yanıt üretemedi. Sorunuzu biraz daha netleştirip tekrar deneyin."
        else -> error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Yapay zekâ asistanına şu anda ulaşılamıyor. Lütfen tekrar deneyin."
    }
}

data class AiMapGroundingPlace(
    val title: String,
    val uri: String?,
    val placeId: String?
)

data class AiChatStreamUpdate(
    val accumulatedText: String,
    val mapPlaces: List<AiMapGroundingPlace>,
    val proposals: List<AiActionProposal> = emptyList(),
    val dataSourceLabel: String? = null
)

data class AiVenueGroundingResult(
    val summaryText: String,
    val places: List<AiMapGroundingPlace>,
    val searchQueries: List<String>
)

data class AiInvitationDesignResult(
    val invitationMessage: String,
    val recommendedTemplate: String,
    val accentColorHex: String,
    val colorPaletteNote: String,
    val grammarAndStyleTip: String
)

data class AiPhotoAnalysisResult(
    val category: String,
    val blurry: Boolean,
    val bestShot: Boolean,
    val summary: String
)

data class AiPrepTaskDraft(
    val title: String,
    val category: String,
    val priority: TaskPriority,
    val dueDateLabel: String,
    val description: String,
    val estimatedCostTl: Long
)

data class AiBudgetAdviceResult(
    val summaryAssessment: String,
    val warnings: List<String>,
    val savingsTips: List<String>,
    val categoryRecommendations: List<String>,
    val disclaimer: String = Stage2InsightsAnalyzer.BUDGET_DISCLAIMER_TR
)

data class AiConceptConsultationResult(
    val conceptName: String,
    val moodSummary: String,
    val paletteHexes: List<String>,
    val primaryAccentHex: String,
    val recommendedTemplate: String,
    val recommendedFontKey: String,
    val tableStyling: String,
    val floralSuggestion: String,
    val lightingAtmosphere: String,
    val invitationStyleTip: String,
    val photoCornerIdea: String
)

data class AiVideoStoryboardResult(
    val movieTitle: String,
    val openingSubtitle: String,
    val closingLine: String,
    val suggestedThemeKey: String,
    val captionsByMemoryId: Map<String, String>
)

class DavetimAiRepository {

    private val workspaceToolDeclarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "getEventOverview",
            description = "Aktif seçili organizasyonun başlık, tarih, saat, kalan gün, mekân ve albüm durumunu döndürür.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "listEvents",
            description = "Kullanıcının tüm organizasyonlarını listeler.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "getGuestStats",
            description = "Aktif etkinliğin davetli sayılarını (katılacak, katılmayacak, bekleyen kişi toplamı ve örnek liste) döndürür.",
            parameters = mapOf(
                "filterStatus" to Schema.enumeration(
                    values = listOf("ALL", "ATTENDING", "DECLINED", "PENDING"),
                    description = "Filtrelenecek LCV durumu"
                )
            ),
            optionalParameters = listOf("filterStatus")
        ),
        FunctionDeclaration(
            name = "listPendingRsvpGuests",
            description = "Henüz LCV yanıtı vermemiş (bekleyen) davetlileri listeler.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "getPrepTaskStatus",
            description = "Aktif etkinliğin hazırlık görevlerini, öncelik/durum/gecikme bilgilerini döndürür.",
            parameters = mapOf(
                "filter" to Schema.enumeration(
                    values = listOf("all", "pending", "completed", "overdue"),
                    description = "Görev filtresi"
                )
            ),
            optionalParameters = listOf("filter")
        ),
        FunctionDeclaration(
            name = "getTablePlanSummary",
            description = "Masa düzeni, masa kapasiteleri, doluluk ve masa atanmamış misafir özetini döndürür.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "getAlbumSummary",
            description = "Anı albümündeki fotoğraf, video, onay durumu ve AI kategori sayılarını döndürür.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "getBudgetSummary",
            description = "Aktif organizasyonun toplam bütçe, planlanan/gerçekleşen harcama, ödenen/bekleyen tutar ve kategori dağılımını döndürür.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "proposePreparationTask",
            description = "Aktif organizasyona yeni bir hazırlık görevi eklemek için kullanıcı onayına kart önerir (veritabanına direkt yazmaz).",
            parameters = mapOf(
                "title" to Schema.string("Kısa ve net hazırlık görevi başlığı"),
                "category" to Schema.string("Kategori adı, örn: Mekân, Davetiye, Müzik, Çiçek & Süsleme, Genel"),
                "dueDateLabel" to Schema.string("İsteğe bağlı son tarih veya zaman notu, örn: 2 Hafta Önce"),
                "priority" to Schema.enumeration(
                    values = listOf("HIGH", "MEDIUM", "LOW"),
                    description = "Görev önceliği"
                ),
                "estimatedCostTl" to Schema.integer("İsteğe bağlı tahmini maliyet (TL)")
            ),
            optionalParameters = listOf("dueDateLabel", "priority", "estimatedCostTl")
        ),
        FunctionDeclaration(
            name = "proposeCompletePreparationTask",
            description = "Mevcut bir hazırlık görevini tamamlandı olarak işaretlemek için kullanıcı onayına kart önerir.",
            parameters = mapOf(
                "taskTitleOrQuery" to Schema.string("Tamamlanacak görevin tam adı veya anahtar kelimesi")
            )
        ),
        FunctionDeclaration(
            name = "proposeAssignGuestTable",
            description = "Kayıtlı bir misafiri belirli bir masaya atamak için kullanıcı onayına kart önerir.",
            parameters = mapOf(
                "guestName" to Schema.string("Misafirin adı soyadı"),
                "tableNumber" to Schema.string("Masa numarası, örn: 1, 2, 3")
            )
        ),
        FunctionDeclaration(
            name = "proposeAddExpense",
            description = "Bütçe takip ekranına yeni bir harcama kalemi eklemek için kullanıcı onayına kart önerir (veritabanına direkt yazmaz).",
            parameters = mapOf(
                "title" to Schema.string("Harcama kalemi adı, örn: Düğün Pastası"),
                "category" to Schema.enumeration(
                    values = BudgetCategory.entries.map { it.name },
                    description = "Bütçe kategorisi"
                ),
                "plannedAmountTl" to Schema.integer("Tahmini planlanan tutar (TL)"),
                "vendorName" to Schema.string("İsteğe bağlı firma veya tedarikçi adı")
            ),
            optionalParameters = listOf("vendorName")
        )
    )

    private val invitationSchema = Schema.obj(
        properties = mapOf(
            "invitationMessage" to Schema.string("Zarif, akıcı ve hatasız Türkçe davetiye metni."),
            "recommendedTemplate" to Schema.enumeration(
                values = listOf(
                    "Çiçekli",
                    "Gold ve Lüks",
                    "Klasik Düğün",
                    "Modern Düğün",
                    "Minimalist",
                    "Bohem",
                    "Geleneksel & Kına",
                    "Nişan & Söz",
                    "Doğum Günü & Bebek",
                    "Mezuniyet"
                ),
                description = "Organizasyona en uygun davetiye şablon kategorisi"
            ),
            "accentColorHex" to Schema.string("Önerilen ana vurgu rengi HEX kodu, örn. #C4964C"),
            "colorPaletteNote" to Schema.string("Renk uyumu ve tasarım önerisi açıklaması"),
            "grammarAndStyleTip" to Schema.string("Yazım ve üslup iyileştirme notu")
        )
    )

    private val photoAnalysisSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = listOf("Dans", "Eğlence", "Pasta", "Aile", "Arkadaşlar", "Tören", "Genel"),
                description = "Fotoğrafın etkinlik kategorisi (kişi kimliklendirmesi yapmadan)"
            ),
            "blurry" to Schema.boolean("Fotoğraf bulanık veya düşük netlikte ise true"),
            "bestShot" to Schema.boolean("Işık, kadraj ve atmosfer açısından öne çıkan kare ise true"),
            "summary" to Schema.string("Kısa, gizlilik dostu Türkçe fotoğraf özeti (maks 140 karakter)")
        )
    )

    private val prepPlanSchema = Schema.obj(
        properties = mapOf(
            "tasks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Kısa, net Türkçe görev başlığı"),
                        "category" to Schema.string("Kategori (Mekân, İkram, Dekor, Medya, Müzik, Davetiye, Misafirler, Hazırlık)"),
                        "priority" to Schema.enumeration(listOf("HIGH", "MEDIUM", "LOW"), "Öncelik seviyesi"),
                        "dueDateLabel" to Schema.string("Zaman etiketi, örn: 1 Ay Önce, 2 Hafta Önce, Son Hafta"),
                        "description" to Schema.string("Uygulanabilir 1 cümlelik kısa rehber notu"),
                        "estimatedCostTl" to Schema.integer("Tahmini maliyet (TL, tahmin yoksa 0)")
                    )
                ),
                description = "Organizasyona özel hazırlık görevleri listesi (5-8 adet)"
            )
        )
    )

    private val budgetAdviceSchema = Schema.obj(
        properties = mapOf(
            "summaryAssessment" to Schema.string("Mevcut bütçe durumu, kişi başı oran ve genel denge hakkında 2-3 cümlelik Türkçe değerlendirme."),
            "warnings" to Schema.array(
                items = Schema.string(),
                description = "Bütçe aşımı, yüksek yoğunlaşan kategori veya ödenmemiş kalem uyarıları (en fazla 4 madde)"
            ),
            "savingsTips" to Schema.array(
                items = Schema.string(),
                description = "Uygulanabilir, gerçekçi tasarruf ve alternatif önerileri (en fazla 4 madde)"
            ),
            "categoryRecommendations" to Schema.array(
                items = Schema.string(),
                description = "Kategori bazlı tahmini bütçe dengesi önerileri (en fazla 4 madde)"
            )
        )
    )

    private val conceptConsultationSchema = Schema.obj(
        properties = mapOf(
            "conceptName" to Schema.string("2-4 kelimelik zarif Türkçe konsept adı, örn: Sıcak Amber Bahçe"),
            "moodSummary" to Schema.string("Konseptin genel atmosferini anlatan 1-2 cümlelik özet"),
            "paletteHexes" to Schema.array(
                items = Schema.string(),
                description = "Birbiriyle uyumlu 4 adet #RRGGBB renk kodu"
            ),
            "primaryAccentHex" to Schema.string("Ana vurgu rengi HEX kodu, örn: #C4964C"),
            "recommendedTemplate" to Schema.enumeration(
                values = listOf(
                    "Eternal Romance",
                    "İnci & Gül Bahçesi",
                    "The Promise",
                    "Minimal İnci Nikâh",
                    "Ottoman Night",
                    "Color Pop",
                    "Little Wonder",
                    "New Chapter",
                    "Party Mode",
                    "Golden Moments",
                    "Say Yes",
                    "Modern Business"
                ),
                description = "DAVETİM şablon kataloğundan en uygun tema adı"
            ),
            "recommendedFontKey" to Schema.enumeration(
                values = listOf("editorial", "romantic", "modern", "royal", "playful"),
                description = "Davetiye tipografi stili"
            ),
            "tableStyling" to Schema.string("Masa örtüsü, runner, supla ve servis düzeni önerisi"),
            "floralSuggestion" to Schema.string("Çiçek seçimi ve masa orta aranjmanı önerisi"),
            "lightingAtmosphere" to Schema.string("Işıklandırma, mum veya sarkıt atmosfer önerisi"),
            "invitationStyleTip" to Schema.string("Davetiye kâğıdı, mühür ve metin düzeni önerisi"),
            "photoCornerIdea" to Schema.string("Misafirler için fotoğraf köşesi / arka fon fikri")
        )
    )

    private val videoStoryboardSchema = Schema.obj(
        properties = mapOf(
            "movieTitle" to Schema.string("3-6 kelimelik duygusal Türkçe film başlığı"),
            "openingSubtitle" to Schema.string("Açılış kartı için kısa alt başlık (en fazla 60 karakter)"),
            "closingLine" to Schema.string("Kapanış kartı için zarif teşekkür veya dilek cümlesi"),
            "suggestedThemeKey" to Schema.enumeration(
                values = listOf(
                    VideoThemeStyle.ROMANTIC_EDITORIAL.key,
                    VideoThemeStyle.GOLD_ATELIER.key,
                    VideoThemeStyle.MIDNIGHT_VELVET.key
                ),
                description = "Etkinlik ruhuna en uygun video tema stili"
            ),
            "slideCaptions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "memoryId" to Schema.string("Girdide verilen fotoğraf memoryId değeri"),
                        "caption" to Schema.string("Fotoğraf altında gösterilecek kısa Türkçe altyazı (en fazla 55 karakter)")
                    )
                ),
                description = "Her seçili fotoğraf için şiirsel ama sade Türkçe altyazı"
            )
        )
    )

    private val invitationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = invitationSchema
            }
        )
    }

    private val photoAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = photoAnalysisSchema
            }
        )
    }

    private val prepPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = prepPlanSchema
            }
        )
    }

    private val budgetAdviceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = budgetAdviceSchema
            }
        )
    }

    private val conceptConsultationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = conceptConsultationSchema
            }
        )
    }

    private val videoStoryboardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoStoryboardSchema
            }
        )
    }

    private val generalCopyModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val venueGroundingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            tools = listOf(Tool.googleMaps()),
            toolConfig = ToolConfig(
                retrievalConfig = retrievalConfig {
                    languageCode = "tr"
                }
            ),
            systemInstruction = content {
                text(
                    "Sen DAVETİM'in Google Haritalar verileriyle desteklenen mekân keşfi uzmanısın. " +
                        "Kullanıcının aradığı şehir, ilçe, konsept ve kişi kapasitesine uygun gerçek mekânları araştır; " +
                        "her mekân için kısa atmosfer özeti, ulaşım/konum avantajı ve varsa kapasite uygunluğunu Türkçe olarak maddeler halinde sun."
                )
            }
        )
    }

    suspend fun designInvitation(
        userPrompt: String,
        eventContext: String,
        personalProfile: AiPersonalizationProfile? = null
    ): Result<AiInvitationDesignResult> {
        return try {
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val fullPrompt = """
                Sen DAVETİM platformunun zarif, deneyimli Türkçe davetiye tasarımcısı ve editörüsün.
                Kullanıcının isteğini ve varsa organizasyon bilgilerini dikkate alarak:
                1. Yazım hatasız, samimi ve estetik bir Türkçe davetiye metni yaz.
                2. En uygun şablonu seç.
                3. Krem, beyaz, şampanya, altın ve pastel tonlarla uyumlu bir vurgu HEX rengi öner.
                $prefContext
                Organizasyon Bağlamı: $eventContext
                Kullanıcı İsteği: $userPrompt
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                invitationModel.generateContent(fullPrompt)
            }
            val rawJson = response.text ?: error("Yapay zekâ boş yanıt döndürdü.")
            val json = JSONObject(rawJson)
            Result.success(
                AiInvitationDesignResult(
                    invitationMessage = json.optString("invitationMessage", ""),
                    recommendedTemplate = json.optString("recommendedTemplate", "Çiçekli"),
                    accentColorHex = json.optString("accentColorHex", "#C4964C"),
                    colorPaletteNote = json.optString("colorPaletteNote", ""),
                    grammarAndStyleTip = json.optString("grammarAndStyleTip", "")
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Invitation AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Invitation AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun analyzeMemoryPhoto(bitmap: Bitmap): Result<AiPhotoAnalysisResult> {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                photoAnalysisModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Bu etkinlik fotoğrafını analiz et. Yüz tanıma veya kişi kimliklendirmesi YAPMA. " +
                                "Sadece sahne kategorisini (Dans, Eğlence, Pasta, Aile, Arkadaşlar, Tören, Genel), " +
                                "bulanıklık durumunu, en iyi kare adaylığını ve kısa Türkçe atmosfer özetini belirle."
                        )
                    }
                )
            }
            val rawJson = response.text ?: error("Fotoğraf analiz yanıtı boş.")
            val json = JSONObject(rawJson)
            Result.success(
                AiPhotoAnalysisResult(
                    category = json.optString("category", "Genel"),
                    blurry = json.optBoolean("blurry", false),
                    bestShot = json.optBoolean("bestShot", false),
                    summary = json.optString("summary", "Etkinlik anısı")
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Photo AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Photo AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun generateSmartPrepPlan(
        event: DavetimEvent,
        existingTasks: List<PrepTask>,
        guestCount: Int,
        focusNote: String? = null,
        personalProfile: AiPersonalizationProfile? = null
    ): Result<List<AiPrepTaskDraft>> {
        return try {
            val trLocale = Locale("tr", "TR")
            val existingTitles = existingTasks.map { it.title.trim().lowercase(trLocale) }.toSet()
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val prompt = buildString {
                appendLine("Sen DAVETİM kıdemli organizasyon planlayıcısısın.")
                if (prefContext.isNotBlank()) appendLine(prefContext)
                appendLine("Etkinlik: ${event.title} (${event.eventType}) • Sahipler: ${event.hostNames}")
                appendLine("Tarih: ${event.eventDate} ${event.startTime} • Mekân: ${event.venueName}")
                appendLine("Davetli Sayısı: $guestCount kişi")
                if (!focusNote.isNullOrBlank()) {
                    appendLine("Kullanıcı Notu / Odak: ${focusNote.trim()}")
                }
                if (existingTasks.isNotEmpty()) {
                    appendLine("Mevcut Görevler (BUNLARI TEKRARLAMA): ${existingTasks.joinToString(", ") { it.title }}")
                }
                append("Mevcut listede OLMAYAN, eksik kalmış 5 ila 7 adet yüksek değerli ve uygulanabilir hazırlık görevi üret. Tahmini TL maliyetlerini Türkiye piyasa ortalamalarına göre gerçekçi ama yaklaşık olarak yaz.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                prepPlanModel.generateContent(prompt)
            }
            val rawJson = response.text ?: error("Hazırlık planı yanıtı boş döndü.")
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("tasks") ?: JSONArray()
            val parsed = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                if (title.isEmpty() || title.lowercase(trLocale) in existingTitles) return@mapNotNull null
                AiPrepTaskDraft(
                    title = title.take(120),
                    category = obj.optString("category", "Genel").trim().ifEmpty { "Genel" }.take(40),
                    priority = TaskPriority.fromRaw(obj.optString("priority", "MEDIUM")),
                    dueDateLabel = obj.optString("dueDateLabel", "Planlı").trim().ifEmpty { "Planlı" }.take(40),
                    description = obj.optString("description", "").trim().take(400),
                    estimatedCostTl = obj.optLong("estimatedCostTl", 0L).coerceIn(0L, 100_000_000L)
                )
            }.distinctBy { it.title.lowercase(trLocale) }

            if (parsed.isEmpty()) {
                return Result.failure(Exception("Mevcut listenizden farklı yeni görev önerisi üretilemedi. Kısa bir odak notu ekleyip tekrar deneyin."))
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Smart prep plan AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Smart prep plan AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun analyzeBudgetWithAi(
        event: DavetimEvent,
        metrics: BudgetSummaryMetrics,
        expenses: List<ExpenseItem>,
        guestCount: Int,
        personalProfile: AiPersonalizationProfile? = null
    ): Result<AiBudgetAdviceResult> {
        return try {
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val categoryLines = metrics.categoryBreakdowns
                .filter { it.itemCount > 0 || it.actualTl > 0L || it.plannedTl > 0L }
                .joinToString("\n") { b ->
                    "- ${b.category.labelTr}: Plan=${b.plannedTl} TL, Güncel=${b.actualTl} TL, Ödenen=${b.paidTl} TL (${b.itemCount} kalem)"
                }.ifBlank { "Henüz harcama kalemi girilmemiş." }

            val prompt = buildString {
                appendLine("Sen DAVETİM bütçe ve maliyet danışmanısın.")
                if (prefContext.isNotBlank()) appendLine(prefContext)
                appendLine("ÖNEMLİ: Asla kesin/bağlayıcı fiyat sözü verme. Tüm tavsiyeleri yaklaşık planlama rehberi olarak sun.")
                appendLine("Organizasyon: ${event.title} (${event.eventType}) • Tarih: ${event.eventDate} • Mekân: ${event.venueName}")
                appendLine("Tahmini/Katılımcı Kişi Sayısı: $guestCount")
                appendLine("Belirlenen Toplam Bütçe: ${metrics.totalBudgetTl} TL (Uyarı eşiği %${metrics.warningThresholdPercent})")
                appendLine("Planlanan/Taahhüt Edilen Toplam: ${metrics.committedTotalTl} TL • Ödenen: ${metrics.totalPaidTl} TL • Bekleyen: ${metrics.totalPendingTl} TL")
                appendLine("Kalan Bütçe: ${metrics.remainingTl} TL • Kullanım Oranı: %${metrics.usedPercent}")
                appendLine("Tamamlanmamış Görev Tahmini Maliyeti: ${metrics.taskEstimatedCostTl} TL")
                appendLine("Kategori Dağılımı:\n$categoryLines")
                if (expenses.isNotEmpty()) {
                    appendLine("Kalemler: ${expenses.take(15).joinToString(", ") { "${it.title} (${it.effectiveCostTl()} TL)" }}")
                }
                append("Kullanıcıya Türkçe olarak net bütçe değerlendirmesi, varsa aşım/yoğunluk uyarıları, uygulanabilir tasarruf önerileri ve kategori önerileri ver.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                budgetAdviceModel.generateContent(prompt)
            }
            val rawJson = response.text ?: error("Bütçe analizi boş yanıt döndürdü.")
            val json = JSONObject(rawJson)

            fun readStringList(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length())
                    .mapNotNull { arr.optString(it, "").trim().takeIf { s -> s.isNotEmpty() } }
            }

            Result.success(
                AiBudgetAdviceResult(
                    summaryAssessment = json.optString("summaryAssessment", "").trim()
                        .ifEmpty { "Bütçe verileriniz incelendi; harcama dengenizi koruyarak ilerleyebilirsiniz." },
                    warnings = readStringList("warnings"),
                    savingsTips = readStringList("savingsTips"),
                    categoryRecommendations = readStringList("categoryRecommendations"),
                    disclaimer = Stage2InsightsAnalyzer.BUDGET_DISCLAIMER_TR
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Budget advice AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Budget advice AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun generateGuestReminderMessage(
        event: DavetimEvent,
        guest: Guest?,
        pendingCount: Int,
        tone: String = "Samimi ve zarif",
        personalProfile: AiPersonalizationProfile? = null
    ): Result<String> {
        return try {
            val invUrl = QrAndMediaUtils.buildInvitationUrl(event.shareToken)
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val targetDesc = if (guest != null) {
                "Alıcı Misafir: ${guest.fullName} (${guest.partySize} kişi, Grup: ${guest.groupTag ?: "Genel"})"
            } else {
                "Alıcı: Henüz LCV yanıtı vermeyen $pendingCount davetli için genel şablon"
            }
            val prompt = """
                Sen DAVETİM platformunun zarif Türkçe davetiye ve protokol editörüsün.
                Aşağıdaki bilgiler için WhatsApp veya SMS üzerinden gönderilebilecek kısa (en fazla 3-4 cümle), kibar, yazım hatasız bir Türkçe LCV hatırlatma mesajı yaz.
                $prefContext
                Üslup: $tone
                $targetDesc
                Organizasyon: ${event.eventType} • Sahipler: ${event.hostNames}
                Tarih & Saat: ${event.eventDate} • ${event.startTime}
                Mekân: ${event.venueName}
                Son LCV Tarihi: ${event.rsvpDeadline ?: "Belirtilmedi"}
                Davetiye Bağlantısı (MUTLAKA MESAJDA YER ALSIN): $invUrl
                Yalnızca doğrudan gönderilecek mesaj metnini döndür, ekstra açıklama ekleme.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                generalCopyModel.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                return Result.failure(Exception("Hatırlatma mesajı üretilemedi."))
            }
            Result.success(text)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Guest reminder AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Guest reminder AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun generateConceptConsultation(
        event: DavetimEvent,
        styleBrief: String,
        guestCount: Int,
        personalProfile: AiPersonalizationProfile? = null
    ): Result<AiConceptConsultationResult> {
        return try {
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val prompt = buildString {
                appendLine("Sen DAVETİM platformunun kıdemli sanat yönetmeni, dekorasyon ve konsept danışmanısın.")
                if (prefContext.isNotBlank()) appendLine(prefContext)
                appendLine("Organizasyon Türü: ${event.eventType} • Başlık: ${event.title}")
                appendLine("Sahipler: ${event.hostNames} • Tarih: ${event.eventDate} • Mekân: ${event.venueName}")
                appendLine("Yaklaşık Misafir Sayısı: $guestCount")
                appendLine("Kullanıcının Tarz/Mevsim/Atmosfer Notu: ${styleBrief.ifBlank { "Zarif, romantik, dergi estetiğinde doğal ve sıcak tonlar" }}")
                append("Masa düzeni, çiçek seçimi, ışıklandırma, davetiye kâğıdı ve fotoğraf köşesi dahil uyumlu 4 renkli konsept önerisini Türkçe olarak üret.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                conceptConsultationModel.generateContent(prompt)
            }
            val rawJson = response.text ?: error("Konsept önerisi boş yanıt döndürdü.")
            val json = JSONObject(rawJson)
            val hexArr = json.optJSONArray("paletteHexes")
            val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")
            val parsedHexes = buildList {
                if (hexArr != null) {
                    for (i in 0 until hexArr.length()) {
                        val h = hexArr.optString(i, "").trim()
                        if (hexRegex.matches(h)) add(h.uppercase(Locale.US))
                    }
                }
            }.ifEmpty { listOf("#F8F3EF", "#E8CFC2", "#F16B53", "#282522") }

            val rawAccent = json.optString("primaryAccentHex", "").trim()
            val validAccent = if (hexRegex.matches(rawAccent)) rawAccent.uppercase(Locale.US) else "#C4964C"

            Result.success(
                AiConceptConsultationResult(
                    conceptName = json.optString("conceptName", "Editoryal Romantik").trim(),
                    moodSummary = json.optString("moodSummary", "").trim()
                        .ifEmpty { "Sıcak tonlar, doğal dokular ve davetkâr ışıklandırma dengesi." },
                    paletteHexes = parsedHexes.take(4),
                    primaryAccentHex = validAccent,
                    recommendedTemplate = json.optString("recommendedTemplate", "Eternal Romance").trim(),
                    recommendedFontKey = json.optString("recommendedFontKey", "editorial").trim(),
                    tableStyling = json.optString("tableStyling", "").trim(),
                    floralSuggestion = json.optString("floralSuggestion", "").trim(),
                    lightingAtmosphere = json.optString("lightingAtmosphere", "").trim(),
                    invitationStyleTip = json.optString("invitationStyleTip", "").trim(),
                    photoCornerIdea = json.optString("photoCornerIdea", "").trim()
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Concept AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Concept AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    fun streamAssistantChat(
        eventSummary: String,
        historyTurns: List<Pair<Boolean, String>>,
        userQuestion: String,
        modelOption: AiChatModelOption,
        role: AiAssistantRole,
        useMapsGrounding: Boolean,
        biasCoords: Pair<Double, Double>? = null,
        workspaceSnapshot: AiWorkspaceSnapshot? = null,
        personalProfile: AiPersonalizationProfile? = null
    ): Flow<AiChatStreamUpdate> = flow {
        val prefContext = personalProfile?.toPromptContext().orEmpty()
        val systemText = buildString {
            appendLine(role.systemDirective)
            if (prefContext.isNotBlank()) {
                appendLine()
                appendLine(prefContext)
            }
            appendLine()
            appendLine("Aktif organizasyon özeti:")
            appendLine(eventSummary)
            appendLine()
            if (!useMapsGrounding && workspaceSnapshot != null) {
                appendLine(
                    "Sana DAVETİM araçları (function calling) sağlandı. Kullanıcının etkinlikleri, misafirleri, hazırlık görevleri, " +
                        "bütçe & harcamaları, masa düzeni ve albüm durumu hakkında kesin veriye ihtiyaç duyduğunda ilgili okuma aracını çağır; tahmin yürütme. " +
                        "Görev ekleme, tamamlama, bütçe harcama kalemi ekleme veya masa atama istendiğinde propose* araçlarını çağır; bu işlemler kullanıcı onayı sonrası uygulanır."
                )
            }
            append("Her zaman kibar, dürüst, net ve Türkçe yanıt ver.")
        }

        val mappedHistory = historyTurns
            .filter { (_, msg) -> msg.isNotBlank() }
            .takeLast(14)
            .map { (isUser, msg) ->
                content(if (isUser) "user" else "model") {
                    text(msg)
                }
            }

        if (useMapsGrounding) {
            // Maps Grounding mode uses gemini-3.8-flash cleanly without mixing functionDeclarations
            val mapsModel = Firebase.ai.generativeModel(
                modelName = AiChatModelOption.BALANCED.modelId,
                tools = listOf(Tool.googleMaps()),
                toolConfig = ToolConfig(
                    retrievalConfig = retrievalConfig {
                        languageCode = "tr"
                        if (biasCoords != null) {
                            latLng = LatLng(biasCoords.first, biasCoords.second)
                        }
                    }
                ),
                systemInstruction = content { text(systemText) }
            )
            val chat = mapsModel.startChat(history = mappedHistory)
            val accumulated = StringBuilder()
            val groundedPlaces = LinkedHashMap<String, AiMapGroundingPlace>()

            withTimeout(AI_TIMEOUT_MS) {
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val text = chunk.text.orEmpty()
                    if (text.isNotEmpty()) {
                        accumulated.append(text)
                    }
                    chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty()
                        .mapNotNull { it.maps }
                        .forEach { mapChunk ->
                            val key = mapChunk.placeId ?: mapChunk.uri ?: mapChunk.title.orEmpty()
                            if (key.isNotBlank()) {
                                groundedPlaces[key] = AiMapGroundingPlace(
                                    title = mapChunk.title?.takeIf { it.isNotBlank() } ?: "Google Haritalar Konumu",
                                    uri = mapChunk.uri,
                                    placeId = mapChunk.placeId
                                )
                            }
                        }
                    if (accumulated.isNotEmpty() || groundedPlaces.isNotEmpty()) {
                        emit(
                            AiChatStreamUpdate(
                                accumulatedText = accumulated.toString(),
                                mapPlaces = groundedPlaces.values.toList(),
                                dataSourceLabel = "Google Haritalar + Gemini"
                            )
                        )
                    }
                }
            }
            if (accumulated.isBlank() && groundedPlaces.isEmpty()) {
                throw IllegalStateException("Asistan boş yanıt döndürdü.")
            }
        } else {
            val chatModel = Firebase.ai.generativeModel(
                modelName = modelOption.modelId,
                tools = if (workspaceSnapshot != null) listOf(Tool.functionDeclarations(workspaceToolDeclarations)) else null,
                systemInstruction = content { text(systemText) }
            )
            val chat = chatModel.startChat(history = mappedHistory)
            if (workspaceSnapshot == null) {
                val accumulated = StringBuilder()
                withTimeout(AI_TIMEOUT_MS) {
                    chat.sendMessageStream(userQuestion).collect { chunk ->
                        val text = chunk.text.orEmpty()
                        if (text.isNotEmpty()) {
                            accumulated.append(text)
                            emit(
                                AiChatStreamUpdate(
                                    accumulatedText = accumulated.toString(),
                                    mapPlaces = emptyList(),
                                    dataSourceLabel = "Gemini Sohbet"
                                )
                            )
                        }
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Asistan boş yanıt döndürdü.")
                }
            } else {
                val dispatcher = AiWorkspaceToolDispatcher(workspaceSnapshot)
                var usedTools = false
                var finalText = ""
                withTimeout(AI_TIMEOUT_MS) {
                    var response = chat.sendMessage(userQuestion)
                    var round = 0
                    while (response.functionCalls.isNotEmpty() && round < 5) {
                        round++
                        usedTools = true
                        val calls = response.functionCalls
                        val toolReplyContent = content("function") {
                            calls.forEach { call ->
                                val resultObj = dispatcher.execute(call.name, call.args)
                                part(FunctionResponsePart(call.name, resultObj, call.id))
                            }
                        }
                        response = chat.sendMessage(toolReplyContent)
                    }
                    finalText = response.text?.trim().orEmpty()
                }
                val proposals = dispatcher.collectedProposals
                if (finalText.isBlank() && proposals.isEmpty()) {
                    throw IllegalStateException("Asistan boş yanıt döndürdü.")
                }
                val displayMessage = finalText.ifBlank {
                    "Aşağıdaki işlem önerilerini inceleyip onaylayabilirsiniz:"
                }
                emit(
                    AiChatStreamUpdate(
                        accumulatedText = displayMessage,
                        mapPlaces = emptyList(),
                        proposals = proposals,
                        dataSourceLabel = if (usedTools) "DAVETİM Verileriniz" else "Gemini Planlayıcı"
                    )
                )
            }
        }
    }

    suspend fun searchVenuesWithMapsGrounding(
        query: String,
        eventContext: String,
        biasCoords: Pair<Double, Double>? = null
    ): Result<AiVenueGroundingResult> {
        return try {
            val model = if (biasCoords != null) {
                Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    tools = listOf(Tool.googleMaps()),
                    toolConfig = ToolConfig(
                        retrievalConfig = retrievalConfig {
                            languageCode = "tr"
                            latLng = LatLng(biasCoords.first, biasCoords.second)
                        }
                    ),
                    systemInstruction = content {
                        text(
                            "Sen DAVETİM'in Google Haritalar verileriyle desteklenen mekân keşfi uzmanısın. " +
                                "Gerçek mekân önerilerini Türkçe ve düzenli biçimde sun."
                        )
                    }
                )
            } else {
                venueGroundingModel
            }

            val prompt = buildString {
                appendLine("Organizasyon bilgisi: $eventContext")
                appendLine("Mekân arama isteği: $query")
                append("Lütfen uygun mekânları adres, konsept ve avantajlarıyla birlikte öner.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            val metadata = response.candidates.firstOrNull()?.groundingMetadata
            val places = metadata?.groundingChunks.orEmpty()
                .mapNotNull { it.maps }
                .distinctBy { it.placeId ?: it.uri ?: it.title }
                .map { mapChunk ->
                    AiMapGroundingPlace(
                        title = mapChunk.title?.takeIf { it.isNotBlank() } ?: "Google Haritalar Mekânı",
                        uri = mapChunk.uri,
                        placeId = mapChunk.placeId
                    )
                }
            val queries = metadata?.webSearchQueries.orEmpty() + metadata?.retrievalQueries.orEmpty()
            if (text.isBlank() && places.isEmpty()) {
                return Result.failure(Exception("Mekân araması boş sonuç döndürdü."))
            }
            Result.success(
                AiVenueGroundingResult(
                    summaryText = text,
                    places = places,
                    searchQueries = queries.distinct()
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Venue grounding timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Venue grounding failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        sourceBitmap: Bitmap?,
        aspectOption: AiImageAspectOption
    ): Result<Bitmap> {
        return try {
            val cleanBitmap = sourceBitmap?.let { normalizeBitmapForGemini(it, maxDim = 1024) }

            suspend fun runRequest(
                useExplicitImageConfig: Boolean,
                imageOnlyModality: Boolean
            ): Pair<Bitmap?, String?> {
                val modalities = if (imageOnlyModality) {
                    listOf(ResponseModality.IMAGE)
                } else {
                    listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
                }
                val config = if (useExplicitImageConfig && cleanBitmap == null) {
                    generationConfig {
                        responseModalities = modalities
                        imageConfig = ImageConfig.builder()
                            .setAspectRatio(aspectOption.aspectRatio)
                            .setImageSize(ImageSize.SIZE_1K)
                            .build()
                    }
                } else {
                    generationConfig {
                        responseModalities = modalities
                    }
                }
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-nano-banana-2.1",
                    generationConfig = config
                )
                val response = withTimeout(90_000L) {
                    if (cleanBitmap != null) {
                        model.generateContent(
                            content {
                                image(cleanBitmap)
                                text(
                                    "Edit the provided photo according to this instruction and return the edited image: $prompt"
                                )
                            }
                        )
                    } else {
                        model.generateContent(prompt)
                    }
                }
                val firstCandidate = response.candidates.firstOrNull()
                val parts = firstCandidate?.content?.parts.orEmpty()
                val img = parts.filterIsInstance<ImagePart>().firstOrNull()?.image
                val txt = response.text?.trim()?.takeIf { it.isNotBlank() }
                return img to txt
            }

            var resultPair = try {
                runRequest(
                    useExplicitImageConfig = (cleanBitmap == null),
                    imageOnlyModality = (cleanBitmap != null)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: QuotaExceededException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Primary image request failed, retrying minimal IMAGE-only baseline", e)
                runRequest(useExplicitImageConfig = false, imageOnlyModality = true)
            }

            if (resultPair.first == null) {
                Log.w(TAG, "Primary attempt returned no ImagePart, retrying minimal IMAGE-only baseline")
                val retryPair = runCatching {
                    runRequest(useExplicitImageConfig = false, imageOnlyModality = true)
                }.getOrNull()
                if (retryPair?.first != null) {
                    resultPair = retryPair
                }
            }

            val outputBitmap = resultPair.first
            val feedbackText = resultPair.second
            if (outputBitmap != null) {
                Result.success(outputBitmap)
            } else {
                val msg = if (!feedbackText.isNullOrBlank()) {
                    "Görsel oluşturulamadı: $feedbackText"
                } else {
                    "Model bir görsel döndürmedi. Lütfen düzenleme/üretim tarifinizi netleştirip tekrar deneyin."
                }
                Result.failure(Exception(msg))
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    suspend fun generateVideoStoryboard(
        event: DavetimEvent,
        selectedPhotos: List<MemoryItem>,
        styleHint: String = "",
        personalProfile: AiPersonalizationProfile? = null
    ): Result<AiVideoStoryboardResult> {
        val fallback = buildDeterministicVideoStoryboard(event, selectedPhotos)
        return try {
            val prefContext = personalProfile?.toPromptContext().orEmpty()
            val photoLines = selectedPhotos.take(15).joinToString("\n") { mem ->
                "- memoryId=${mem.id} | kategori=${mem.aiCategory} | öneÇıkan=${mem.bestShotFlag} | " +
                    "misafir=${mem.guestName.orEmpty()} | not=${mem.guestMessage.orEmpty()} | özet=${mem.aiSummary.orEmpty()}"
            }
            val prompt = buildString {
                appendLine("Sen DAVETİM'in yaratıcı video yönetmenisin. Yüz tanıma veya kişi kimliklendirmesi YAPMA.")
                if (prefContext.isNotBlank()) appendLine(prefContext)
                appendLine("Etkinlik: ${event.hostNames} • Tür: ${event.eventType} • Başlık: ${event.title}")
                appendLine("Tarih: ${event.eventDate} • Mekân: ${event.venueName}")
                if (styleHint.isNotBlank()) appendLine("Kullanıcı Atmosfer Tercihi: $styleHint")
                appendLine("Seçili Fotoğraflar:")
                appendLine(photoLines)
                append("Her fotoğraf için kısa, duygusal ve sade Türkçe altyazılar ile açılış/kapanış metinleri oluştur.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                videoStoryboardModel.generateContent(prompt)
            }
            val rawJson = response.text ?: return Result.success(fallback)
            val json = JSONObject(rawJson)
            val captionMap = fallback.captionsByMemoryId.toMutableMap()
            val arr = json.optJSONArray("slideCaptions")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("memoryId", "").trim()
                    val cap = obj.optString("caption", "").trim().take(64)
                    if (id.isNotEmpty() && cap.isNotEmpty()) {
                        captionMap[id] = cap
                    }
                }
            }
            Result.success(
                AiVideoStoryboardResult(
                    movieTitle = json.optString("movieTitle", "").trim().ifEmpty { fallback.movieTitle }.take(56),
                    openingSubtitle = json.optString("openingSubtitle", "").trim().ifEmpty { fallback.openingSubtitle }.take(72),
                    closingLine = json.optString("closingLine", "").trim().ifEmpty { fallback.closingLine }.take(80),
                    suggestedThemeKey = json.optString("suggestedThemeKey", "").trim().ifEmpty { fallback.suggestedThemeKey },
                    captionsByMemoryId = captionMap
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Video storyboard AI timed out", e)
                Result.failure(Exception(classifyAiError(e)))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Video storyboard AI failed", e)
            Result.failure(Exception(classifyAiError(e)))
        }
    }

    fun buildDeterministicVideoStoryboard(
        event: DavetimEvent,
        selectedPhotos: List<MemoryItem>
    ): AiVideoStoryboardResult {
        return AiVideoStoryboardResult(
            movieTitle = "${event.hostNames} • ${event.eventType} Anıları",
            openingSubtitle = "Birlikte biriktirilen en güzel kareler",
            closingLine = "Bu güzel günü paylaştığınız için teşekkürler",
            suggestedThemeKey = VideoThemeStyle.ROMANTIC_EDITORIAL.key,
            captionsByMemoryId = Mp4MemoryVideoGenerator.buildDefaultCaptions(event, selectedPhotos)
        )
    }

    private fun normalizeBitmapForGemini(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val maxSide = maxOf(width, height)
        val scaled = if (maxSide > maxDim) {
            val scale = maxDim.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                source,
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        return if (scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, false) ?: scaled
        }
    }
}
