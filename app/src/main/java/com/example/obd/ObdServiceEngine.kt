package com.example.obd

import com.example.core.DiagnosticLogger
import com.example.transport.ObdTransport

enum class DtcCategory(val label: String, val modeCommand: String, val responseSid: Int) {
    STORED("Stored (Mode 03)", "03", 0x43),
    PENDING("Pending (Mode 07)", "07", 0x47),
    PERMANENT("Permanent (Mode 0A)", "0A", 0x4A)
}

data class RawDtcResult(
    val code: String,
    val ecuId: String,
    val category: DtcCategory
)

data class ReadinessMonitor(
    val name: String,
    val supported: Boolean,
    val complete: Boolean
)

data class ReadinessStatus(
    val milOn: Boolean,
    val dtcCount: Int,
    val isCompressionIgnition: Boolean,
    val monitors: List<ReadinessMonitor>
)

data class FreezeFrameSnapshot(
    val triggerDtc: String?,
    val values: Map<PidDefinition, Double>
)

data class Mode06TestResult(
    val testId: String,
    val componentId: String,
    val measuredValue: Int,
    val minLimit: Int,
    val maxLimit: Int,
    val passed: Boolean
)

data class VehicleEcuInfo(
    val vin: String? = null,
    val calibrationIds: List<String> = emptyList(),
    val cvnList: List<String> = emptyList(),
    val ecuNames: List<String> = emptyList(),
    val obdStandard: String? = null
)

class ObdServiceEngine(private val logger: DiagnosticLogger) {

    companion object {
        private const val TAG = "OBD-SVC"
    }

    suspend fun discoverSupportedPids(transport: ObdTransport): Result<Set<Int>> = runCatching {
        val supported = mutableSetOf<Int>()
        val bitmaskBases = listOf(0x00, 0x20, 0x40, 0x60)
        for (base in bitmaskBases) {
            val cmd = "01${base.toString(16).padStart(2, '0').uppercase()}"
            val raw = transport.sendCommand(cmd, 3000L).getOrElse {
                if (base == 0x00) throw it else break
            }
            when (val parsed = ObdProtocolParser.parseResponse(raw, 0x41)) {
                is ObdProtocolParser.ObdParseResult.Success -> {
                    val frame = parsed.frames.first()
                    if (frame.bytes.size >= 6 && frame.bytes[1] == base) {
                        val mask = ObdPids.decodeSupportedPidBitmask(base, frame.bytes.drop(2).take(4))
                        supported.addAll(mask)
                        if (!mask.contains(base + 0x20)) break
                    } else break
                }
                else -> if (base == 0x00) {
                    throw IllegalStateException("ECU did not answer supported PID query ($cmd).")
                } else break
            }
        }
        logger.info(TAG, "Vehicle supports ${supported.size} Mode 01 PIDs.")
        supported
    }

    suspend fun readSinglePid(transport: ObdTransport, pid: PidDefinition): Double? {
        val raw = transport.sendCommand("01${pid.pidHex}", 2000L).getOrNull() ?: return null
        val parsed = ObdProtocolParser.parseResponse(raw, 0x41)
        if (parsed is ObdProtocolParser.ObdParseResult.Success) {
            val bytes = parsed.frames.firstOrNull()?.bytes ?: return null
            if (bytes.size >= 2 + pid.expectedDataBytes && bytes[1] == pid.pidByte) {
                return pid.decode(bytes.drop(2))
            }
        }
        return null
    }

    suspend fun readDtcs(transport: ObdTransport, category: DtcCategory): Result<List<RawDtcResult>> = runCatching {
        val raw = transport.sendCommand(category.modeCommand, 4000L).getOrThrow()
        when (val parsed = ObdProtocolParser.parseResponse(raw, category.responseSid)) {
            is ObdProtocolParser.ObdParseResult.Success -> {
                val results = mutableListOf<RawDtcResult>()
                parsed.frames.forEach { frame ->
                    // ISO 15765 Mode 03/07/0A: [SID, count_or_bytes...] or [SID, DTC_HI, DTC_LO...]
                    val payload = frame.bytes.drop(1)
                    val startOffset = if (payload.size % 2 == 1) 1 else 0
                    var i = startOffset
                    while (i + 1 < payload.size) {
                        val code = ObdProtocolParser.decodeDtcPair(payload[i], payload[i + 1])
                        if (code != null) {
                            results += RawDtcResult(code, frame.ecuHeader, category)
                        }
                        i += 2
                    }
                }
                results.distinctBy { "${it.ecuId}_${it.code}_${it.category}" }
            }
            is ObdProtocolParser.ObdParseResult.NegativeResponse -> {
                if (parsed.nrc == 0x11 || parsed.nrc == 0x12) emptyList()
                else throw IllegalStateException("${category.label}: ${parsed.description}")
            }
            is ObdProtocolParser.ObdParseResult.TransportError -> {
                if (parsed.message.contains("NO DATA", ignoreCase = true)) emptyList()
                else throw IllegalStateException(parsed.message)
            }
        }
    }

