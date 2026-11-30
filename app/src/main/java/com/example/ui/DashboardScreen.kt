package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocalAppStrings
import com.example.data.DiagnosticSessionEntity
import com.example.hardware.ConnectionState
import com.example.ui.theme.LocalDiagnosticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DashboardTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String,
    val requiresLiveHardware: Boolean = false
)

@Composable
fun DashboardScreen(
    uiState: DiagnosticUiState,
    latestSession: DiagnosticSessionEntity?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val diag = LocalDiagnosticColors.current
    var searchQuery by remember { mutableStateOf("") }

    val tiles = remember(strings) {
        listOf(
            DashboardTile("connect", strings.connectScanner, "BT / BLE / Wi-Fi / USB", Icons.Filled.BluetoothConnected, NavRoutes.HARDWARE),
            DashboardTile("vehicle_info", strings.vehicleInfo, "VIN, Cal ID, CVN", Icons.Filled.DirectionsCar, NavRoutes.OBD_TESTS, true),
            DashboardTile("health_scan", strings.healthScan, "All-System ECU Probe", Icons.Filled.HealthAndSafety, NavRoutes.HEALTH_SCAN, true),
            DashboardTile("read_dtc", strings.readFaultCodes, "Mode 03 / 07 / 0A + Notes", Icons.Filled.ReportProblem, NavRoutes.FAULT_CODES),
            DashboardTile("clear_dtc", strings.clearFaultCodes, "Mode 04 (Guarded)", Icons.Filled.CleaningServices, NavRoutes.FAULT_CODES, true),
            DashboardTile("live_data", strings.liveData, "PIDs, Min/Max/Avg, CSV", Icons.Filled.Speed, NavRoutes.LIVE_DATA, true),
            DashboardTile("graph_live", strings.graphicalLiveData, "Multi-Channel Plot", Icons.Filled.ShowChart, NavRoutes.LIVE_DATA, true),
            DashboardTile("freeze_frame", strings.freezeFrame, "Mode 02 Snapshot", Icons.Filled.AcUnit, NavRoutes.OBD_TESTS, true),
            DashboardTile("im_readiness", strings.imReadiness, "Mode 01 Emissions", Icons.Filled.FactCheck, NavRoutes.OBD_TESTS, true),
            DashboardTile("o2_tests", strings.o2SensorTests, "Mode 05 / O2 Voltage", Icons.Filled.Sensors, NavRoutes.OBD_TESTS, true),
            DashboardTile("obm_tests", strings.onBoardMonitor, "Mode 06 / Mode 08", Icons.Filled.MonitorHeart, NavRoutes.OBD_TESTS, true),
            DashboardTile("ecu_info", strings.ecuInformation, "Mode 09 Identifiers", Icons.Filled.Memory, NavRoutes.OBD_TESTS, true),
            DashboardTile("reports", strings.diagnosticReports, "PDF, Print & WhatsApp", Icons.Filled.PictureAsPdf, NavRoutes.WORKSHOP_RECORDS),
            DashboardTile("scan_history", strings.scanHistory, "Before/After Compare", Icons.Filled.History, NavRoutes.WORKSHOP_RECORDS),
            DashboardTile("garage", strings.vehicleGarage, "Customers & 14+ OEMs", Icons.Filled.DirectionsCar, NavRoutes.VEHICLE_GARAGE),
            DashboardTile("service_rec", strings.serviceRecords, "Jobs, Parts & Reminders", Icons.Filled.Build, NavRoutes.WORKSHOP_RECORDS),
            DashboardTile("advanced", strings.advancedFunctions, "19 Service Modules", Icons.Filled.GraphicEq, NavRoutes.ADVANCED_FUNCTIONS),
            DashboardTile("settings", strings.settings, "Workshop, Theme, മലയാളം", Icons.Filled.Settings, NavRoutes.SETTINGS)
        )
    }

    val filteredTiles = remember(searchQuery, tiles) {
        val q = searchQuery.trim()
        if (q.isEmpty()) tiles
        else tiles.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    val isConnected = uiState.hardwareIdentity.connectionState == ConnectionState.CONNECTED

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Hero Telemetry Banner
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_workshop_banner),
                        contentDescription = "ARUN OBD PRO diagnostic telemetry banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.28f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val (statusText, statusTone) = when (uiState.hardwareIdentity.connectionState) {
                                ConnectionState.CONNECTED -> strings.connected to StatusTone.GREEN
                                ConnectionState.CONNECTING, ConnectionState.IDENTIFYING -> strings.connecting to StatusTone.AMBER
                                ConnectionState.PROPRIETARY_LIMITATION -> strings.proprietaryLock to StatusTone.AMBER
                                ConnectionState.ERROR -> "Error" to StatusTone.RED
                                ConnectionState.DISCONNECTED -> strings.disconnected to StatusTone.NEUTRAL
                            }
                            StatusPill(label = statusText, tone = statusTone)
                        }

                        Spacer(Modifier.height(14.dp))

                        // Live Telemetry Summary Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMiniBox(
                                label = strings.activeVehicle,
                                value = uiState.selectedVehicle?.let {
                                    "${it.modelYear} ${it.manufacturer} ${it.model}"
                                } ?: strings.noVehicleSelected,
                                modifier = Modifier.weight(1.4f)
                            )
                            TelemetryMiniBox(
                                label = strings.batteryVoltage,
                                value = uiState.hardwareIdentity.batteryVoltageVolts?.let {
                                    String.format(Locale.US, "%.2f V", it)
                                } ?: "—",
                                icon = Icons.Filled.BatteryChargingFull,
                                valueColor = if ((uiState.hardwareIdentity.batteryVoltageVolts ?: 12.6) < 11.8)
                                    diag.fault else diag.ok,
                                modifier = Modifier.weight(0.8f)
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMiniBox(
                                label = strings.protocolLabel,
                                value = uiState.hardwareIdentity.activeProtocol,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMiniBox(
                                label = strings.latestSession,
                                value = latestSession?.let {
                                    val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.US)
                                    "${it.jobNumber} (${it.dtcCount} DTC) · ${fmt.format(Date(it.createdAt))}"
                                } ?: strings.noSessionYet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Searchable Menu Filter
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search diagnostic tools, tests, reports…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search menu") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_search_input")
            )
        }

        // Diagnostic Action Tiles
        items(filteredTiles, key = { it.id }) { tile ->
            val hardwareDimmed = tile.requiresLiveHardware && !isConnected
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                border = BorderStroke(
                    1.dp,
                    if (!hardwareDimmed && tile.requiresLiveHardware)
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else
                        MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tile_${tile.id}")
                    .clickable { onNavigate(tile.route) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.title,
                            tint = if (hardwareDimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        if (tile.requiresLiveHardware) {
                            StatusPill(
                                label = if (isConnected) "LIVE" else "OBD",
                                tone = if (isConnected) StatusTone.GREEN else StatusTone.NEUTRAL
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tile.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Safety Disclaimer Footer
        item(span = { GridItemSpan(maxLineSpan) }) {
            SafetyNoticeCard(text = strings.safetyBanner, tone = StatusTone.AMBER)
        }
    }
}

@Composable
private fun TelemetryMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = valueColor, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
