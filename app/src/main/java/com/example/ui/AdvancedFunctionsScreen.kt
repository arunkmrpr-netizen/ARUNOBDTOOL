package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.plugins.AdvancedAvailability
import com.example.plugins.AdvancedFunctionState
import com.example.plugins.AdvancedFunctionsEngine

@Composable
fun AdvancedFunctionsScreen(
    uiState: DiagnosticUiState,
    onNavigateToHealthScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selectedModule by remember { mutableStateOf<AdvancedFunctionState?>(null) }

    val states = remember(uiState.hardwareIdentity) {
        AdvancedFunctionsEngine.evaluateModules(uiState.hardwareIdentity)
    }

    val filtered = remember(search, states) {
        val q = search.trim()
        if (q.isEmpty()) states
        else states.filter {
            it.module.title.contains(q, true) ||
                it.module.category.label.contains(q, true) ||
                it.module.description.contains(q, true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            SafetyNoticeCard(
                text = "OEM Security & Safety Gate: Functions requiring seed-key authorization, SGW/SFD tokens, or proprietary THINKCAR protocols remain locked unless an authorized hardware/OEM interface is verified. ECU flashing is disabled.",
                tone = StatusTone.AMBER
            )
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search advanced service functions…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advanced_search_input")
            )
        }

        items(filtered, key = { it.module.id }) { item ->
            val tone = when (item.availability) {
                AdvancedAvailability.READY_STANDARD_CAN -> StatusTone.GREEN
                AdvancedAvailability.LOCKED_OEM_SECURITY -> StatusTone.AMBER
                AdvancedAvailability.UNAVAILABLE_NO_HARDWARE -> StatusTone.NEUTRAL
            }
            val pillLabel = when (item.availability) {
                AdvancedAvailability.READY_STANDARD_CAN -> "READY"
                AdvancedAvailability.LOCKED_OEM_SECURITY -> "OEM AUTH REQ"
                AdvancedAvailability.UNAVAILABLE_NO_HARDWARE -> "NO HARDWARE"
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.module.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(item.module.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        StatusPill(pillLabel, tone)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(item.module.description, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(item.statusReason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { selectedModule = item },
                        enabled = item.availability == AdvancedAvailability.READY_STANDARD_CAN,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (item.availability == AdvancedAvailability.READY_STANDARD_CAN)
                                "Open ${item.module.title}"
                            else
                                "Locked — Check Hardware / OEM Auth"
                        )
                    }
                }
            }
        }
    }

    selectedModule?.let { mod ->
        AlertDialog(
            onDismissRequest = { selectedModule = null },
            title = { Text(mod.module.title) },
            text = {
                Column {
                    Text(mod.module.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Safety Notice: ${mod.module.safetyWarning}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    selectedModule = null
                    onNavigateToHealthScan()
                }) {
                    Text("Probe via Health Scan")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedModule = null }) { Text("Close") }
            }
        )
    }
}
