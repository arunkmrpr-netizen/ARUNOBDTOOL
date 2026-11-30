package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.AppPreferences
import com.example.core.AppSettingsRepository
import com.example.core.DiagnosticLogEntry
import com.example.core.DiagnosticLogger
import com.example.data.AppDatabase
import com.example.data.CustomerEntity
import com.example.data.DiagnosticSessionEntity
import com.example.data.DtcRecordEntity
import com.example.data.ServiceRecordEntity
import com.example.data.ServiceReminderEntity
import com.example.data.VehicleEntity
import com.example.data.WorkshopRepository
import com.example.data.WorkshopSettingsEntity
import com.example.dtc.DtcDatabase
import com.example.dtc.DtcDefinition
import com.example.hardware.CompatibilityStatus
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionType
import com.example.hardware.DiscoveredDevice
import com.example.hardware.FeatureCompatibilityItem
import com.example.hardware.HardwareDiscoveryManager
import com.example.hardware.HardwareFingerprinter
import com.example.hardware.HardwareIdentity
import com.example.livedata.LiveDataManager
import com.example.livedata.LiveDataState
import com.example.obd.DtcCategory
import com.example.obd.FreezeFrameSnapshot
import com.example.obd.Mode06TestResult
import com.example.obd.ObdServiceEngine
import com.example.obd.RawDtcResult
import com.example.obd.ReadinessStatus
import com.example.obd.VehicleEcuInfo
import com.example.plugins.AdvancedFunctionState
import com.example.plugins.AdvancedFunctionsEngine
import com.example.plugins.AllSystemScanner
import com.example.plugins.HealthScanSummary
import com.example.plugins.StandardCanDiagnosticPlugin
import com.example.report.PdfReportGenerator
import com.example.transport.BleGattTransport
import com.example.transport.BluetoothSppTransport
import com.example.transport.ObdTransport
import com.example.transport.UsbSerialTransport
import com.example.transport.WifiTcpTransport
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DtcUiItem(
    val raw: RawDtcResult,
    val definition: DtcDefinition,
    val technicianNote: String = ""
)

data class DiagnosticUiState(
    val hardwareIdentity: HardwareIdentity = HardwareIdentity(),
    val compatibilityReport: List<FeatureCompatibilityItem> = emptyList(),
    val isScanningHardware: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val statusBannerMessage: String? = null,
    val selectedVehicle: VehicleEntity? = null,
    val dtcs: List<DtcUiItem> = emptyList(),
    val healthScanSummary: HealthScanSummary? = null,
    val readinessStatus: ReadinessStatus? = null,
    val freezeFrame: FreezeFrameSnapshot? = null,
    val mode06Results: List<Mode06TestResult> = emptyList(),
    val ecuInfo: VehicleEcuInfo? = null,
    val lastGeneratedPdf: File? = null
)

class DiagnosticViewModel(application: Application) : AndroidViewModel(application) {

    val logger = DiagnosticLogger()
    private val settingsRepo = AppSettingsRepository(application)
    private val discoveryManager = HardwareDiscoveryManager(application, logger)
    private val fingerprinter = HardwareFingerprinter(logger)
    private val obdService = ObdServiceEngine(logger)
    private val systemScanner = AllSystemScanner(logger)
    val liveDataManager = LiveDataManager(obdService)
    private val repository = WorkshopRepository(AppDatabase.getInstance(application))
    private val pdfGenerator = PdfReportGenerator(application)

    private var activeTransport: ObdTransport? = null

