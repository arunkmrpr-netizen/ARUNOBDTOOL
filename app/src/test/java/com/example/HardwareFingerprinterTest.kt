package com.example

import com.example.core.DiagnosticLogger
import com.example.hardware.AdapterFamily
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionType
import com.example.hardware.DiscoveredDevice
import com.example.hardware.HardwareFingerprinter
import com.example.transport.ObdTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareFingerprinterTest {

    private class FakeTransport(
        override val connectionType: ConnectionType,
        override val deviceLabel: String,
        private val responses: Map<String, String>
    ) : ObdTransport {
        override var isConnected: Boolean = true
        override suspend fun connect(): Result<Unit> = Result.success(Unit)
        override suspend fun disconnect() { isConnected = false }
        override suspend fun sendCommand(command: String, timeoutMs: Long): Result<String> {
            val reply = responses[command.trim()]
                ?: return Result.failure(IllegalStateException("Timeout"))
            return Result.success(reply)
        }
    }

    @Test
    fun `identifies STN adapter and verifies ECU 0100 handshake`() = runTest {
        val logger = DiagnosticLogger()
        val fingerprinter = HardwareFingerprinter(logger)
        val device = DiscoveredDevice("bt_1", "OBDLink LX", "00:11:22:33:44:55", ConnectionType.BLUETOOTH_CLASSIC)
        val transport = FakeTransport(
            ConnectionType.BLUETOOTH_CLASSIC,
            "OBDLink LX",
            mapOf(
                "ATZ" to "ELM327 v1.4b",
                "ATE0" to "OK",
                "ATL0" to "OK",
                "ATS0" to "OK",
                "ATH1" to "OK",
                "ATAT1" to "OK",
                "ATI" to "ELM327 v1.4b",
                "AT@1" to "OBDLink LX",
                "STDI" to "STN1155 r4.3.2",
                "STSN" to "115500987654",
                "ATRV" to "12.6V",
                "ATSP0" to "OK",
                "0100" to "7E8 06 41 00 BE 3E A8 13",
                "ATDP" to "AUTO, ISO 15765-4 (CAN 11/500)",
                "ATDPN" to "A6"
            )
        )

        val identity = fingerprinter.identifyAndValidate(transport, device)
        assertEquals(ConnectionState.CONNECTED, identity.connectionState)
        assertEquals(AdapterFamily.STN_BASED, identity.adapterFamily)
        assertTrue(identity.capabilities.highSpeedStnCommands)
        assertEquals(12.6, identity.batteryVoltageVolts ?: 0.0, 0.01)
        assertEquals(true, identity.lastTestPassed)
    }

    @Test
    fun `detects ThinkDiag proprietary dongle and refuses false connected state`() = runTest {
        val logger = DiagnosticLogger()
        val fingerprinter = HardwareFingerprinter(logger)
        val device = DiscoveredDevice(
            id = "ble_think",
            name = "THINKDIAG 979860012345",
            address = "AA:BB:CC:DD:EE:FF",
            connectionType = ConnectionType.BLE,
            isThinkCarHint = true
        )
        val transport = FakeTransport(
            ConnectionType.BLE,
            device.name,
            emptyMap() // Proprietary ThinkDiag ignores ELM ATZ/ATE0
        )

        val identity = fingerprinter.identifyAndValidate(transport, device)
        assertEquals(ConnectionState.PROPRIETARY_LIMITATION, identity.connectionState)
        assertEquals(AdapterFamily.THINKCAR_PROPRIETARY, identity.adapterFamily)
        assertFalse(identity.capabilities.standardObd2Supported)
        assertEquals(false, identity.lastTestPassed)
        assertTrue(identity.limitationMessage?.contains("THINKCAR") == true)
    }
}
