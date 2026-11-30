package com.example.hardware

import com.example.core.DiagnosticLogger
import com.example.transport.ObdTransport

class HardwareFingerprinter(private val logger: DiagnosticLogger) {

    companion object {
        private const val TAG = "HW-PROBE"
    }

    suspend fun identifyAndValidate(
        transport: ObdTransport,
        device: DiscoveredDevice,
        preferredProtocolCode: String = "0"
    ): HardwareIdentity {
        logger.info(TAG, "Probing ${device.name} over ${transport.connectionType.label}…")

        // Step 1: Attempt standard ATZ reset without assuming ELM327
        val atz = transport.sendCommand("ATZ", timeoutMs = 3000L).getOrNull().orEmpty()
        val atEchoOff = transport.sendCommand("ATE0", timeoutMs = 1500L).getOrNull().orEmpty()

        val respondedAsAtAdapter = atz.contains("ELM", ignoreCase = true) ||
            atz.contains("STN", ignoreCase = true) ||
            atz.contains("OBDLINK", ignoreCase = true) ||
            atEchoOff.contains("OK", ignoreCase = true)

        if (!respondedAsAtAdapter) {
            val isThinkCar = device.isThinkCarHint
            val limitation = if (isThinkCar) {
                "THINKCAR / ThinkDiag / ThinkTool device detected (${device.name}), but it did not respond to standard ELM327/STN AT handshakes. " +
                    "This hardware uses a proprietary encrypted framing protocol and authenticated dongle challenge-response. " +
                    "To unlock THINKCAR proprietary diagnostics, provide an authorized THINKCAR/Launch SDK or documented protocol interface. " +
                    "Connection is NOT marked active to prevent false diagnostics."
            } else {
                "Adapter '${device.name}' did not return a valid ELM327 or STN ATZ/ATE0 response (received: '${atz.ifBlank { "no response" }}'). " +
                    "Verify ignition state, baud rate, or proprietary protocol requirements."
            }
            logger.warn(TAG, limitation)
            return HardwareIdentity(
                manufacturer = if (isThinkCar) "THINKCAR / Launch Tech" else "Unknown",
                model = device.name,
                hardwareId = device.address,
                firmwareVersion = "Inaccessible (Proprietary / No AT Response)",
                connectionType = transport.connectionType,
                connectionState = if (isThinkCar) ConnectionState.PROPRIETARY_LIMITATION else ConnectionState.ERROR,
                adapterFamily = if (isThinkCar) AdapterFamily.THINKCAR_PROPRIETARY else AdapterFamily.UNKNOWN,
                activeProtocol = "None",
                supportedProtocols = emptyList(),
                capabilities = HardwareCapabilities(
                    proprietaryThinkCarProtocol = isThinkCar
                ),
                limitationMessage = limitation,
                lastTestPassed = false,
                lastTestSummary = limitation
            )
        }

        // Step 2: Standard AT adapter identified — query full hardware identity
        transport.sendCommand("ATL0", 1200L)
        transport.sendCommand("ATS0", 1200L)
        transport.sendCommand("ATH1", 1200L)
        transport.sendCommand("ATAT1", 1200L)

        val ati = transport.sendCommand("ATI", 1500L).getOrNull().orEmpty()
        val atDesc = transport.sendCommand("AT@1", 1200L).getOrNull().orEmpty()
        val stDeviceId = transport.sendCommand("STDI", 1200L).getOrNull().orEmpty()
        val stSerial = transport.sendCommand("STSN", 1200L).getOrNull().orEmpty()
        val voltageRaw = transport.sendCommand("ATRV", 1500L).getOrNull().orEmpty()
        val voltage = parseVoltage(voltageRaw)

        val isStn = stDeviceId.contains("STN", ignoreCase = true) ||
            ati.contains("STN", ignoreCase = true) ||
            atDesc.contains("OBDLINK", ignoreCase = true) ||
            atDesc.contains("VGATE", ignoreCase = true)

        val family = when {
            isStn -> AdapterFamily.STN_BASED
            device.isThinkCarHint -> AdapterFamily.THINKCAR_PROPRIETARY
            else -> AdapterFamily.ELM327
        }

        val manufacturer = when {
            device.isThinkCarHint -> "THINKCAR (Standard OBD Bridge)"
            isStn -> "OBD Solutions / ScanTool.net (STN)"
            atDesc.contains("OBD", ignoreCase = true) -> atDesc
            else -> "ELM327 Compatible"
        }

        // Step 3: Set protocol and verify ECU bus communication (0100)
        val protoCode = preferredProtocolCode.ifBlank { "0" }
        transport.sendCommand("ATSP$protoCode", 1500L)
        val pid0100 = transport.sendCommand("0100", 5000L).getOrNull().orEmpty()
        val ecuResponded = pid0100.contains("4100", ignoreCase = true) ||
            pid0100.contains("41 00", ignoreCase = true)

        val protocolDesc = transport.sendCommand("ATDP", 1500L).getOrNull()
            ?.takeIf { it.isNotBlank() && !it.contains("?") } ?: "Auto (ATSP0)"
        val protocolNum = transport.sendCommand("ATDPN", 1200L).getOrNull()
            ?.replace("A", "", ignoreCase = true)
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.contains("?") } ?: protoCode

        val supportedProtocols = listOf(
            "ISO 15765-4 CAN (11-bit 500kbps)",
            "ISO 15765-4 CAN (29-bit 500kbps)",
            "ISO 15765-4 CAN (11-bit 250kbps)",
            "ISO 15765-4 CAN (29-bit 250kbps)",
            "ISO 14230-4 KWP2000 (Fast/5-Baud)",
            "ISO 9141-2",
            "SAE J1850 PWM / VPW"
        )

