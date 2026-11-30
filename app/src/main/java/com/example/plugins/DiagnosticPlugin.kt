package com.example.plugins

import com.example.core.DiagnosticLogger
import com.example.hardware.ConnectionState
import com.example.hardware.HardwareIdentity
import com.example.obd.ObdProtocolParser
import com.example.transport.ObdTransport

enum class EcuSystemType(val displayName: String, val txHeader11Bit: String, val rxHeader11Bit: String) {
    ENGINE("Engine Control Module (ECM)", "7E0", "7E8"),
    TRANSMISSION("Transmission Control Module (TCM)", "7E1", "7E9"),
    ABS("Anti-Lock Braking System (ABS / ESC)", "7B0", "7B8"),
    SRS("Airbag / Supplemental Restraint (SRS)", "7D0", "7D8"),
    BCM("Body Control Module (BCM)", "740", "748"),
    CLUSTER("Instrument Cluster (IPC)", "7C0", "7C8"),
    HVAC("HVAC / Climate Control", "7C4", "7CC"),
    EPS("Electric Power Steering (EPS)", "7A0", "7A8"),
    TPMS("Tire Pressure Monitoring (TPMS)", "750", "758"),
    AWD("Four-Wheel Drive Control (4WD / AWD)", "7E2", "7EA"),
    PARKING("Parking Assistance (PDC)", "760", "768")
}

enum class EcuScanStatus(val label: String) {
    ACCESSIBLE_OK("Accessible — 0 Faults"),
    ACCESSIBLE_FAULTS("Accessible — Faults Found"),
    INACCESSIBLE_NO_RESPONSE("No Response / Not Equipped"),
    REQUIRES_OEM_PROTOCOL("Requires OEM Protocol / Auth")
}

data class EcuScanResult(
    val system: EcuSystemType,
    val status: EcuScanStatus,
    val ecuAddress: String,
    val dtcCodes: List<String> = emptyList(),
    val ecuIdText: String? = null,
    val notes: String = ""
)

data class HealthScanSummary(
    val timestampMs: Long,
    val accessibleCount: Int,
    val inaccessibleCount: Int,
    val totalDtcsFound: Int,
    val results: List<EcuScanResult>
)

interface DiagnosticPlugin {
    val manufacturerName: String
    val supportedSystems: List<EcuSystemType>
    fun supportsPhysicalCanProbing(identity: HardwareIdentity): Boolean
}

class StandardCanDiagnosticPlugin(
    override val manufacturerName: String,
    override val supportedSystems: List<EcuSystemType> = EcuSystemType.entries
) : DiagnosticPlugin {
    override fun supportsPhysicalCanProbing(identity: HardwareIdentity): Boolean {
        return identity.connectionState == ConnectionState.CONNECTED &&
            identity.capabilities.standardObd2Supported &&
            identity.capabilities.can11BitSupported
    }
}

class AllSystemScanner(private val logger: DiagnosticLogger) {

    companion object {
        private const val TAG = "SYS-SCAN"
    }

