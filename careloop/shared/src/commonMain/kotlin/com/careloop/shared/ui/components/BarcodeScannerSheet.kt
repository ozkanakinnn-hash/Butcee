// PORT-MANUAL: kamera iOS köprüsünde (AVFoundation).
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerSheet(
    uiMode: UiMode = UiMode.STANDARD,
    onResult: (ParsedBarcodePayload) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val btnHeight = SoftCareMetrics.buttonMinHeight(uiMode)
    var manualCode by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("barcode_scanner_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = strings.get("barcode_scan_title"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("barcode_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = strings.get("cancel"))
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.mintContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.get("barcode_no_drug_lookup_notice"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
            FilledTonalButton(
                onClick = {
                    val bridge = Host.bridge
                    if (bridge == null) {
                        statusMessage = strings.get("barcode_not_detected")
                    } else {
                        bridge.scanBarcode { raw, format ->
                            val parsed = raw?.let { BarcodeGs1Parser.parse(it, format ?: "BARCODE") }
                            if (parsed != null) onResult(parsed) else statusMessage = strings.get("barcode_camera_denied_fallback")
                        }
                    }
                },
                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = btnHeight).testTag("barcode_grant_camera_button")
            ) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.get("barcode_enable_camera"))
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = strings.get("barcode_manual_entry_title"),
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    placeholder = { Text("8699... / (01)...(17)...(10)...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("barcode_manual_input")
                )
                FilledTonalButton(
                    onClick = {
                        val parsed = BarcodeGs1Parser.parse(manualCode, "MANUAL")
                        if (parsed != null) {
                            onResult(parsed)
                        } else {
                            statusMessage = strings.get("barcode_not_detected")
                        }
                    },
                    enabled = manualCode.isNotBlank(),
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier
                        .heightIn(min = btnHeight)
                        .testTag("barcode_manual_apply_button")
                ) {
                    Text(strings.get("save"))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