    val preferences: StateFlow<AppPreferences> = settingsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val logs: StateFlow<List<DiagnosticLogEntry>> = logger.logs
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = discoveryManager.discoveredDevices

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vehicles: StateFlow<List<VehicleEntity>> = repository.vehicles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sessions: StateFlow<List<DiagnosticSessionEntity>> = repository.diagnosticSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val serviceRecords: StateFlow<List<ServiceRecordEntity>> = repository.serviceRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val serviceReminders: StateFlow<List<ServiceReminderEntity>> = repository.serviceReminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val workshopSettings: StateFlow<WorkshopSettingsEntity> = repository.workshopSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkshopSettingsEntity())

    val liveDataState: StateFlow<LiveDataState> = liveDataManager.state

    private val _uiState = MutableStateFlow(
        DiagnosticUiState(
            compatibilityReport = fingerprinter.buildCompatibilityReport(HardwareIdentity())
        )
    )
    val uiState: StateFlow<DiagnosticUiState> = _uiState.asStateFlow()

    val advancedModules: StateFlow<List<AdvancedFunctionState>>
        get() = MutableStateFlow(AdvancedFunctionsEngine.evaluateModules(_uiState.value.hardwareIdentity))

    init {
        logger.info("APP", "ARUN OBD PRO Diagnostic Engine initialized (Offline-Ready).")
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun selectVehicle(vehicle: VehicleEntity?) {
        _uiState.update { it.copy(selectedVehicle = vehicle) }
    }

    fun refreshHardwareList(hasBtConnectPermission: Boolean, hasBleScanPermission: Boolean) {
        val prefs = preferences.value
        discoveryManager.refreshBondedAndUsbAndWifi(prefs.wifiHost, prefs.wifiPort, hasBtConnectPermission)
        if (hasBleScanPermission) {
            viewModelScope.launch {
                _uiState.update { it.copy(isScanningHardware = true) }
                discoveryManager.scanBleAdapters(3500L, hasScanPermission = true)
                _uiState.update { it.copy(isScanningHardware = false) }
            }
        }
    }

    fun connectToDevice(device: DiscoveredDevice) {
        viewModelScope.launch {
            disconnectHardware()
            _uiState.update {
                it.copy(
                    hardwareIdentity = it.hardwareIdentity.copy(
                        model = device.name,
                        connectionType = device.connectionType,
                        connectionState = ConnectionState.CONNECTING,
                        limitationMessage = null
                    ),
                    isBusy = true,
                    busyMessage = "Connecting to ${device.name}…"
                )
            }

            val prefs = preferences.value
            val transport: ObdTransport? = when (device.connectionType) {
                ConnectionType.BLUETOOTH_CLASSIC -> BluetoothSppTransport(
                    discoveryManager.bluetoothAdapter,
                    device.address,
                    device.name,
                    logger
                )
                ConnectionType.BLE -> BleGattTransport(
                    getApplication(),
                    discoveryManager.bluetoothAdapter,
                    device.address,
                    device.name,
                    logger
                )
                ConnectionType.WIFI_TCP -> {
                    val parts = device.address.split(":")
                    val host = parts.getOrNull(0) ?: prefs.wifiHost
                    val port = parts.getOrNull(1)?.toIntOrNull() ?: prefs.wifiPort
                    WifiTcpTransport(host, port, logger)
                }
                ConnectionType.USB_OTG -> {
                    val usbDev = discoveryManager.getUsbDevice(device.id)
                    if (usbDev == null) {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                statusBannerMessage = "USB device disconnected. Re-scan USB OTG."
                            )
                        }
                        return@launch
                    }
                    UsbSerialTransport(getApplication(), usbDev, device.name, logger)
                }
            }

            if (transport == null) {
                _uiState.update { it.copy(isBusy = false) }
                return@launch
            }

            val connectResult = transport.connect()
            if (connectResult.isFailure) {
                val msg = connectResult.exceptionOrNull()?.message ?: "Connection failed"
                val failedIdentity = HardwareIdentity(
                    model = device.name,
                    hardwareId = device.address,
                    connectionType = device.connectionType,
                    connectionState = ConnectionState.ERROR,
                    limitationMessage = msg,
                    lastTestPassed = false,
                    lastTestSummary = msg
                )
                _uiState.update {
                    it.copy(
                        hardwareIdentity = failedIdentity,
                        compatibilityReport = fingerprinter.buildCompatibilityReport(failedIdentity),
                        isBusy = false,
                        statusBannerMessage = msg
                    )
                }
                return@launch
            }

            activeTransport = transport
            _uiState.update {
                it.copy(
                    hardwareIdentity = it.hardwareIdentity.copy(connectionState = ConnectionState.IDENTIFYING),
                    busyMessage = "Identifying hardware & protocol…"
                )
            }

            val identity = fingerprinter.identifyAndValidate(transport, device, prefs.preferredProtocolCode)
            if (identity.connectionState != ConnectionState.CONNECTED) {
                // Proprietary THINKCAR or failed handshake: close transport, never fake success
                transport.disconnect()
                activeTransport = null
            } else {
                // Probe supported Mode 01 PIDs for Live Data
                obdService.discoverSupportedPids(transport).onSuccess { pids ->
                    liveDataManager.updateSupportedPids(pids)
                }
            }

            _uiState.update {
                it.copy(
                    hardwareIdentity = identity,
                    compatibilityReport = fingerprinter.buildCompatibilityReport(identity),
                    isBusy = false,
                    busyMessage = "",
                    statusBannerMessage = identity.limitationMessage ?: identity.lastTestSummary
                )
            }
        }
    }

    fun runDiagnosticConnectionTest() {
        val transport = activeTransport
        if (transport == null || !transport.isConnected) {
            _uiState.update {
                it.copy(statusBannerMessage = "No active adapter transport. Connect a scanner first.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Running AT + ECU bus test…") }
            val voltageRaw = transport.sendCommand("ATRV", 1500L).getOrNull().orEmpty()
            val voltage = Regex("(\\d+\\.\\d+|\\d+)").find(voltageRaw)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val pid0100 = transport.sendCommand("0100", 4000L).getOrNull().orEmpty()
            val ecuOk = pid0100.contains("4100", ignoreCase = true) || pid0100.contains("41 00", ignoreCase = true)
            val proto = transport.sendCommand("ATDP", 1500L).getOrNull()?.takeIf { !it.contains("?") }

            _uiState.update { state ->
                val updated = state.hardwareIdentity.copy(
                    batteryVoltageVolts = voltage ?: state.hardwareIdentity.batteryVoltageVolts,
                    activeProtocol = proto ?: state.hardwareIdentity.activeProtocol,
                    lastTestPassed = ecuOk,
                    lastTestSummary = if (ecuOk) {
                        "Diagnostic Test PASSED: ECU responded to Mode 01 PID 00 (${proto ?: state.hardwareIdentity.activeProtocol})."
                    } else {
                        "Adapter responded (Voltage: ${voltageRaw.ifBlank { "N/A" }}), but vehicle ECU did not answer 0100. Check ignition ON."
                    }
                )
                state.copy(
                    hardwareIdentity = updated,
                    isBusy = false,
                    statusBannerMessage = updated.lastTestSummary
                )
            }
        }
    }

    fun disconnectHardware() {
        liveDataManager.stopStreaming()
        viewModelScope.launch {
            activeTransport?.disconnect()
            activeTransport = null
            val emptyId = HardwareIdentity()
            _uiState.update {
                it.copy(
                    hardwareIdentity = emptyId,
                    compatibilityReport = fingerprinter.buildCompatibilityReport(emptyId),
                    statusBannerMessage = "Scanner disconnected."
                )
            }
        }
    }

    fun readAllDtcs() {
        val transport = requireConnectedTransport() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Reading Stored, Pending & Permanent DTCs…") }
            val combined = mutableListOf<DtcUiItem>()
            val errors = mutableListOf<String>()

            for (cat in DtcCategory.entries) {
                obdService.readDtcs(transport, cat)
                    .onSuccess { list ->
                        list.forEach { raw ->
                            combined += DtcUiItem(raw, DtcDatabase.lookup(raw.code))
                        }
                    }
                    .onFailure { err ->
                        errors += "${cat.label}: ${err.message}"
                    }
            }

            _uiState.update {
                it.copy(
                    dtcs = combined,
                    isBusy = false,
                    statusBannerMessage = when {
                        combined.isNotEmpty() -> "Retrieved ${combined.size} fault code(s)."
                        errors.isNotEmpty() -> errors.joinToString(" | ")
                        else -> "0 fault codes returned by vehicle ECU."
                    }
                )
            }
        }
    }

    fun updateDtcNote(index: Int, note: String) {
        _uiState.update { state ->
            val list = state.dtcs.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(technicianNote = note)
            }
            state.copy(dtcs = list)
        }
    }

    fun clearDtcsAndReRead() {
        val transport = requireConnectedTransport() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Sending Mode 04 Clear DTCs & verifying…") }
            obdService.clearDtcs(transport)
                .onSuccess {
                    // Re-read codes immediately after clearing as required
                    val reRead = obdService.readDtcs(transport, DtcCategory.STORED).getOrDefault(emptyList())
                    val uiItems = reRead.map { DtcUiItem(it, DtcDatabase.lookup(it.code)) }
                    _uiState.update {
                        it.copy(
                            dtcs = uiItems,
                            isBusy = false,
                            statusBannerMessage = if (uiItems.isEmpty()) {
                                "Mode 04 sent & verified: 0 stored DTCs remain. Readiness monitors were reset."
                            } else {
                                "Mode 04 sent, but ${uiItems.size} permanent/active fault code(s) persist."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusBannerMessage = "Clear DTC failed: ${err.message}"
                        )
                    }
                }
        }
    }

    fun toggleLiveDataStreaming() {
        val transport = requireConnectedTransport() ?: return
        if (liveDataManager.state.value.isStreaming) {
            liveDataManager.stopStreaming()
        } else {
            viewModelScope.launch {
                if (liveDataManager.state.value.supportedPids.isEmpty()) {
                    obdService.discoverSupportedPids(transport).onSuccess { pids ->
                        liveDataManager.updateSupportedPids(pids)
                    }
                }
                liveDataManager.startStreaming(viewModelScope, transport)
            }
        }
    }

    fun readReadinessAndFreezeFrameAndTests() {
        val transport = requireConnectedTransport() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Reading Readiness, Freeze-Frame, Mode 06 & ECU Info…") }
            val readiness = obdService.readReadiness(transport).getOrNull()
            val freeze = obdService.readFreezeFrame(transport).getOrNull()
            val mode06 = obdService.readMode06Monitors(transport).getOrDefault(emptyList())
            val ecuInfo = obdService.readVehicleEcuInfo(transport).getOrNull()

            _uiState.update {
                it.copy(
                    readinessStatus = readiness,
                    freezeFrame = freeze,
                    mode06Results = mode06,
                    ecuInfo = ecuInfo,
                    isBusy = false,
                    statusBannerMessage = "OBD-II diagnostic tests updated."
                )
            }
        }
    }

    fun runAllSystemHealthScan() {
        val transport = requireConnectedTransport() ?: return
        val mfg = _uiState.value.selectedVehicle?.manufacturer ?: "Universal OBD-II"
        val plugin = StandardCanDiagnosticPlugin(mfg)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Scanning accessible CAN vehicle modules…") }
            systemScanner.runHealthScan(transport, _uiState.value.hardwareIdentity, plugin)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            healthScanSummary = summary,
                            isBusy = false,
                            statusBannerMessage = "Health Scan complete: ${summary.accessibleCount} accessible ECU(s), ${summary.totalDtcsFound} DTC(s)."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusBannerMessage = "Health Scan aborted: ${err.message}"
                        )
                    }
                }
        }
    }

    fun saveCurrentDiagnosticSession(
        jobNumber: String,
        technicianName: String,
        sessionPhase: String,
        complaint: String,
        findings: String,
        recommendedRepairs: String,
        partsNotes: String
    ) {
        viewModelScope.launch {
            val s = _uiState.value
            val vehicle = s.selectedVehicle
            val liveSnap = liveDataManager.state.value.statsByPid.values
                .filter { it.current != null }
                .joinToString(", ") {
                    "${it.pid.shortLabel}: ${String.format(Locale.US, "%.1f", it.current)} ${it.pid.unit}"
                }

            val accessibleText = s.healthScanSummary?.results
                ?.filter { it.dtcCodes.isNotEmpty() || it.status.name.startsWith("ACCESSIBLE") }
                ?.joinToString("\n") { "${it.system.displayName} [${it.ecuAddress}]: ${it.status.label}" }
                ?: if (s.hardwareIdentity.connectionState == ConnectionState.CONNECTED) "ECM (Standard OBD-II)" else "Offline Session"

            val inaccessibleText = s.healthScanSummary?.results
                ?.filter { !it.status.name.startsWith("ACCESSIBLE") }
                ?.joinToString("\n") { "${it.system.displayName}: ${it.status.label} (${it.notes})" }
                ?: ""

            val dtcText = s.dtcs.joinToString("\n") {
                "${it.raw.code} [${it.raw.category.label}] (${it.raw.ecuId}): ${it.definition.description}" +
                    if (it.technicianNote.isNotBlank()) " — Note: ${it.technicianNote}" else ""
            }

            val readinessText = s.readinessStatus?.let { r ->
                "MIL=${if (r.milOn) "ON" else "OFF"}, DTCs=${r.dtcCount}, Complete=" +
                    r.monitors.count { it.supported && it.complete } + "/" + r.monitors.count { it.supported }
            } ?: ""

            val freezeText = s.freezeFrame?.let { ff ->
                "Trigger=${ff.triggerDtc ?: "None"} | " +
                    ff.values.entries.joinToString(", ") { "${it.key.shortLabel}=${String.format(Locale.US, "%.1f", it.value)}${it.key.unit}" }
            } ?: ""

            val session = DiagnosticSessionEntity(
                vehicleId = vehicle?.id,
                vehicleDisplayTitle = vehicle?.let { "${it.modelYear} ${it.manufacturer} ${it.model}" } ?: "Unassigned Vehicle",
                registrationNumber = vehicle?.registrationNumber.orEmpty(),
                vin = s.ecuInfo?.vin ?: vehicle?.vin.orEmpty(),
                odometerKm = vehicle?.odometerKm ?: 0,
                jobNumber = jobNumber.ifBlank { "JOB-${System.currentTimeMillis() % 100000}" },
                technicianName = technicianName.ifBlank { workshopSettings.value.defaultTechnician },
                scannerModel = "${s.hardwareIdentity.manufacturer} ${s.hardwareIdentity.model}",
                connectionType = s.hardwareIdentity.connectionType?.label ?: "Offline",
                protocolName = s.hardwareIdentity.activeProtocol,
                sessionPhase = sessionPhase,
                batteryVoltage = s.hardwareIdentity.batteryVoltageVolts?.let { String.format(Locale.US, "%.2f V", it) } ?: "N/A",
                accessibleEcusSummary = accessibleText,
                inaccessibleEcusSummary = inaccessibleText,
                dtcCount = s.dtcs.size,
                dtcSummaryText = dtcText,
                freezeFrameSummary = freezeText,
                readinessSummary = readinessText,
                liveDataSnapshotSummary = liveSnap,
                customerComplaint = complaint,
                technicianFindings = findings,
                recommendedRepairs = recommendedRepairs,
                partsAndLabourNotes = partsNotes
            )

            val records = s.dtcs.map {
                DtcRecordEntity(
                    sessionId = 0,
                    vehicleId = vehicle?.id,
                    code = it.raw.code,
                    category = it.raw.category.name,
                    ecuId = it.raw.ecuId,
                    description = it.definition.description,
                    technicianNote = it.technicianNote
                )
            }
            repository.saveSession(session, records)
            _uiState.update { it.copy(statusBannerMessage = "Diagnostic session '${session.jobNumber}' saved to local database.") }
        }
    }

    fun generateAndSharePdf(
        session: DiagnosticSessionEntity,
        partnerSession: DiagnosticSessionEntity? = null,
        shareTargetPackage: String? = null,
        printAfter: Boolean = false
    ) {
        viewModelScope.launch {
            val vehicle = vehicles.value.firstOrNull { it.id == session.vehicleId }
            val customer = vehicle?.customerId?.let { cid -> customers.value.firstOrNull { it.id == cid } }
            pdfGenerator.generateSessionPdf(session, workshopSettings.value, customer, partnerSession)
                .onSuccess { file ->
                    _uiState.update {
                        it.copy(
                            lastGeneratedPdf = file,
                            statusBannerMessage = "PDF saved: ${file.name}"
                        )
                    }
                    when {
                        printAfter -> pdfGenerator.printPdf(file, "ARUN_OBD_${session.jobNumber}")
                        shareTargetPackage != null -> pdfGenerator.shareFile(file, "application/pdf", "Share Diagnostic Report", shareTargetPackage)
                        else -> pdfGenerator.shareFile(file, "application/pdf", "Share Diagnostic Report", null)
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBannerMessage = "PDF generation failed: ${err.message}") }
                }
        }
    }

    fun exportLiveDataCsv() {
        val csv = liveDataManager.buildCsvExport()
        if (liveDataManager.state.value.csvBufferRows.isEmpty()) {
            _uiState.update { it.copy(statusBannerMessage = "No live telemetry samples recorded yet.") }
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        pdfGenerator.writeCsvFile("live_data_$stamp.csv", csv)
            .onSuccess { file ->
                pdfGenerator.shareFile(file, "text/csv", "Export Live Data CSV")
                _uiState.update { it.copy(statusBannerMessage = "Exported ${file.name}") }
            }
            .onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = "CSV export failed: ${err.message}") }
            }
    }

    // Workshop CRUD
    fun saveCustomer(customer: CustomerEntity) = viewModelScope.launch { repository.saveCustomer(customer) }
    fun deleteCustomer(id: Long) = viewModelScope.launch { repository.deleteCustomer(id) }
    fun saveVehicle(vehicle: VehicleEntity) = viewModelScope.launch {
        val rowId = repository.saveVehicle(vehicle)
        if (_uiState.value.selectedVehicle == null) {
            selectVehicle(vehicle.copy(id = if (vehicle.id == 0L) rowId else vehicle.id))
        }
    }
    fun deleteVehicle(id: Long) = viewModelScope.launch {
        repository.deleteVehicle(id)
        if (_uiState.value.selectedVehicle?.id == id) selectVehicle(null)
    }
    fun deleteSession(id: Long) = viewModelScope.launch { repository.deleteSession(id) }
    fun saveServiceRecord(record: ServiceRecordEntity) = viewModelScope.launch { repository.saveServiceRecord(record) }
    fun deleteServiceRecord(id: Long) = viewModelScope.launch { repository.deleteServiceRecord(id) }
    fun saveReminder(reminder: ServiceReminderEntity) = viewModelScope.launch { repository.saveReminder(reminder) }
    fun toggleReminder(id: Long, completed: Boolean) = viewModelScope.launch { repository.toggleReminder(id, completed) }
    fun deleteReminder(id: Long) = viewModelScope.launch { repository.deleteReminder(id) }
    fun saveWorkshopSettings(settings: WorkshopSettingsEntity) = viewModelScope.launch { repository.saveWorkshopSettings(settings) }

    // Preferences
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { settingsRepo.setLanguage(lang) }
    fun setRefreshHz(hz: Int) {
        liveDataManager.setRefreshHz(hz)
        viewModelScope.launch { settingsRepo.setLiveDataRefreshHz(hz) }
    }
    fun setWifiEndpoint(host: String, port: Int) = viewModelScope.launch { settingsRepo.setWifiEndpoint(host, port) }
    fun setPreferredProtocol(code: String) = viewModelScope.launch { settingsRepo.setPreferredProtocol(code) }

    private fun requireConnectedTransport(): ObdTransport? {
        val t = activeTransport
        if (t == null || !t.isConnected || _uiState.value.hardwareIdentity.connectionState != ConnectionState.CONNECTED) {
            _uiState.update {
                it.copy(statusBannerMessage = "Hardware not connected. Connect a verified OBD-II scanner first.")
            }
            return null
        }
        return t
    }

    override fun onCleared() {
        super.onCleared()
        liveDataManager.stopStreaming()
    }
}
