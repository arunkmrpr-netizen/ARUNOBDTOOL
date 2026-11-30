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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.dtc.DtcDatabase
import com.example.dtc.DtcSeverity
import com.example.hardware.ConnectionState
import com.example.ui.theme.LocalDiagnosticColors

@Composable
fun FaultCodesScreen(
    uiState: DiagnosticUiState,
    defaultTechnician: String,
    onReadDtcs: () -> Unit,
    onClearDtcs: () -> Unit,
    onUpdateDtcNote: (Int, String) -> Unit,
    onSaveSession: (job: String, tech: String, phase: String, complaint: String, findings: String, repairs: String, parts: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val diag = LocalDiagnosticColors.current
    val isConnected = uiState.hardwareIdentity.connectionState == ConnectionState.CONNECTED

    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Vehicle DTCs (${uiState.dtcs.size})") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Offline DTC Lookup") })
        }

        if (activeTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onReadDtcs,
                            enabled = isConnected && !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("read_dtcs_button")
                        ) {
                            Icon(Icons.Filled.ReportProblem, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.readFaultCodes)
                        }
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            enabled = isConnected && !uiState.isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = diag.fault),
                            modifier = Modifier.testTag("clear_dtcs_button")
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                    if (uiState.isBusy) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter retrieved DTCs…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.testTag("save_dtc_session_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }

                val filtered = uiState.dtcs.mapIndexed { idx, item -> idx to item }.filter { (_, item) ->
                    val q = searchQuery.trim()
                    q.isEmpty() || item.raw.code.contains(q, true) || item.definition.description.contains(q, true)
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.ReportProblem,
                            title = if (isConnected) "No Trouble Codes Loaded" else "Scanner Not Connected",
                            description = if (isConnected) "Tap 'Read Fault Codes' to query Stored (03), Pending (07), and Permanent (0A) DTCs."
                            else strings.hardwareRequiredBanner
                        )
                    }
                } else {
                    itemsIndexed(filtered, key = { _, pair -> "${pair.first}_${pair.second.raw.code}_${pair.second.raw.category}" }) { _, (origIdx, item) ->
                        val tone = when (item.definition.severity) {
                            DtcSeverity.CRITICAL -> StatusTone.RED
                            DtcSeverity.MODERATE -> StatusTone.AMBER
                            DtcSeverity.ADVISORY -> StatusTone.NEUTRAL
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
                                    Text(
                                        text = "${item.raw.code} · ECU ${item.raw.ecuId}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(item.raw.category.label, tone)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(item.definition.description, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "System: ${item.definition.system} · Possible Causes: ${item.definition.possibleCauses}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = item.technicianNote,
                                    onValueChange = { onUpdateDtcNote(origIdx, it) },
                                    label = { Text("Technician Note for ${item.raw.code}") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Offline DTC Lookup Database
            val results = remember(searchQuery) { DtcDatabase.search(searchQuery) }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search DTC by code (e.g. P0300) or symptom") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dtc_lookup_search_input")
                    )
                }
                items(results, key = { it.code }) { def ->
                    val tone = when (def.severity) {
                        DtcSeverity.CRITICAL -> StatusTone.RED
                        DtcSeverity.MODERATE -> StatusTone.AMBER
                        DtcSeverity.ADVISORY -> StatusTone.NEUTRAL
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(def.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusPill(def.system, tone)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(def.description, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(2.dp))
                            Text("Common causes: ${def.possibleCauses}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearWarningTitle) },
            text = { Text(strings.clearWarningBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearDtcs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = diag.fault)
                ) { Text("Confirm Mode 04 Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveDialog) {
        SaveSessionDialog(
            defaultTechnician = defaultTechnician,
            onDismiss = { showSaveDialog = false },
            onConfirm = { job, tech, phase, complaint, findings, repairs, parts ->
                showSaveDialog = false
                onSaveSession(job, tech, phase, complaint, findings, repairs, parts)
            }
        )
    }
}

@Composable
fun SaveSessionDialog(
    defaultTechnician: String,
    onDismiss: () -> Unit,
    onConfirm: (job: String, tech: String, phase: String, complaint: String, findings: String, repairs: String, parts: String) -> Unit
) {
    var jobNumber by remember { mutableStateOf("JOB-${(1000..9999).random()}") }
    var tech by remember { mutableStateOf(defaultTechnician) }
    var phase by remember { mutableStateOf("BEFORE_REPAIR") }
    var complaint by remember { mutableStateOf("") }
    var findings by remember { mutableStateOf("") }
    var repairs by remember { mutableStateOf("") }
    var parts by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Diagnostic Session") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = jobNumber, onValueChange = { jobNumber = it }, label = { Text("Diagnostic Job #") }, singleLine = true)
                }
                item {
                    OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("Technician Name") }, singleLine = true)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BEFORE_REPAIR", "AFTER_REPAIR", "STANDARD").forEach { p ->
                            OutlinedButton(onClick = { phase = p }) {
                                Text(if (phase == p) "✓ $p" else p, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(value = complaint, onValueChange = { complaint = it }, label = { Text("Customer Complaint") })
                }
                item {
                    OutlinedTextField(value = findings, onValueChange = { findings = it }, label = { Text("Technician Findings") })
                }
                item {
                    OutlinedTextField(value = repairs, onValueChange = { repairs = it }, label = { Text("Recommended Repairs") })
                }
                item {
                    OutlinedTextField(value = parts, onValueChange = { parts = it }, label = { Text("Parts & Labour Notes") })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(jobNumber, tech, phase, complaint, findings, repairs, parts) }) {
                Text("Save Session")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