    suspend fun clearDtcs(transport: ObdTransport): Result<Unit> = runCatching {
        logger.warn(TAG, "Sending OBD-II Mode 04 (Clear DTCs & Reset Readiness Monitors)…")
        val raw = transport.sendCommand("04", 4000L).getOrThrow()
        when (val parsed = ObdProtocolParser.parseResponse(raw, 0x44)) {
            is ObdProtocolParser.ObdParseResult.Success -> {
                logger.info(TAG, "Mode 04 acknowledged by ECU.")
            }
            is ObdProtocolParser.ObdParseResult.NegativeResponse -> {
                throw IllegalStateException("ECU rejected Mode 04 clear: ${parsed.description}")
            }
            is ObdProtocolParser.ObdParseResult.TransportError -> {
                throw IllegalStateException("Clear DTC failed: ${parsed.message}")
            }
        }
    }

    suspend fun readReadiness(transport: ObdTransport): Result<ReadinessStatus> = runCatching {
        val raw = transport.sendCommand("0101", 3000L).getOrThrow()
        val parsed = ObdProtocolParser.parseResponse(raw, 0x41)
        if (parsed !is ObdProtocolParser.ObdParseResult.Success) {
            throw IllegalStateException("Mode 01 PID 01 readiness unavailable.")
        }
        val b = parsed.frames.first().bytes.drop(2)
        if (b.size < 4) throw IllegalStateException("Incomplete 0101 readiness payload.")
        val byteA = b[0]
        val byteB = b[1]
        val byteC = b[2]
        val byteD = b[3]
        val milOn = (byteA and 0x80) != 0
        val dtcCount = byteA and 0x7F
        val isDiesel = (byteB and 0x08) != 0

        val monitors = mutableListOf(
            ReadinessMonitor("Misfire", (byteB and 0x01) != 0, (byteB and 0x10) == 0),
            ReadinessMonitor("Fuel System", (byteB and 0x02) != 0, (byteB and 0x20) == 0),
            ReadinessMonitor("Comprehensive Components", (byteB and 0x04) != 0, (byteB and 0x40) == 0)
        )
        val sparkNames = listOf(
            "Catalyst", "Heated Catalyst", "Evaporative System", "Secondary Air System",
            "A/C Refrigerant", "O2 Sensor", "O2 Sensor Heater", "EGR / VVT System"
        )
        val dieselNames = listOf(
            "NMHC Catalyst", "NOx / SCR Aftertreatment", "Reserved", "Boost Pressure",
            "Reserved", "Exhaust Gas Sensor", "PM Filter (DPF)", "EGR / VVT System"
        )
        val names = if (isDiesel) dieselNames else sparkNames
        for (bit in 0 until 8) {
            if (names[bit] != "Reserved") {
                val supp = ((byteC shr bit) and 1) == 1
                val incomplete = ((byteD shr bit) and 1) == 1
                monitors += ReadinessMonitor(names[bit], supp, !incomplete)
            }
        }
        ReadinessStatus(milOn, dtcCount, isDiesel, monitors)
    }

    suspend fun readFreezeFrame(transport: ObdTransport): Result<FreezeFrameSnapshot> = runCatching {
        val dtcRaw = transport.sendCommand("020200", 2500L).getOrNull().orEmpty()
        var triggerDtc: String? = null
        val dtcParsed = ObdProtocolParser.parseResponse(dtcRaw, 0x42)
        if (dtcParsed is ObdProtocolParser.ObdParseResult.Success) {
            val bytes = dtcParsed.frames.first().bytes
            if (bytes.size >= 5) {
                triggerDtc = ObdProtocolParser.decodeDtcPair(bytes[3], bytes[4])
            }
        }
        val values = linkedMapOf<PidDefinition, Double>()
        val ffPids = listOf("04", "05", "06", "07", "0B", "0C", "0D", "0F", "11")
        for (pidHex in ffPids) {
            val def = ObdPids.findByHex(pidHex) ?: continue
            val raw = transport.sendCommand("02${pidHex}00", 1500L).getOrNull() ?: continue
            val p = ObdProtocolParser.parseResponse(raw, 0x42)
            if (p is ObdProtocolParser.ObdParseResult.Success) {
                val bytes = p.frames.first().bytes
                if (bytes.size >= 3 + def.expectedDataBytes) {
                    values[def] = def.decode(bytes.drop(3))
                }
            }
        }
        FreezeFrameSnapshot(triggerDtc, values)
    }

