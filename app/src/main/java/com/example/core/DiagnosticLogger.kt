package com.example.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel { INFO, TX, RX, WARN, ERROR }

data class DiagnosticLogEntry(
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String
)

class DiagnosticLogger(private val maxEntries: Int = 500) {
    private val _logs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val logs: StateFlow<List<DiagnosticLogEntry>> = _logs.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun log(level: LogLevel, tag: String, message: String) {
        val entry = DiagnosticLogEntry(
            timestamp = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = message
        )
        _logs.update { current ->
            (current + entry).takeLast(maxEntries)
        }
    }

    fun info(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun tx(tag: String, message: String) = log(LogLevel.TX, tag, message)
    fun rx(tag: String, message: String) = log(LogLevel.RX, tag, message)
    fun warn(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    fun error(tag: String, message: String) = log(LogLevel.ERROR, tag, message)

    fun clear() {
        _logs.value = emptyList()
    }
}
