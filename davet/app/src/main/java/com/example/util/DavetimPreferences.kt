package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AppThemeMode(val storageKey: String, val labelTr: String) {
    SYSTEM("system", "Sistem"),
    LIGHT("light", "Açık"),
    DARK("dark", "Koyu");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

data class AttendedEventSummary(
    val id: String,
    val title: String,
    val eventType: String,
    val hostNames: String,
    val eventDate: String,
    val venueName: String,
    val shareToken: String,
    val coverImageUri: String? = null,
    val joinedAtMillis: Long = System.currentTimeMillis()
)

object DavetimPreferences {
    private const val PREFS_NAME = "davetim_app_prefs"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_ATTENDED_EVENTS = "attended_events_json"

    private val _themeModeFlow = MutableStateFlow<AppThemeMode?>(null)
    private val _attendedEventsFlow = MutableStateFlow<List<AttendedEventSummary>?>(null)

    fun observeThemeMode(context: Context): StateFlow<AppThemeMode> {
        if (_themeModeFlow.value == null) {
            val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.storageKey)
            _themeModeFlow.value = AppThemeMode.fromKey(saved)
        }
        @Suppress("UNCHECKED_CAST")
        return _themeModeFlow as StateFlow<AppThemeMode>
    }

    fun getThemeMode(context: Context): AppThemeMode {
        val current = _themeModeFlow.value
        if (current != null) return current
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.storageKey)
        val resolved = AppThemeMode.fromKey(saved)
        _themeModeFlow.value = resolved
        return resolved
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.storageKey)
            .apply()
        _themeModeFlow.value = mode
    }

    fun getAttendedEvents(context: Context): List<AttendedEventSummary> {
        val cached = _attendedEventsFlow.value
        if (cached != null) return cached
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ATTENDED_EVENTS, null)
        val parsed = decodeAttendedList(raw)
        _attendedEventsFlow.value = parsed
        return parsed
    }

    fun addOrUpdateAttendedEvent(
        context: Context,
        title: String,
        eventType: String,
        hostNames: String,
        eventDate: String,
        venueName: String,
        shareTokenOrLink: String,
        coverImageUri: String? = null
    ): List<AttendedEventSummary> {
        val token = extractShareToken(shareTokenOrLink)
        val current = getAttendedEvents(context)
        val existing = current.firstOrNull { it.shareToken.equals(token, ignoreCase = true) }
        val entry = AttendedEventSummary(
            id = existing?.id ?: "att_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "${hostNames.trim()} $eventType".trim() },
            eventType = eventType.trim().ifBlank { "Düğün" },
            hostNames = hostNames.trim().ifBlank { "Davet Sahibi" },
            eventDate = eventDate.trim().ifBlank { "Belirtilmedi" },
            venueName = venueName.trim().ifBlank { "Etkinlik Mekânı" },
            shareToken = token,
            coverImageUri = coverImageUri ?: existing?.coverImageUri,
            joinedAtMillis = System.currentTimeMillis()
        )
        val updated = listOf(entry) + current.filterNot { it.id == entry.id }
        saveAttendedList(context, updated)
        return updated
    }

    fun removeAttendedEvent(context: Context, attendedId: String): List<AttendedEventSummary> {
        val updated = getAttendedEvents(context).filterNot { it.id == attendedId }
        saveAttendedList(context, updated)
        return updated
    }

    fun extractShareToken(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "dvt_${UUID.randomUUID().toString().take(8)}"
        val afterSlash = trimmed.substringAfterLast("/").substringBefore("?").trim()
        return if (afterSlash.isNotEmpty()) afterSlash else trimmed
    }

    private fun saveAttendedList(context: Context, list: List<AttendedEventSummary>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("eventType", item.eventType)
                    put("hostNames", item.hostNames)
                    put("eventDate", item.eventDate)
                    put("venueName", item.venueName)
                    put("shareToken", item.shareToken)
                    put("coverImageUri", item.coverImageUri ?: "")
                    put("joinedAtMillis", item.joinedAtMillis)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ATTENDED_EVENTS, arr.toString())
            .apply()
        _attendedEventsFlow.value = list
    }

    private fun decodeAttendedList(raw: String?): List<AttendedEventSummary> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val token = obj.optString("shareToken")
                    if (id.isBlank() || token.isBlank()) continue
                    add(
                        AttendedEventSummary(
                            id = id,
                            title = obj.optString("title", "Katıldığım Etkinlik"),
                            eventType = obj.optString("eventType", "Düğün"),
                            hostNames = obj.optString("hostNames", "Davet Sahibi"),
                            eventDate = obj.optString("eventDate", "Yakında"),
                            venueName = obj.optString("venueName", "Etkinlik Mekânı"),
                            shareToken = token,
                            coverImageUri = obj.optString("coverImageUri").takeIf { it.isNotBlank() },
                            joinedAtMillis = obj.optLong("joinedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    // --- INVITATION STUDIO TYPOGRAPHY & ALIGNMENT PREFS ---
    data class InvitationTypographyPrefs(
        val alignment: String = "center", // start, center, end
        val textScale: String = "normal"  // compact, normal, large
    )

    fun getInvitationTypography(context: Context, eventId: String): InvitationTypographyPrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val align = prefs.getString("inv_align_$eventId", "center") ?: "center"
        val scale = prefs.getString("inv_scale_$eventId", "normal") ?: "normal"
        return InvitationTypographyPrefs(alignment = align, textScale = scale)
    }

    fun setInvitationTypography(
        context: Context,
        eventId: String,
        alignment: String,
        textScale: String
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("inv_align_$eventId", alignment)
            .putString("inv_scale_$eventId", textScale)
            .apply()
    }

    // --- CREATE EVENT AUTO-DRAFT SAVE ---
    data class CreateEventDraft(
        val eventType: String = "Düğün",
        val title: String = "",
        val hostNames: String = "",
        val venueName: String = "",
        val address: String = "",
        val invitationMessage: String = "",
        val startTime: String = "19:00",
        val eventProgram: String = ""
    )

    fun saveCreateDraft(context: Context, draft: CreateEventDraft) {
        val obj = JSONObject().apply {
            put("eventType", draft.eventType)
            put("title", draft.title)
            put("hostNames", draft.hostNames)
            put("venueName", draft.venueName)
            put("address", draft.address)
            put("invitationMessage", draft.invitationMessage)
            put("startTime", draft.startTime)
            put("eventProgram", draft.eventProgram)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("create_event_draft_json", obj.toString())
            .apply()
    }

    fun loadCreateDraft(context: Context): CreateEventDraft? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("create_event_draft_json", null)
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            CreateEventDraft(
                eventType = obj.optString("eventType", "Düğün"),
                title = obj.optString("title", ""),
                hostNames = obj.optString("hostNames", ""),
                venueName = obj.optString("venueName", ""),
                address = obj.optString("address", ""),
                invitationMessage = obj.optString("invitationMessage", ""),
                startTime = obj.optString("startTime", "19:00"),
                eventProgram = obj.optString("eventProgram", "")
            )
        }.getOrNull()
    }

    fun clearCreateDraft(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("create_event_draft_json")
            .apply()
    }

    // --- TABLE PLAN CONFIGURATION PER EVENT ---
    data class EventTableConfig(
        val tableNumber: String,
        val label: String,
        val capacity: Int
    )

    fun getEventTables(context: Context, eventId: String): List<EventTableConfig> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("tables_$eventId", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val num = obj.optString("tableNumber").trim()
                        if (num.isNotEmpty()) {
                            add(
                                EventTableConfig(
                                    tableNumber = num,
                                    label = obj.optString("label", "Masa $num"),
                                    capacity = obj.optInt("capacity", 8).coerceIn(1, 50)
                                )
                            )
                        }
                    }
                }
            }.getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
        }
        return listOf(
            EventTableConfig("1", "Masa 1 • Aile", 10),
            EventTableConfig("2", "Masa 2 • Yakın Dostlar", 8),
            EventTableConfig("3", "Masa 3 • Misafirler", 8)
        )
    }

    fun saveEventTables(context: Context, eventId: String, tables: List<EventTableConfig>) {
        val arr = JSONArray()
        tables.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("tableNumber", t.tableNumber)
                    put("label", t.label)
                    put("capacity", t.capacity.coerceIn(1, 50))
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("tables_$eventId", arr.toString())
            .apply()
    }

    // --- APPLIED CONCEPT & DECORATION BRIEF PER EVENT ---
    data class AppliedConceptRecord(
        val conceptTitle: String,
        val paletteHexes: List<String>,
        val tableStyling: String,
        val floralSuggestion: String,
        val lightingMood: String,
        val invitationPaperTip: String,
        val photoBackdropIdea: String
    )

    fun saveAppliedConcept(context: Context, eventId: String, record: AppliedConceptRecord) {
        val obj = JSONObject().apply {
            put("conceptTitle", record.conceptTitle)
            put("paletteHexes", JSONArray(record.paletteHexes))
            put("tableStyling", record.tableStyling)
            put("floralSuggestion", record.floralSuggestion)
            put("lightingMood", record.lightingMood)
            put("invitationPaperTip", record.invitationPaperTip)
            put("photoBackdropIdea", record.photoBackdropIdea)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("applied_concept_$eventId", obj.toString())
            .apply()
    }

    fun getAppliedConcept(context: Context, eventId: String): AppliedConceptRecord? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("applied_concept_$eventId", null)
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("paletteHexes")
            val hexes = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i, "").takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            AppliedConceptRecord(
                conceptTitle = obj.optString("conceptTitle", ""),
                paletteHexes = hexes,
                tableStyling = obj.optString("tableStyling", ""),
                floralSuggestion = obj.optString("floralSuggestion", ""),
                lightingMood = obj.optString("lightingMood", ""),
                invitationPaperTip = obj.optString("invitationPaperTip", ""),
                photoBackdropIdea = obj.optString("photoBackdropIdea", "")
            )
        }.getOrNull()?.takeIf { it.conceptTitle.isNotBlank() }
    }
}

