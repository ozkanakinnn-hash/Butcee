// PORT-MANUAL: Firebase AI Logic çağrısı iOS köprüsünde (Swift FirebaseAI SDK); güvenlik yönergesi aynı.
package com.careloop.shared.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careloop.shared.compat.System
import com.careloop.shared.i18n.LocalizedStrings
import com.careloop.shared.model.*
import com.careloop.shared.platform.Host
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

private val SYSTEM_INSTRUCTION =
                "You are CareLoop Assistant, a helpful, empathetic medication and health-tracking companion inside the CareLoop app. " +
                    "Help patients and caregivers understand their medication adherence summaries, organize questions for doctor appointments, " +
                    "and answer general wellness or medication-routine organization questions. " +
                    "Strict safety rules: Never provide a medical diagnosis, prescribe medications, claim a symptom is caused by a medication side effect, or tell users to change or stop prescribed doses. " +
                    "Always remind users to consult a licensed physician or pharmacist for clinical decisions. " +
                    "Always respond concisely and clearly in the language requested by the user prompt."

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

/** Köprüden dönen hata kodu: "quota", "timeout", "network", "transient", "app_check" ya da ham ileti. */
private class AiBridgeException(val code: String) : Exception(code)

class CareLoopAiViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val history = mutableListOf<Pair<String, String>>()
    private var lastFailedPrompt: String? = null
    private var activeJob: Job? = null

    private suspend fun call(model: String, roles: List<String>, texts: List<String>): String {
        val bridge = Host.bridge ?: throw AiBridgeException("unavailable")
        return suspendCancellableCoroutine { c ->
            bridge.aiGenerate(model, SYSTEM_INSTRUCTION, roles, texts) { text, error ->
                if (text != null) c.resume(text) else c.resumeWith(Result.failure(AiBridgeException(error ?: "error")))
            }
        }
    }

    private suspend fun generate(prompt: String): String {
        val roles = history.map { it.first } + "user"
        val texts = history.map { it.second } + prompt
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { call(PRIMARY_MODEL, roles, texts) }
        } catch (e: TimeoutCancellationException) {
            withTimeout(FALLBACK_TIMEOUT_MS) { call(FALLBACK_MODEL, roles, texts) }
        } catch (e: AiBridgeException) {
            if (e.code in setOf("quota", "timeout", "transient")) withTimeout(FALLBACK_TIMEOUT_MS) { call(FALLBACK_MODEL, roles, texts) } else throw e
        }
    }

    private fun formatAiError(e: Throwable, strings: LocalizedStrings?): String {
        fun s(key: String, fallback: String) = strings?.get(key)?.takeIf { it.isNotBlank() } ?: fallback
        return when {
            e is TimeoutCancellationException -> s("ai_error_timeout", "Request timed out. Check your connection and retry.")
            e is AiBridgeException && e.code == "quota" -> s("ai_error_quota_limit", "Daily AI request limit reached. Please try again shortly.")
            e is AiBridgeException && e.code == "network" -> s("offline_sync_banner", "Offline")
            else -> s("error_generic", "AI request failed.")
        }
    }

    private fun run(prompt: String, strings: LocalizedStrings?) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            try {
                val reply = generate(prompt)
                if (reply.isNotBlank()) {
                    history.add("user" to prompt)
                    history.add("model" to reply)
                    _messages.value = _messages.value + AiChatMessage("a_${System.currentTimeMillis()}_${_messages.value.size}", false, reply)
                    lastFailedPrompt = null
                    _uiState.value = AiUiState.Success(reply)
                } else {
                    _uiState.value = AiUiState.Error(strings?.get("error_generic")?.takeIf { it.isNotBlank() } ?: "Model returned an empty response.")
                }
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException && e !is TimeoutCancellationException) throw e
                _uiState.value = AiUiState.Error(formatAiError(e, strings))
            }
        }
    }

    fun sendMessage(userPrompt: String, displayLabel: String = userPrompt, languageCode: String = "en", strings: LocalizedStrings? = null) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty()) return
        if (_uiState.value is AiUiState.Loading || _uiState.value is AiUiState.Streaming) return
        val promptWithLocale = "[Reply in language: $languageCode]\n$trimmed"
        _messages.value = _messages.value + AiChatMessage("u_${System.currentTimeMillis()}_${_messages.value.size}", true, displayLabel.trim())
        lastFailedPrompt = promptWithLocale
        run(promptWithLocale, strings)
    }

    internal fun buildWellnessSummaryPrompt(
        state: CareLoopDashboardState,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        state.activePatient ?: return null
        val perms = state.activePermissions
        val cutoff7d = nowMs - 7L * 24L * 3600_000L

        val contextLines = mutableListOf<String>()
        if (perms.isOwner || perms.canViewMeds) {
            val activeMeds = state.medications.filter { it.active && !it.archived }
            contextLines.add("Active medications count: ${activeMeds.size}")
            val lowStockCount = activeMeds.count { it.stockQuantity <= it.lowStockThreshold }
            contextLines.add("Low stock medications count: $lowStockCount")
        }
        if (perms.isOwner || perms.canViewDoseLogs) {
            val recentLogs = state.doseLogs.filter { it.scheduledEpochMs >= cutoff7d }
            val taken = recentLogs.count { it.status == DoseStatus.TAKEN.value }
            val skipped = recentLogs.count { it.status == DoseStatus.SKIPPED.value }
            val missed = recentLogs.count { it.status == DoseStatus.NOT_CONFIRMED.value }
            contextLines.add("7-day doses -> taken: $taken, skipped: $skipped, not_confirmed: $missed, total: ${recentLogs.size}")
        }
        if (perms.isOwner || perms.canViewVitals) {
            val recentVitals = state.vitals.filter { it.measuredEpochMs >= cutoff7d }
            val thresholdCount = recentVitals.count { it.thresholdExceeded }
            contextLines.add("7-day vital readings: ${recentVitals.size} (threshold notices: $thresholdCount)")

            val recentSymptoms = if (perms.isOwner || perms.canViewSymptoms) {
                state.symptomLogs.filter { it.recordedEpochMs >= cutoff7d }
            } else emptyList()
            if (recentSymptoms.isNotEmpty()) {
                val moods = recentSymptoms.groupingBy { it.mood }.eachCount()
                val symCounts = recentSymptoms.flatMap { it.symptoms }.groupingBy { it }.eachCount()
                contextLines.add("7-day symptom/mood check-ins: ${recentSymptoms.size}, moods=$moods, recordedTags=$symCounts (do NOT interpret medically or claim side effects)")
            }

            val recentRoutines = state.routineLogs.takeLast(7)
            if (recentRoutines.isNotEmpty()) {
                val avgWater = recentRoutines.map { it.waterMl }.average().toInt()
                val avgWalk = recentRoutines.map { it.walkMinutes }.average().toInt()
                contextLines.add("Recent daily routine averages -> water: ${avgWater}ml, movement: ${avgWalk}min")
            }
        }
        if (perms.isOwner || perms.canViewAppointments) {
            val upcomingAppts = state.appointments.count { !it.completed && it.appointmentEpochMs >= nowMs }
            contextLines.add("Upcoming doctor appointments: $upcomingAppts")
        }

        return """
            Provide a supportive, easy-to-read 3-to-5 bullet summary of this CareLoop health-tracking snapshot and 2 practical questions to consider discussing at the next medical visit (do not diagnose or link symptoms to medications):
            ${contextLines.joinToString("\n")}
        """.trimIndent()
    }

    fun requestWellnessSummary(
        state: CareLoopDashboardState,
        strings: LocalizedStrings
    ) {
        val prompt = buildWellnessSummaryPrompt(state) ?: return
        sendMessage(
            userPrompt = prompt,
            displayLabel = strings.get("ai_prompt_summary"),
            languageCode = strings.language.code,
            strings = strings
        )
    }

    fun retryLastFailed(strings: LocalizedStrings? = null) {
        val retryPrompt = lastFailedPrompt ?: return
        if (_uiState.value is AiUiState.Loading || _uiState.value is AiUiState.Streaming) return
        run(retryPrompt, strings)
    }

    fun clearConversation() {
        activeJob?.cancel()
        activeJob = null
        history.clear()
        _messages.value = emptyList()
        lastFailedPrompt = null
        _uiState.value = AiUiState.Idle
    }

    fun resetForSessionSwitch() = clearConversation()
}
