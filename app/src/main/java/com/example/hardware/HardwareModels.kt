package com.example.hardware

enum class ConnectionType(val label: String) {
    BLUETOOTH_CLASSIC("Bluetooth Classic (SPP)"),
    BLE("Bluetooth Low Energy (BLE)"),
    WIFI_TCP("Wi-Fi OBD (TCP/IP)"),
    USB_OTG("USB OTG Serial")
}

enum class AdapterFamily(val label: String) {
    UNKNOWN("Unidentified Adapter"),
    ELM327("ELM327 Compatible"),
    STN_BASED("STN11xx / STN21xx High-Speed"),
    THINKCAR_PROPRIETARY("THINKCAR / ThinkDiag / ThinkTool (Proprietary)")
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    IDENTIFYING,
    CONNECTED,
    PROPRIETARY_LIMITATION,
    ERROR
}

data class DiscoveredDevice(
    val id: String,
    val name: String,
    val address: String,
    val connectionType: ConnectionType,
    val rssi: Int? = null,
    val vendorId: Int? = null,
    val productId: Int? = null,
    val chipsetHint: String? = null,
    val isThinkCarHint: Boolean = false
)

data class HardwareCapabilities(
    val standardObd2Supported: Boolean = false,
    val can11BitSupported: Boolean = false,
    val can29BitSupported: Boolean = false,
    val kwp2000Supported: Boolean = false,
    val iso9141Supported: Boolean = false,
    val j1850Supported: Boolean = false,
    val multiFrameIsoTpSupported: Boolean = false,
    val highSpeedStnCommands: Boolean = false,
    val proprietaryThinkCarProtocol: Boolean = false,
    val oemSecurityAccessAvailable: Boolean = false
)

data class HardwareIdentity(
    val manufacturer: String = "Unknown",
    val model: String = "Not Connected",
    val hardwareId: String = "N/A",
    val firmwareVersion: String = "N/A",
    val connectionType: ConnectionType? = null,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val adapterFamily: AdapterFamily = AdapterFamily.UNKNOWN,
    val activeProtocol: String = "None",
    val activeProtocolCode: String = "0",
    val batteryVoltageVolts: Double? = null,
    val supportedProtocols: List<String> = emptyList(),
    val capabilities: HardwareCapabilities = HardwareCapabilities(),
    val limitationMessage: String? = null,
    val lastTestPassed: Boolean? = null,
    val lastTestSummary: String? = null
)

data class FeatureCompatibilityItem(
    val featureName: String,
    val category: String,
    val status: CompatibilityStatus,
    val reason: String
)

enum class CompatibilityStatus {
    AVAILABLE,
    UNAVAILABLE,
    REQUIRES_OEM_AUTH,
    UNTESTED
}
