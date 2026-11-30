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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.hardware.ConnectionState
import java.util.Locale

@Composable
fun ObdTestsScreen(
    uiState: DiagnosticUiState,
    onRefreshTests: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isConnected = uiState.hardwareIdentity.connectionState == ConnectionState.CONNECTED

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (!isConnected) {
            item {
                SafetyNoticeCard(text = strings.hardwareRequiredBanner, tone = StatusTone.NEUTRAL)
            }
        }

        item {
            Button(
                onClick = onRefreshTests,
                enabled = isConnected && !uiState.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("refresh_obd_tests_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Query Readiness, Freeze-Frame, Mode 06 & ECU Info")
            }
            if (uiState.isBusy) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        // Mode 09 ECU & Vehicle Information
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("ECU & Vehicle Information (Mode 09)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val info = uiState.ecuInfo
                    if (info == null) {
                        Text("Not queried yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("VIN (0902): ${info.vin ?: "Not reported"}", style = MaterialTheme.typography.labelMedium)
                        Text("OBD Standard (011C): ${info.obdStandard ?: "N/A"}", style = MaterialTheme.typography.bodySmall)
                        Text("Calibration IDs (0904): ${info.calibrationIds.joinToString().ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                        Text("CVN (0906): ${info.cvnList.joinToString().ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                        Text("ECU Names (090A): ${info.ecuNames.joinToString().ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // I/M Readiness Status (Mode 01 PID 01)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("I/M Emissions Readiness (PID 0101)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val readiness = uiState.readinessStatus
                    if (readiness == null) {
                        Text("Readiness monitors not loaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = if (readiness.milOn) "MIL ON" else "MIL OFF",
                                tone = if (readiness.milOn) StatusTone.RED else StatusTone.GREEN
                            )
                            StatusPill(
                                label = if (readiness.isCompressionIgnition) "Diesel / CI" else "Spark / SI",
                                tone = StatusTone.NEUTRAL
                            )
                            StatusPill("DTC Count: ${readiness.dtcCount}", StatusTone.NEUTRAL)
                        }
                        Spacer(Modifier.height(10.dp))
                        readiness.monitors.forEach { m ->
                            val tone = when {
                                !m.supported -> StatusTone.NEUTRAL
                                m.complete -> StatusTone.GREEN
                                else -> StatusTone.AMBER
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(m.name, style = MaterialTheme.typography.bodyMedium)
                                StatusPill(
                                    label = when {
                                        !m.supported -> "Unsupported"
                                        m.complete -> "Ready"
                                        else -> "Incomplete"
                                    },
                                    tone = tone
                                )
                            }
                        }
                    }
                }
            }
        }

        // Freeze-Frame Snapshot (Mode 02)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Freeze-Frame Data (Mode 02)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val ff = uiState.freezeFrame
                    if (ff == null) {
                        Text("No freeze-frame data captured.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Trigger DTC: ${ff.triggerDtc ?: "None"}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        if (ff.values.isEmpty()) {
                            Text("No freeze-frame PIDs stored in ECU.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            ff.values.forEach { (pid, value) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(pid.name, style = MaterialTheme.typography.bodySmall)
                                    Text("${String.format(Locale.US, "%.2f", value)} ${pid.unit}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mode 06 On-Board Monitor Tests
        item {
            Text("On-Board Monitor & O2 Sensor Tests (Mode 05 / Mode 06)", style = MaterialTheme.typography.titleMedium)
        }
        if (uiState.mode06Results.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.FactCheck,
                    title = "No Mode 06 Test Results Loaded",
                    description = "Mode 06 TID/MID & O2 sensor monitor values appear here when supported by the connected ECU."
                )
            }
        } else {
            items(uiState.mode06Results) { test ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(test.testId, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Measured: ${test.measuredValue} (Min ${test.minLimit} .. Max ${test.maxLimit})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (test.passed) "PASS" else "FAIL",
                            tone = if (test.passed) StatusTone.GREEN else StatusTone.RED
                        )
                    }
                }
            }
        }
    }
}
