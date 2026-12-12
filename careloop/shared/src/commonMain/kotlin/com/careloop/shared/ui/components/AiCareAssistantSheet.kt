package com.careloop.shared.ui.components

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCareAssistantSheet(
    aiViewModel: CareLoopAiViewModel,
    dashboardState: CareLoopDashboardState,
    uiMode: UiMode = UiMode.STANDARD,
    aiConsentAccepted: Boolean = true,
    onAcceptAiConsent: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (uiMode == UiMode.CHILD) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var draftPrompt by rememberSaveable { mutableStateOf("") }

    val isBusy = uiState is AiUiState.Loading || uiState is AiUiState.Streaming

    LaunchedEffect(messages.size, uiState) {
        val total = messages.size + if (uiState is AiUiState.Streaming || uiState is AiUiState.Loading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("ai_assistant_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = strings.get("ai_assistant_title"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.get("ai_assistant_subtitle"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { aiViewModel.clearConversation() },
                        modifier = Modifier.size(48.dp).testTag("ai_clear_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = strings.get("ai_clear_chat"))
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("ai_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = strings.get("cancel"))
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.mintContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.get("ai_assistant_disclaimer"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (!aiConsentAccepted) {
                CareLoopCard(
                    containerColor = ext.mintContainer,
                    modifier = Modifier.fillMaxWidth().testTag("ai_consent_card")
                ) {
                    Text(
                        text = strings.get("ai_consent_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.get("ai_consent_body"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onAcceptAiConsent,
                        shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SoftCareMetrics.buttonMinHeight(uiMode))
                            .testTag("ai_consent_accept_button")
                    ) {
                        Text(strings.get("ai_consent_accept"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                return@Column
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = {
                        if (!isBusy) aiViewModel.requestWellnessSummary(dashboardState, strings)
                    },
                    label = { Text(strings.get("ai_prompt_summary")) },
                    modifier = Modifier.testTag("ai_chip_summary")
                )
                AssistChip(
                    onClick = {
                        if (!isBusy) {
                            val label = strings.get("ai_prompt_routine_tips")
                            aiViewModel.sendMessage(
                                userPrompt = label,
                                displayLabel = label,
                                languageCode = strings.language.code,
                                strings = strings
                            )
                        }
                    },
                    label = { Text(strings.get("ai_prompt_routine_tips")) },
                    modifier = Modifier.testTag("ai_chip_routine")
                )
                AssistChip(
                    onClick = {
                        if (!isBusy) {
                            val label = strings.get("ai_prompt_doctor_questions")
                            aiViewModel.sendMessage(
                                userPrompt = label,
                                displayLabel = label,
                                languageCode = strings.language.code,
                                strings = strings
                            )
                        }
                    },
                    label = { Text(strings.get("ai_prompt_doctor_questions")) },
                    modifier = Modifier.testTag("ai_chip_doctor")
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (msg.isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                when (val s = uiState) {
                    is AiUiState.Loading -> {
                        item(key = "ai_loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = strings.get("ai_thinking_label"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    is AiUiState.Streaming -> {
                        item(key = "ai_streaming") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(0.88f)
                            ) {
                                Text(
                                    text = s.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    is AiUiState.Error -> {
                        item(key = "ai_error") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth().testTag("ai_error_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = s.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { aiViewModel.retryLastFailed(strings) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("ai_retry_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text(strings.get("ai_retry_button"))
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftPrompt,
                    onValueChange = { draftPrompt = it },
                    placeholder = { Text(strings.get("ai_input_placeholder")) },
                    enabled = !isBusy,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                FilledIconButton(
                    onClick = {
                        val toSend = draftPrompt.trim()
                        if (toSend.isNotEmpty() && !isBusy) {
                            draftPrompt = ""
                            aiViewModel.sendMessage(
                                userPrompt = toSend,
                                displayLabel = toSend,
                                languageCode = strings.language.code,
                                strings = strings
                            )
                        }
                    },
                    enabled = draftPrompt.isNotBlank() && !isBusy,
                    modifier = Modifier.size(52.dp).testTag("ai_send_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.get("ai_send_button")
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
