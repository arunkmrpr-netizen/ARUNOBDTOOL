package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.hardware.ConnectionState
import com.example.livedata.LiveDataState
import com.example.livedata.LivePidStats
import java.util.Locale

private val CHART_SERIES_COLORS = listOf(
    Color(0xFF00D2FF),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFFA78BFA)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveDataScreen(
    uiState: DiagnosticUiState,
    liveState: LiveDataState,
    onToggleStreaming: () -> Unit,
    onTogglePid: (String) -> Unit,
    onSetRefreshHz: (Int) -> Unit,
    onResetStats: () -> Unit,
    onExportCsv: () -> Unit,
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

        // Stream Controls & Refresh Rate
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleStreaming,
                            enabled = isConnected,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_live_stream_button")
                        ) {
                            Icon(
                                if (liveState.isStreaming) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (liveState.isStreaming) "Pause Stream" else "Start Live Stream")
                        }
                        OutlinedButton(onClick = onResetStats) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = "Reset min max average")
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier.testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportCsv)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Polling Rate: ${liveState.refreshHz} Hz (hardware-limited by adapter & vehicle bus)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = liveState.refreshHz.toFloat(),
                        onValueChange = { onSetRefreshHz(it.toInt()) },
                        valueRange = 1f..10f,
                        steps = 8
                    )
                }
            }
        }

        // Graphical Live Data Canvas (Multi-Parameter Plot)
        val activeStats = liveState.supportedPids
            .filter { it.pidHex in liveState.selectedPidHexes }
            .mapNotNull { liveState.statsByPid[it.pidHex] }

        item {
            LiveTelemetryChartCard(seriesList = activeStats)
        }

        // Multi-Parameter Selector Chips
        if (liveState.supportedPids.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Supported Vehicle PIDs (${liveState.supportedPids.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            liveState.supportedPids.forEach { pid ->
                                val selected = pid.pidHex in liveState.selectedPidHexes
                                FilterChip(
                                    selected = selected,
                                    onClick = { onTogglePid(pid.pidHex) },
                                    label = { Text("${pid.shortLabel} (${pid.pidHex})") }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Speed,
                    title = "No Supported PIDs Discovered Yet",
                    description = "Only parameters confirmed by the vehicle's Mode 01 PID bitmask (0100/0120/0140) are shown once connected."
                )
            }
        }

        // Real-Time Numerical Values with Min / Max / Avg
        items(activeStats, key = { it.pid.pidHex }) { stat ->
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
                            Text(stat.pid.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("PID 01${stat.pid.pidHex}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = stat.current?.let {
                                "${String.format(Locale.US, "%.2f", it)} ${stat.pid.unit}"
                            } ?: "— ${stat.pid.unit}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("MIN: ${stat.min?.let { String.format(Locale.US, "%.1f", it) } ?: "—"}", style = MaterialTheme.typography.labelSmall)
                        Text("AVG: ${stat.average?.let { String.format(Locale.US, "%.1f", it) } ?: "—"}", style = MaterialTheme.typography.labelSmall)
                        Text("MAX: ${stat.max?.let { String.format(Locale.US, "%.1f", it) } ?: "—"}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Clearly marked unavailable parameters
        if (liveState.unavailablePids.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Unavailable / Unverified Parameters", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = liveState.unavailablePids.joinToString(" · ") { "${it.shortLabel} (01${it.pidHex})" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTelemetryChartCard(seriesList: List<LivePidStats>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Graphical Live Telemetry (Normalized 0–100% Scale)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                val w = size.width
                val h = size.height
                // Grid lines
                for (i in 0..4) {
                    val y = h * (i / 4f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }

                seriesList.take(5).forEachIndexed { idx, stat ->
                    val pts = stat.history
                    if (pts.size < 2) return@forEachIndexed
                    val minR = stat.pid.minRange
                    val span = (stat.pid.maxRange - minR).coerceAtLeast(1.0)
                    val color = CHART_SERIES_COLORS[idx % CHART_SERIES_COLORS.size]
                    val path = Path()
                    pts.forEachIndexed { pIdx, value ->
                        val x = (pIdx.toFloat() / (pts.size - 1).coerceAtLeast(1)) * w
                        val norm = ((value - minR) / span).coerceIn(0.0, 1.0).toFloat()
                        val y = h - (norm * h)
                        if (pIdx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = color, style = Stroke(width = 4f, cap = StrokeCap.Round))
                }
            }
            if (seriesList.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    seriesList.take(5).forEachIndexed { idx, stat ->
                        Text(
                            text = "● ${stat.pid.shortLabel}",
                            color = CHART_SERIES_COLORS[idx % CHART_SERIES_COLORS.size],
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
