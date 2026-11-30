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
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.PlayArrow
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
import com.example.plugins.EcuScanStatus

@Composable
fun HealthScanScreen(
    uiState: DiagnosticUiState,
    onRunHealthScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isConnected = uiState.hardwareIdentity.connectionState == ConnectionState.CONNECTED
    val summary = uiState.healthScanSummary

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            SafetyNoticeCard(text = strings.safetyBanner, tone = StatusTone.AMBER)
        }

        if (!isConnected) {
            item {
                SafetyNoticeCard(text = strings.hardwareRequiredBanner, tone = StatusTone.NEUTRAL)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("All-System ECU Health Scan", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Probes Engine, Transmission, ABS, SRS, BCM, Cluster, HVAC, EPS, TPMS, 4WD, and Parking Assistance only where ISO 15765 CAN and protocol permissions allow. Unreachable modules are explicitly listed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRunHealthScan,
                        enabled = isConnected && !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_health_scan_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Run All-System Health Scan")
                    }
                    if (uiState.isBusy) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (summary != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.accessibleCount}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text("Accessible ECUs", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.inaccessibleCount}", style = MaterialTheme.typography.headlineMedium)
                            Text("Inaccessible", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.totalDtcsFound}", style = MaterialTheme.typography.headlineMedium)
                            Text("Total DTCs", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            items(summary.results) { res ->
                val tone = when (res.status) {
                    EcuScanStatus.ACCESSIBLE_OK -> StatusTone.GREEN
                    EcuScanStatus.ACCESSIBLE_FAULTS -> StatusTone.RED
                    EcuScanStatus.REQUIRES_OEM_PROTOCOL -> StatusTone.AMBER
                    EcuScanStatus.INACCESSIBLE_NO_RESPONSE -> StatusTone.NEUTRAL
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
                                text = res.system.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(label = res.status.label, tone = tone)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "CAN ID: ${res.ecuAddress} · ${res.notes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (res.dtcCodes.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "DTCs: ${res.dtcCodes.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.HealthAndSafety,
                    title = "No Health Scan Results Yet",
                    description = "Connect a compatible OBD-II CAN scanner and run a scan to inspect accessible control modules."
                )
            }
        }
    }
}