    suspend fun readMode06Monitors(transport: ObdTransport): Result<List<Mode06TestResult>> = runCatching {
        val raw = transport.sendCommand("0600", 3000L).getOrThrow()
        when (val parsed = ObdProtocolParser.parseResponse(raw, 0x46)) {
            is ObdProtocolParser.ObdParseResult.Success -> {
                val frame = parsed.frames.first().bytes.drop(2).take(4)
                val supportedMids = ObdPids.decodeSupportedPidBitmask(0x00, frame)
                val tests = mutableListOf<Mode06TestResult>()
                for (mid in supportedMids.take(8)) {
                    val midHex = mid.toString(16).padStart(2, '0').uppercase()
                    val mRaw = transport.sendCommand("06$midHex", 2500L).getOrNull() ?: continue
                    val mp = ObdProtocolParser.parseResponse(mRaw, 0x46)
                    if (mp is ObdProtocolParser.ObdParseResult.Success) {
                        val payload = mp.frames.first().bytes.drop(1)
                        var idx = 0
                        while (idx + 8 < payload.size) {
                            val tid = payload[idx + 1]
                            val valWord = (payload[idx + 3] shl 8) or payload[idx + 4]
                            val minWord = (payload[idx + 5] shl 8) or payload[idx + 6]
                            val maxWord = (payload[idx + 7] shl 8) or payload[idx + 8]
                            tests += Mode06TestResult(
                                testId = "MID 0x$midHex / TID 0x${tid.toString(16).uppercase()}",
                                componentId = "UAS 0x${payload[idx + 2].toString(16).uppercase()}",
                                measuredValue = valWord,
                                minLimit = minWord,
                                maxLimit = maxWord,
                                passed = valWord in minWord..maxWord
                            )
                            idx += 9
                        }
                    }
                }
                tests
            }
            is ObdProtocolParser.ObdParseResult.NegativeResponse -> {
                throw IllegalStateException("Mode 06: ${parsed.description}")
            }
            is ObdProtocolParser.ObdParseResult.TransportError -> {
                throw IllegalStateException("Mode 06: ${parsed.message}")
            }
        }
    }

    suspend fun readVehicleEcuInfo(transport: ObdTransport): Result<VehicleEcuInfo> = runCatching {
        val vin = readAsciiMode09(transport, "0902")?.takeLast(17)
        val calId = readAsciiMode09(transport, "0904")?.let { listOf(it) } ?: emptyList()
        val ecuName = readAsciiMode09(transport, "090A")?.let { listOf(it) } ?: emptyList()
        val cvnRaw = transport.sendCommand("0906", 2500L).getOrNull().orEmpty()
        val cvnList = when (val p = ObdProtocolParser.parseResponse(cvnRaw, 0x49)) {
            is ObdProtocolParser.ObdParseResult.Success -> {
                val bytes = p.frames.first().bytes.drop(3)
                if (bytes.size >= 4) {
                    listOf(bytes.take(4).joinToString("") { it.toString(16).padStart(2, '0').uppercase() })
                } else emptyList()
            }
            else -> emptyList()
        }
        val stdRaw = transport.sendCommand("011C", 1500L).getOrNull().orEmpty()
        val obdStd = when (val p = ObdProtocolParser.parseResponse(stdRaw, 0x41)) {
            is ObdProtocolParser.ObdParseResult.Success -> {
                val code = p.frames.first().bytes.getOrNull(2)
                describeObdStandard(code)
            }
            else -> null
        }
        VehicleEcuInfo(vin, calId, cvnList, ecuName, obdStd)
    }

    private suspend fun readAsciiMode09(transport: ObdTransport, cmd: String): String? {
        val raw = transport.sendCommand(cmd, 3500L).getOrNull() ?: return null
        val parsed = ObdProtocolParser.parseResponse(raw, 0x49)
        if (parsed is ObdProtocolParser.ObdParseResult.Success) {
            val bytes = parsed.frames.first().bytes.drop(3) // skip 49, PID, NODI
            val chars = bytes.filter { it in 0x20..0x7E }.map { it.toChar() }.joinToString("").trim()
            return chars.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun describeObdStandard(code: Int?): String? = when (code) {
        1 -> "OBD-II (CARB)"
        2 -> "OBD (EPA)"
        3 -> "OBD and OBD-II"
        6 -> "EOBD (Europe)"
        7 -> "EOBD and OBD-II"
        11 -> "JOBD (Japan)"
        17 -> "EMD / OBD-II"
        else -> code?.let { "SAE J1979 Std #$it" }
    }
}
