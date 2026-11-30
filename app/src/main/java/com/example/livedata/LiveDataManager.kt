package com.example.livedata

import com.example.obd.ObdPids
import com.example.obd.ObdServiceEngine
import com.example.obd.PidDefinition
import com.example.transport.ObdTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LivePidStats(
    val pid: PidDefinition,
    val current: Double? = null,
    val min: Double? = null,
    val max: Double? = null,
    val sum: Double = 0.0,
    val sampleCount: Int = 0,
    val history: List<Double> = emptyList()
) {
    val average: Double?
        get() = if (sampleCount > 0) sum / sampleCount else null
}

data class LiveDataState(
    val supportedPids: List<PidDefinition> = emptyList(),
    val unavailablePids: List<PidDefinition> = ObdPids.ALL_STANDARD_PIDS,
    val selectedPidHexes: Set<String> = setOf("0C", "0D", "05", "11", "42"),
    val statsByPid: Map<String, LivePidStats> = emptyMap(),
    val isStreaming: Boolean = false,
    val refreshHz: Int = 4,
    val lastUpdatedMs: Long? = null,
    val csvBufferRows: List<String> = emptyList()
)

class LiveDataManager(private val obdService: ObdServiceEngine) {

    private val _state = MutableStateFlow(LiveDataState())
    val state: StateFlow<LiveDataState> = _state.asStateFlow()

    private var pollingJob: Job? = null
    private val csvTimeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun updateSupportedPids(supportedBytes: Set<Int>) {
        val supported = ObdPids.ALL_STANDARD_PIDS.filter { it.pidByte in supportedBytes }
        val unavailable = ObdPids.ALL_STANDARD_PIDS.filter { it.pidByte !in supportedBytes }
        val defaultSelection = supported.take(5).map { it.pidHex }.toSet()
        _state.update { current ->
            current.copy(
                supportedPids = supported,
                unavailablePids = unavailable,
                selectedPidHexes = current.selectedPidHexes.intersect(supported.map { it.pidHex }.toSet())
                    .ifEmpty { defaultSelection },
                statsByPid = supported.associate { it.pidHex to LivePidStats(it) }
            )
        }
    }

    fun togglePidSelection(pidHex: String) {
        _state.update { s ->
            val next = if (pidHex in s.selectedPidHexes) s.selectedPidHexes - pidHex else s.selectedPidHexes + pidHex
            s.copy(selectedPidHexes = next)
        }
    }

    fun setRefreshHz(hz: Int) {
        _state.update { it.copy(refreshHz = hz.coerceIn(1, 10)) }
    }

    fun resetStats() {
        _state.update { s ->
            s.copy(
                statsByPid = s.supportedPids.associate { it.pidHex to LivePidStats(it) },
                csvBufferRows = emptyList()
            )
        }
    }

    fun startStreaming(scope: CoroutineScope, transport: ObdTransport) {
        stopStreaming()
        _state.update { it.copy(isStreaming = true) }
        pollingJob = scope.launch {
            while (isActive && transport.isConnected) {
                val snapshot = _state.value
                val activePids = snapshot.supportedPids.filter { it.pidHex in snapshot.selectedPidHexes }
                if (activePids.isEmpty()) {
                    delay(300)
                    continue
                }
                val cycleStart = System.currentTimeMillis()
                val rowValues = mutableListOf<String>()
                for (pid in activePids) {
                    if (!isActive || !transport.isConnected) break
                    val value = obdService.readSinglePid(transport, pid)
                    if (value != null) {
                        recordSample(pid, value)
                        rowValues += "${pid.shortLabel}=${String.format(Locale.US, "%.2f", value)}"
                    }
                }
                if (rowValues.isNotEmpty()) {
                    val csvLine = "${csvTimeFmt.format(Date())},${rowValues.joinToString(",")}"
                    _state.update { s ->
                        s.copy(
                            lastUpdatedMs = System.currentTimeMillis(),
                            csvBufferRows = (s.csvBufferRows + csvLine).takeLast(1500)
                        )
                    }
                }
                val targetPeriodMs = (1000L / _state.value.refreshHz.coerceIn(1, 10))
                val elapsed = System.currentTimeMillis() - cycleStart
                val remaining = targetPeriodMs - elapsed
                if (remaining > 0) delay(remaining)
            }
            _state.update { it.copy(isStreaming = false) }
        }
    }

    fun stopStreaming() {
        pollingJob?.cancel()
        pollingJob = null
        _state.update { it.copy(isStreaming = false) }
    }

    private fun recordSample(pid: PidDefinition, value: Double) {
        _state.update { s ->
            val prev = s.statsByPid[pid.pidHex] ?: LivePidStats(pid)
            val updated = prev.copy(
                current = value,
                min = prev.min?.let { minOf(it, value) } ?: value,
                max = prev.max?.let { maxOf(it, value) } ?: value,
                sum = prev.sum + value,
                sampleCount = prev.sampleCount + 1,
                history = (prev.history + value).takeLast(60)
            )
            s.copy(statsByPid = s.statsByPid + (pid.pidHex to updated))
        }
    }

    fun buildCsvExport(): String {
        val sb = StringBuilder()
        sb.appendLine("Timestamp,TelemetryReadings")
        _state.value.csvBufferRows.forEach { sb.appendLine(it) }
        return sb.toString()
    }
}
