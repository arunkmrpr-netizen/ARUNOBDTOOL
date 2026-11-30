package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLanguage
import com.example.core.EnglishStrings
import com.example.core.LocalAppStrings
import com.example.core.MalayalamStrings
import com.example.ui.theme.ArunObdProTheme

object NavRoutes {
    const val DASHBOARD = "dashboard"
    const val HARDWARE = "hardware"
    const val HEALTH_SCAN = "health_scan"
    const val FAULT_CODES = "fault_codes"
    const val LIVE_DATA = "live_data"
    const val OBD_TESTS = "obd_tests"
    const val ADVANCED_FUNCTIONS = "advanced_functions"
    const val VEHICLE_GARAGE = "vehicle_garage"
    const val WORKSHOP_RECORDS = "workshop_records"
    const val SETTINGS = "settings"
}

private data class TopLevelNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun ArunObdApp(viewModel: DiagnosticViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val discoveredDevices by viewModel.discoveredDevices.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val serviceRecords by viewModel.serviceRecords.collectAsStateWithLifecycle()
    val reminders by viewModel.serviceReminders.collectAsStateWithLifecycle()
    val workshopSettings by viewModel.workshopSettings.collectAsStateWithLifecycle()
    val liveState by viewModel.liveDataState.collectAsStateWithLifecycle()

    val strings = if (prefs.language == AppLanguage.MALAYALAM) MalayalamStrings else EnglishStrings

    ArunObdProTheme(themeMode = prefs.themeMode) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            val navController = rememberNavController()
            val backEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backEntry?.destination?.route ?: NavRoutes.DASHBOARD
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(uiState.statusBannerMessage) {
                val msg = uiState.statusBannerMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearBanner()
                }
            }

            val topLevelItems = remember(strings) {
                listOf(
                    TopLevelNavItem(NavRoutes.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard),
                    TopLevelNavItem(NavRoutes.HARDWARE, strings.navScanner, Icons.Filled.BluetoothConnected),
                    TopLevelNavItem(NavRoutes.FAULT_CODES, strings.navDiagnostics, Icons.Filled.ReportProblem),
                    TopLevelNavItem(NavRoutes.WORKSHOP_RECORDS, strings.navWorkshop, Icons.Filled.Build),
                    TopLevelNavItem(NavRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings)
                )
            }

            fun navigateTo(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val topLevelRoutes = topLevelItems.map { it.route }.toSet()
            val showBack = currentRoute !in topLevelRoutes

            val screenTitle = when (currentRoute) {
                NavRoutes.DASHBOARD -> strings.appTitle
                NavRoutes.HARDWARE -> strings.connectScanner
                NavRoutes.HEALTH_SCAN -> strings.healthScan
                NavRoutes.FAULT_CODES -> strings.readFaultCodes
                NavRoutes.LIVE_DATA -> strings.liveData
                NavRoutes.OBD_TESTS -> strings.ecuInformation
                NavRoutes.ADVANCED_FUNCTIONS -> strings.advancedFunctions
                NavRoutes.VEHICLE_GARAGE -> strings.vehicleGarage
                NavRoutes.WORKSHOP_RECORDS -> strings.diagnosticReports
                NavRoutes.SETTINGS -> strings.settings
                else -> strings.appTitle
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            windowInsets = WindowInsets.safeDrawing
                        ) {
                            topLevelItems.forEach { item ->
                                NavigationRailItem(
                                    selected = currentRoute == item.route,
                                    onClick = { navigateTo(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        topBar = {
                            WorkshopTopBar(
                                title = screenTitle,
                                subtitle = uiState.selectedVehicle?.let {
                                    "${it.modelYear} ${it.manufacturer} ${it.model} (${it.registrationNumber})"
                                },
                                onBack = if (showBack) { { navController.popBackStack() } } else null,
                                connectionState = uiState.hardwareIdentity.connectionState
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar {
                                    topLevelItems.forEach { item ->
                                        NavigationBarItem(
                                            selected = currentRoute == item.route,
                                            onClick = { navigateTo(item.route) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label) }
                                        )
                                    }
                                }
                            }
                        },
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        modifier = Modifier.weight(1f)
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = NavRoutes.DASHBOARD,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(NavRoutes.DASHBOARD) {
                                DashboardScreen(
                                    uiState = uiState,
                                    latestSession = sessions.firstOrNull(),
                                    onNavigate = { route -> navigateTo(route) }
                                )
                            }
                            composable(NavRoutes.HARDWARE) {
                                HardwareScreen(
                                    uiState = uiState,
                                    discoveredDevices = discoveredDevices,
                                    logs = logs,
                                    wifiHost = prefs.wifiHost,
                                    wifiPort = prefs.wifiPort,
                                    onRefreshDevices = { bt, ble -> viewModel.refreshHardwareList(bt, ble) },
                                    onConnectDevice = { viewModel.connectToDevice(it) },
                                    onRunConnectionTest = { viewModel.runDiagnosticConnectionTest() },
                                    onDisconnect = { viewModel.disconnectHardware() },
                                    onUpdateWifiEndpoint = { h, p -> viewModel.setWifiEndpoint(h, p) },
                                    onClearLogs = { viewModel.logger.clear() }
                                )
                            }
                            composable(NavRoutes.HEALTH_SCAN) {
                                HealthScanScreen(
                                    uiState = uiState,
                                    onRunHealthScan = { viewModel.runAllSystemHealthScan() }
                                )
                            }
                            composable(NavRoutes.FAULT_CODES) {
                                FaultCodesScreen(
                                    uiState = uiState,
                                    defaultTechnician = workshopSettings.defaultTechnician,
                                    onReadDtcs = { viewModel.readAllDtcs() },
                                    onClearDtcs = { viewModel.clearDtcsAndReRead() },
                                    onUpdateDtcNote = { idx, note -> viewModel.updateDtcNote(idx, note) },
                                    onSaveSession = { j, t, p, c, f, r, pa ->
                                        viewModel.saveCurrentDiagnosticSession(j, t, p, c, f, r, pa)
                                    }
                                )
                            }
                            composable(NavRoutes.LIVE_DATA) {
                                LiveDataScreen(
                                    uiState = uiState,
                                    liveState = liveState,
                                    onToggleStreaming = { viewModel.toggleLiveDataStreaming() },
                                    onTogglePid = { viewModel.liveDataManager.togglePidSelection(it) },
                                    onSetRefreshHz = { viewModel.setRefreshHz(it) },
                                    onResetStats = { viewModel.liveDataManager.resetStats() },
                                    onExportCsv = { viewModel.exportLiveDataCsv() }
                                )
                            }
                            composable(NavRoutes.OBD_TESTS) {
                                ObdTestsScreen(
                                    uiState = uiState,
                                    onRefreshTests = { viewModel.readReadinessAndFreezeFrameAndTests() }
                                )
                            }
                            composable(NavRoutes.ADVANCED_FUNCTIONS) {
                                AdvancedFunctionsScreen(
                                    uiState = uiState,
                                    onNavigateToHealthScan = { navigateTo(NavRoutes.HEALTH_SCAN) }
                                )
                            }
                            composable(NavRoutes.VEHICLE_GARAGE) {
                                VehicleGarageScreen(
                                    customers = customers,
                                    vehicles = vehicles,
                                    selectedVehicle = uiState.selectedVehicle,
                                    onSelectVehicle = { viewModel.selectVehicle(it) },
                                    onSaveCustomer = { viewModel.saveCustomer(it) },
                                    onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                    onSaveVehicle = { viewModel.saveVehicle(it) },
                                    onDeleteVehicle = { viewModel.deleteVehicle(it) }
                                )
                            }
                            composable(NavRoutes.WORKSHOP_RECORDS) {
                                WorkshopRecordsScreen(
                                    sessions = sessions,
                                    serviceRecords = serviceRecords,
                                    reminders = reminders,
                                    selectedVehicle = uiState.selectedVehicle,
                                    defaultTechnician = workshopSettings.defaultTechnician,
                                    onSaveSession = { j, t, p, c, f, r, pa ->
                                        viewModel.saveCurrentDiagnosticSession(j, t, p, c, f, r, pa)
                                    },
                                    onDeleteSession = { viewModel.deleteSession(it) },
                                    onGeneratePdf = { s, partner, pkg, print ->
                                        viewModel.generateAndSharePdf(s, partner, pkg, print)
                                    },
                                    onSaveServiceRecord = { viewModel.saveServiceRecord(it) },
                                    onDeleteServiceRecord = { viewModel.deleteServiceRecord(it) },
                                    onSaveReminder = { viewModel.saveReminder(it) },
                                    onToggleReminder = { id, c -> viewModel.toggleReminder(id, c) },
                                    onDeleteReminder = { viewModel.deleteReminder(it) }
                                )
                            }
                            composable(NavRoutes.SETTINGS) {
                                SettingsScreen(
                                    preferences = prefs,
                                    workshopSettings = workshopSettings,
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetLanguage = { viewModel.setLanguage(it) },
                                    onSetProtocolCode = { viewModel.setPreferredProtocol(it) },
                                    onSaveWorkshopSettings = { viewModel.saveWorkshopSettings(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
