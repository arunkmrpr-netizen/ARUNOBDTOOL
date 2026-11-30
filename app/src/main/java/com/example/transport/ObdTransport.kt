package com.example.transport

import com.example.hardware.ConnectionType

interface ObdTransport {
    val connectionType: ConnectionType
    val deviceLabel: String
    val isConnected: Boolean

    suspend fun connect(): Result<Unit>
    suspend fun disconnect()
    suspend fun sendCommand(command: String, timeoutMs: Long = 2500L): Result<String>
}