        val capabilities = HardwareCapabilities(
            standardObd2Supported = true,
            can11BitSupported = true,
            can29BitSupported = true,
            kwp2000Supported = true,
            iso9141Supported = true,
            j1850Supported = !device.isThinkCarHint,
            multiFrameIsoTpSupported = true,
            highSpeedStnCommands = isStn,
            proprietaryThinkCarProtocol = device.isThinkCarHint,
            oemSecurityAccessAvailable = false // Standard OBD adapters lack OEM security keys
        )

        val firmware = listOfNotNull(
            ati.takeIf { it.isNotBlank() && !it.contains("?") },
            stDeviceId.takeIf { it.isNotBlank() && !it.contains("?") }
        ).joinToString(" | ").ifBlank { atz.ifBlank { "ELM327 Compatible" } }

        val hwId = stSerial.takeIf { it.isNotBlank() && !it.contains("?") }
            ?: device.address

        val limitation = buildString {
            if (!ecuResponded) {
                append("Adapter initialized, but vehicle ECU did not answer '0100' (response: '${pid0100.ifBlank { "NONE" }}'). Ensure ignition is ON / engine running. ")
            }
            if (device.isThinkCarHint) {
                append("Standard OBD-II works via AT bridge, but THINKCAR proprietary OEM modules require an authorized THINKCAR SDK.")
            }
        }.ifBlank { null }

        return HardwareIdentity(
            manufacturer = manufacturer,
            model = atDesc.takeIf { it.isNotBlank() && !it.contains("?") } ?: device.name,
            hardwareId = hwId,
            firmwareVersion = firmware,
            connectionType = transport.connectionType,
            connectionState = ConnectionState.CONNECTED,
            adapterFamily = family,
            activeProtocol = protocolDesc,
            activeProtocolCode = protocolNum,
            batteryVoltageVolts = voltage,
            supportedProtocols = supportedProtocols,
            capabilities = capabilities,
            limitationMessage = limitation,
            lastTestPassed = ecuResponded,
            lastTestSummary = if (ecuResponded) {
                "Adapter AT handshake & Vehicle ECU Mode 01 PID 00 verified on $protocolDesc."
            } else {
                "Adapter AT handshake passed ($firmware), waiting for vehicle ECU response on OBD bus."
            }
        )
    }

    fun buildCompatibilityReport(identity: HardwareIdentity): List<FeatureCompatibilityItem> {
        val connected = identity.connectionState == ConnectionState.CONNECTED
        val obdOk = connected && identity.capabilities.standardObd2Supported
        val stnOk = connected && identity.capabilities.highSpeedStnCommands
        val oemOk = connected && identity.capabilities.oemSecurityAccessAvailable

        return listOf(
            FeatureCompatibilityItem(
                featureName = "Standard OBD-II (Modes 01–0A)",
                category = "Emissions & Powertrain",
                status = when {
                    obdOk -> CompatibilityStatus.AVAILABLE
                    identity.connectionState == ConnectionState.PROPRIETARY_LIMITATION -> CompatibilityStatus.REQUIRES_OEM_AUTH
                    else -> CompatibilityStatus.UNTESTED
                },
                reason = if (obdOk) "Supported via SAE J1979 / ISO 15765-4 CAN" else "Requires validated ELM327/STN adapter connection"
            ),
            FeatureCompatibilityItem(
                featureName = "High-Speed STN Multi-PID Streaming",
                category = "Live Telemetry",
                status = if (stnOk) CompatibilityStatus.AVAILABLE else if (obdOk) CompatibilityStatus.UNAVAILABLE else CompatibilityStatus.UNTESTED,
                reason = if (stnOk) "STN chipset detected (STDI/STPX supported)" else "Standard ELM327 polling rate applies"
            ),
            FeatureCompatibilityItem(
                featureName = "Multi-ECU CAN Bus Discovery (ISO 15765)",
                category = "All-System Health Scan",
                status = if (obdOk && identity.capabilities.can11BitSupported) CompatibilityStatus.AVAILABLE else CompatibilityStatus.UNTESTED,
                reason = if (obdOk) "Probes documented 11-bit/29-bit functional & physical CAN IDs" else "Adapter not connected"
            ),
            FeatureCompatibilityItem(
                featureName = "THINKCAR Proprietary OEM Protocols",
                category = "THINKCAR Hardware",
                status = CompatibilityStatus.REQUIRES_OEM_AUTH,
                reason = "Requires authorized THINKCAR SDK / signed dongle license; proprietary framing is never bypassed."
            ),
            FeatureCompatibilityItem(
                featureName = "OEM Security Access & Bi-Directional Actuators",
                category = "Advanced Service / Coding",
                status = if (oemOk) CompatibilityStatus.AVAILABLE else CompatibilityStatus.REQUIRES_OEM_AUTH,
                reason = "Requires OEM seed-key authorization, vehicle-specific security database, or authorized manufacturer interface."
            ),
            FeatureCompatibilityItem(
                featureName = "ECU Flashing / Programming",
                category = "Safety & Integrity",
                status = CompatibilityStatus.UNAVAILABLE,
                reason = "Blocked by safety policy unless separately authorized and validated OEM J2534/UDS implementation is provided."
            )
        )
    }

    private fun parseVoltage(raw: String): Double? {
        val match = Regex("(\\d+\\.\\d+|\\d+)\\s*V?", RegexOption.IGNORE_CASE).find(raw)
        return match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    }
}