    suspend fun runHealthScan(
        transport: ObdTransport,
        identity: HardwareIdentity,
        plugin: DiagnosticPlugin
    ): Result<HealthScanSummary> = runCatching {
        if (identity.connectionState != ConnectionState.CONNECTED) {
            throw IllegalStateException("Cannot run Vehicle Health Scan: no validated OBD adapter is connected.")
        }
        if (!plugin.supportsPhysicalCanProbing(identity)) {
            throw IllegalStateException("Connected hardware does not support ISO 15765 11-bit CAN physical addressing.")
        }

        val results = mutableListOf<EcuScanResult>()
        logger.info(TAG, "Starting all-system CAN ECU scan for ${plugin.manufacturerName}…")

        for (sys in plugin.supportedSystems) {
            // For non-powertrain modules without OEM gateway auth on standard ELM327, still probe cleanly
            // using documented physical CAN header (ATSH) + UDS DiagnosticSessionControl (10 01) or OBD Mode 03
            transport.sendCommand("ATSH ${sys.txHeader11Bit}", 1000L)
            transport.sendCommand("ATCRA ${sys.rxHeader11Bit}", 1000L)

            val sessionRaw = if (sys == EcuSystemType.ENGINE || sys == EcuSystemType.TRANSMISSION) {
                transport.sendCommand("03", 2000L).getOrNull().orEmpty()
            } else {
                transport.sendCommand("1001", 1500L).getOrNull().orEmpty()
            }

            if (sys == EcuSystemType.ENGINE || sys == EcuSystemType.TRANSMISSION) {
                when (val parsed = ObdProtocolParser.parseResponse(sessionRaw, 0x43)) {
                    is ObdProtocolParser.ObdParseResult.Success -> {
                        val dtcs = mutableListOf<String>()
                        parsed.frames.forEach { frame ->
                            val payload = frame.bytes.drop(1)
                            val start = if (payload.size % 2 == 1) 1 else 0
                            var i = start
                            while (i + 1 < payload.size) {
                                ObdProtocolParser.decodeDtcPair(payload[i], payload[i + 1])?.let { dtcs += it }
                                i += 2
                            }
                        }
                        results += EcuScanResult(
                            system = sys,
                            status = if (dtcs.isEmpty()) EcuScanStatus.ACCESSIBLE_OK else EcuScanStatus.ACCESSIBLE_FAULTS,
                            ecuAddress = "${sys.txHeader11Bit}/${sys.rxHeader11Bit}",
                            dtcCodes = dtcs.distinct(),
                            notes = "Verified via SAE J1979 Mode 03"
                        )
                    }
                    else -> {
                        results += EcuScanResult(
                            system = sys,
                            status = EcuScanStatus.INACCESSIBLE_NO_RESPONSE,
                            ecuAddress = "${sys.txHeader11Bit}/${sys.rxHeader11Bit}",
                            notes = "ECU did not respond on standard CAN ID ${sys.txHeader11Bit}."
                        )
                    }
                }
            } else {
                // Non-powertrain modules: check UDS 0x50 positive response or 0x7F negative response
                val udsResp = ObdProtocolParser.parseResponse(sessionRaw, 0x50)
                when (udsResp) {
                    is ObdProtocolParser.ObdParseResult.Success -> {
                        // Module responded to UDS 10 01; read UDS DTCs via 19 02 0F
                        val dtcRaw = transport.sendCommand("19020F", 2000L).getOrNull().orEmpty()
                        val dtcParsed = ObdProtocolParser.parseResponse(dtcRaw, 0x59)
                        val dtcs = if (dtcParsed is ObdProtocolParser.ObdParseResult.Success) {
                            extractUdsDtcs(dtcParsed.frames.firstOrNull()?.bytes.orEmpty())
                        } else emptyList()

                        results += EcuScanResult(
                            system = sys,
                            status = if (dtcs.isEmpty()) EcuScanStatus.ACCESSIBLE_OK else EcuScanStatus.ACCESSIBLE_FAULTS,
                            ecuAddress = "${sys.txHeader11Bit}/${sys.rxHeader11Bit}",
                            dtcCodes = dtcs,
                            notes = if (dtcParsed is ObdProtocolParser.ObdParseResult.Success)
                                "UDS 19 02 verified"
                            else
                                "UDS session opened; DTC sub-function requires OEM definition"
                        )
                    }
                    is ObdProtocolParser.ObdParseResult.NegativeResponse -> {
                        results += EcuScanResult(
                            system = sys,
                            status = EcuScanStatus.REQUIRES_OEM_PROTOCOL,
                            ecuAddress = "${sys.txHeader11Bit}/${sys.rxHeader11Bit}",
                            notes = "ECU answered ${udsResp.description} — OEM security/gateway required."
                        )
                    }
                    is ObdProtocolParser.ObdParseResult.TransportError -> {
                        results += EcuScanResult(
                            system = sys,
                            status = EcuScanStatus.INACCESSIBLE_NO_RESPONSE,
                            ecuAddress = "${sys.txHeader11Bit}/${sys.rxHeader11Bit}",
                            notes = "No response on ${sys.txHeader11Bit} (may use OEM address, MS-CAN, or gateway)."
                        )
                    }
                }
            }
        }

        // Restore standard functional broadcast OBD-II header (7DF) and clear filter
        transport.sendCommand("ATCRA", 1000L)
        transport.sendCommand("ATSH 7DF", 1000L)

        val accessible = results.count {
            it.status == EcuScanStatus.ACCESSIBLE_OK || it.status == EcuScanStatus.ACCESSIBLE_FAULTS
        }
        val totalDtcs = results.sumOf { it.dtcCodes.size }

        HealthScanSummary(
            timestampMs = System.currentTimeMillis(),
            accessibleCount = accessible,
            inaccessibleCount = results.size - accessible,
            totalDtcsFound = totalDtcs,
            results = results
        )
    }

    private fun extractUdsDtcs(bytes: List<Int>): List<String> {
        // UDS 59 02 <AvailabilityMask> [DTC_HI, DTC_MID, DTC_LO, STATUS]...
        if (bytes.size < 7) return emptyList()
        val list = mutableListOf<String>()
        var i = 3
        while (i + 3 < bytes.size) {
            ObdProtocolParser.decodeDtcPair(bytes[i], bytes[i + 1])?.let { list += it }
            i += 4
        }
        return list.distinct()
    }
}
