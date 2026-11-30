package com.example.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import com.example.core.DiagnosticLogger
import com.example.hardware.ConnectionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothSppTransport(
    private val bluetoothAdapter: BluetoothAdapter?,
    private val macAddress: String,
    override val deviceLabel: String,
    private val logger: DiagnosticLogger
) : ObdTransport {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val TAG = "BT-SPP"
    }

    override val connectionType: ConnectionType = ConnectionType.BLUETOOTH_CLASSIC

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    override val isConnected: Boolean
        get() = socket?.isConnected == true

    @SuppressLint("MissingPermission")
    override suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val adapter = bluetoothAdapter
                ?: throw IllegalStateException("Bluetooth adapter is unavailable on this device.")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth is turned off. Enable Bluetooth to connect.")
            }
            disconnectInternal()
            logger.info(TAG, "Opening RFCOMM SPP socket to $deviceLabel ($macAddress)")
            val device = adapter.getRemoteDevice(macAddress)
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            val btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            btSocket.connect()
            socket = btSocket
            inputStream = btSocket.inputStream
            outputStream = btSocket.outputStream
            logger.info(TAG, "RFCOMM SPP link established.")
        }.onFailure { err ->
            logger.error(TAG, "SPP connect failed: ${err.message}")
            disconnectInternal()
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
    }

    private fun disconnectInternal() {
        runCatching { inputStream?.close() }
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        inputStream = null
        outputStream = null
        socket = null
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val out = outputStream ?: throw IOException("Bluetooth SPP output stream not open.")
                val inp = inputStream ?: throw IOException("Bluetooth SPP input stream not open.")

                val cleanCmd = command.trim()
                logger.tx(TAG, cleanCmd)

                // Drain stale bytes if any
                while (inp.available() > 0) {
                    inp.read()
                }

                out.write((cleanCmd + "\r").toByteArray(Charsets.US_ASCII))
                out.flush()

                val response = withTimeout(timeoutMs) {
                    val sb = StringBuilder()
                    val buffer = ByteArray(1024)
                    while (true) {
                        if (inp.available() > 0) {
                            val read = inp.read(buffer)
                            if (read < 0) throw IOException("Bluetooth stream closed by adapter.")
                            val chunk = String(buffer, 0, read, Charsets.US_ASCII)
                            sb.append(chunk)
                            if (sb.contains('>')) break
                        } else {
                            kotlinx.coroutines.delay(15)
                        }
                    }
                    sb.toString()
                }
                val formatted = response.replace("\r", " ").replace("\n", " ").replace(">", "").trim()
                logger.rx(TAG, formatted)
                formatted
            }.onFailure { err ->
                logger.error(TAG, "CMD '$command' failed: ${err.message}")
            }
        }
}
