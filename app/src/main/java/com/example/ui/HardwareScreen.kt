package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.DiagnosticLogEntry
import com.example.core.LocalAppStrings
import com.example.core.LogLevel
import com.example.hardware.CompatibilityStatus
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionType
import com.example.hardware.DiscoveredDevice
import com.example.ui.theme.LocalDiagnosticColors

@Composable
fun HardwareScreen(
    uiState: DiagnosticUiState,
    discoveredDevices: List<DiscoveredDevice>,
    logs: List<DiagnosticLogEntry>,
    wifiHost: String,
    wifiPort: Int,
    onRefreshDevices: (hasBtConnect: Boolean, hasBleScan: Boolean) -> Unit,
    onConnectDevice: (DiscoveredDevice) -> Unit,
    onRunConnectionTest: () -> Unit,
    onDisconnect: () -> Unit,
    onUpdateWifiEndpoint: (String, Int) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val diag = LocalDiagnosticColors.current

    var hostInput by remember(wifiHost) { mutableStateOf(wifiHost) }
    var portInput by remember(wifiPort) { mutableStateOf(wifiPort.toString()) }

    fun checkPermissions(): Pair<Boolean, Boolean> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val connectOk = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            val scanOk = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            connectOk to scanOk
        } else {
            val btOk = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
            val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            btOk to locOk
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val (conn, scan) = checkPermissions()
        onRefreshDevices(conn, scan)
    }

    LaunchedEffect(Unit) {
        val (conn, scan) = checkPermissions()
        onRefreshDevices(conn, scan)
    }

    val identity = uiState.hardwareIdentity

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (uiState.isBusy || uiState.isScanningHardware) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (uiState.busyMessage.isNotBlank()) {
                    Text(
                        text = uiState.busyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Hardware Identification Card (Section 2)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hardware Identification", style = MaterialTheme.typography.titleMedium)
                        val tone = when (identity.connectionState) {
                            ConnectionState.CONNECTED -> StatusTone.GREEN
                            ConnectionState.PROPRIETARY_LIMITATION, ConnectionState.CONNECTING, ConnectionState.IDENTIFYING -> StatusTone.AMBER
                            ConnectionState.ERROR -> StatusTone.RED
                            ConnectionState.DISCONNECTED -> StatusTone.NEUTRAL
                        }
                        StatusPill(identity.connectionState.name, tone)
                    }
                    Spacer(Modifier.height(10.dp))
                    InfoRow("Scanner Manufacturer", identity.manufacturer)
                    InfoRow("Scanner Model", identity.model)
                    InfoRow("Hardware ID / Address", identity.hardwareId)
                    InfoRow("Firmware Version", identity.firmwareVersion)
                    InfoRow("Adapter Family", identity.adapterFamily.label)
                    InfoRow("Connection Type", identity.connectionType?.label ?: "None")
                    InfoRow("Active Protocol", identity.activeProtocol)
                    InfoRow(
                        "Supported Protocols",
                        if (identity.supportedProtocols.isEmpty()) "Pending verification"
                        else identity.supportedProtocols.joinToString(", ")
                    )
                    InfoRow(
                        "Capabilities",
                        buildList {
                            if (identity.capabilities.standardObd2Supported) add("OBD-II")
                            if (identity.capabilities.can11BitSupported) add("CAN 11-bit")
                            if (identity.capabilities.can29BitSupported) add("CAN 29-bit")
                            if (identity.capabilities.highSpeedStnCommands) add("STN High-Speed")
                            if (identity.capabilities.proprietaryThinkCarProtocol) add("THINKCAR Dongle")
                        }.joinToString(" · ").ifBlank { "None detected" }
                    )

                    identity.limitationMessage?.let { msg ->
                        Spacer(Modifier.height(10.dp))
                        SafetyNoticeCard(
                            text = msg,
                            tone = if (identity.connectionState == ConnectionState.ERROR) StatusTone.RED else StatusTone.AMBER
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunConnectionTest,
                            enabled = identity.connectionState == ConnectionState.CONNECTED && !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_connection_test_button")
                        ) {
                            Icon(Icons.Filled.NetworkCheck, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.runConnectionTest)
                        }
                        OutlinedButton(
                            onClick = onDisconnect,
                            enabled = identity.connectionState != ConnectionState.DISCONNECTED,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = diag.fault),
                            modifier = Modifier.testTag("disconnect_scanner_button")
                        ) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.disconnect)
                        }
                    }
                }
            }
        }

        // Discovery & Wi-Fi Configuration
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Discover Adapters", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = {
                                val (conn, scan) = checkPermissions()
                                if (!conn || !scan) {
                                    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                                    } else {
                                        arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                    permLauncher.launch(perms)
                                } else {
                                    onRefreshDevices(conn, scan)
                                }
                            },
                            modifier = Modifier.testTag("scan_adapters_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.scanDevices)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("Wi-Fi OBD IP") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        OutlinedButton(
                            onClick = {
                                val port = portInput.toIntOrNull() ?: 35000
                                onUpdateWifiEndpoint(hostInput, port)
                                val (conn, scan) = checkPermissions()
                                onRefreshDevices(conn, scan)
                            }
                        ) {
                            Text("Set")
                        }
                    }
                }
            }
        }

        // Discovered Hardware List
        items(discoveredDevices, key = { it.id }) { dev ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        val icon = when (dev.connectionType) {
                            ConnectionType.BLUETOOTH_CLASSIC -> Icons.Filled.Bluetooth
                            ConnectionType.BLE -> Icons.Filled.BluetoothSearching
                            ConnectionType.WIFI_TCP -> Icons.Filled.Wifi
                            ConnectionType.USB_OTG -> Icons.Filled.Usb
                        }
                        Icon(icon, contentDescription = dev.connectionType.label, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(dev.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${dev.connectionType.label} · ${dev.address}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (dev.isThinkCarHint) {
                                Text(
                                    "THINKCAR / Launch hardware detected — will verify protocol",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diag.warn
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onConnectDevice(dev) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.testTag("connect_device_${dev.id}")
                    ) {
                        Text("Connect")
                    }
                }
            }
        }

        // Hardware Compatibility Report (Section 14)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Compatibility Matrix", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    uiState.compatibilityReport.forEach { item ->
                        val tone = when (item.status) {
                            CompatibilityStatus.AVAILABLE -> StatusTone.GREEN
                            CompatibilityStatus.REQUIRES_OEM_AUTH -> StatusTone.AMBER
                            CompatibilityStatus.UNAVAILABLE -> StatusTone.RED
                            CompatibilityStatus.UNTESTED -> StatusTone.NEUTRAL
                        }
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.featureName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                StatusPill(item.status.name, tone)
                            }
                            Text(item.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Connection & Initialization Logs
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Cable, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Connection & Protocol Logs", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = onClearLogs) { Text("Clear") }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (logs.isEmpty()) {
                        Text("No adapter frames logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        logs.takeLast(40).reversed().forEach { entry ->
                            val color = when (entry.level) {
                                LogLevel.ERROR -> diag.fault
                                LogLevel.WARN -> diag.warn
                                LogLevel.TX -> MaterialTheme.colorScheme.primary
                                LogLevel.RX -> diag.ok
                                LogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                text = "[${entry.timestamp}] ${entry.level.name}/${entry.tag}: ${entry.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = color,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.56f)
        )
    }
}
