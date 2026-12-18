package com.careloop.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.careloop.shared.i18n.LocalStrings
import com.careloop.shared.platform.PlatformActions
import com.careloop.shared.platform.PlusStore
import com.careloop.shared.platform.PurchaseOutcome
import kotlinx.coroutines.launch

object PlusLinks {
    const val TERMS = "https://www.apple.com/legal/internet-services/itunes/dev/stdeula/"
    const val PRIVACY = "https://ozkanakinnn-hash.github.io/Butcee/careloop/gizlilik.html"
    const val MANAGE = "https://apps.apple.com/account/subscriptions"
}

/** CareLoop Plus satın alma ekranı. Misafir kullanıcıya yalnızca giriş gerektiğini söyler. */
@Composable
fun PlusPaywallDialog(isGuest: Boolean, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val products by PlusStore.products.collectAsState()
    val isPlus by PlusStore.isPlus.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isGuest) {
        if (!isGuest && PlusStore.products.value.isEmpty()) {
            runCatching { PlusStore.loadProducts() }
            loadFailed = PlusStore.products.value.isEmpty()
        }
    }
    LaunchedEffect(isPlus) { if (isPlus && message == null) message = strings.get("plus_active") }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.94f).padding(vertical = 24.dp).testTag("plus_paywall")
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text(strings.get("plus_title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Text(strings.get("plus_subtitle"), style = MaterialTheme.typography.bodyMedium)
                listOf("plus_feat_family", "plus_feat_profiles", "plus_feat_pdf", "plus_feat_ai").forEach { key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.get(key), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(strings.get("plus_free_note"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                when {
                    isGuest -> Text(strings.get("plus_guest"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    isPlus -> {
                        Text(strings.get("plus_active"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { PlatformActions.openUrl(PlusLinks.MANAGE) }, modifier = Modifier.fillMaxWidth()) {
                            Text(strings.get("plus_manage"))
                        }
                    }
                    products.isEmpty() && !loadFailed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.get("plus_loading"))
                    }
                    products.isEmpty() -> Text(strings.get("plus_unavailable"), color = MaterialTheme.colorScheme.error)
                    else -> products.forEach { p ->
                        val yearly = p.period == "year"
                        val priceLine = p.displayPrice + " " + strings.get(if (yearly) "plus_per_year" else "plus_per_month")
                        Button(
                            enabled = !busy,
                            onClick = {
                                busy = true; message = null
                                scope.launch {
                                    val r = PlusStore.purchase(p.id)
                                    message = when (r) {
                                        PurchaseOutcome.Success -> strings.get("plus_success")
                                        PurchaseOutcome.Pending -> strings.get("plus_pending")
                                        PurchaseOutcome.Cancelled -> null
                                        is PurchaseOutcome.Failed -> strings.get("plus_failed")
                                    }
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(if (yearly) "plus_buy_yearly" else "plus_buy_monthly")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.get(if (yearly) "plus_yearly" else "plus_monthly") + " · " + priceLine, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                if (p.trialDays > 0) {
                                    Text(strings.get("plus_trial_then", p.trialDays, priceLine), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }

                if (busy) CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }

                if (!isGuest && !isPlus) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true; message = null
                            scope.launch {
                                val ok = runCatching { PlusStore.refreshEntitlements(sync = true) }.getOrDefault(false)
                                message = strings.get(if (ok) "plus_restore_ok" else "plus_restore_none")
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("plus_restore")
                    ) { Text(strings.get("plus_restore")) }
                }

                Text(strings.get("plus_legal"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { PlatformActions.openUrl(PlusLinks.TERMS) }) { Text(strings.get("plus_terms"), style = MaterialTheme.typography.labelMedium) }
                    TextButton(onClick = { PlatformActions.openUrl(PlusLinks.PRIVACY) }) { Text(strings.get("plus_privacy"), style = MaterialTheme.typography.labelMedium) }
                }
                TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth().testTag("plus_close")) {
                    Text(strings.get("close"))
                }
            }
        }
    }
}
