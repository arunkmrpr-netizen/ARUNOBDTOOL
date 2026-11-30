package com.example.transport

import com.example.core.DiagnosticLogger
import com.example.hardware.ConnectionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

class WifiTcpTransport(
    private val host: String,
    private val port: Int,
    private val logger: DiagnosticLogger
) : ObdTransport {

    companion object {
        private const val TAG = "WIFI-TCP"
    }

    override val connectionType: ConnectionType = ConnectionType.WIFI_TCP
    override val deviceLabel: String = "Wi-Fi OBD ($host:$port)"

    private var socket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private val mutex = Mutex()

    override val isConnected: Boolean
        get() = socket?.isConnected == true && socket?.isClosed == false

    override suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            disconnectInternal()
            logger.info(TAG, "Connecting TCP socket to $host:$port…")
            val tcp = Socket()
            tcp.connect(InetSocketAddress(host, port), 5000)
            tcp.soTimeout = 3000
            tcp.tcpNoDelay = true
            socket = tcp
            inputStream = tcp.getInputStream()
            outputStream = tcp.getOutputStream()
            logger.info(TAG, "TCP socket connected to $host:$port.")
        }.onFailure { err ->
            logger.error(TAG, "Wi-Fi TCP connect failed: ${err.message}")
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
        mutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    val out = outputStream ?: throw IOException("Wi-Fi TCP output stream not open.")
                    val inp = inputStream ?: throw IOException("Wi-Fi TCP input stream not open.")

                    val cleanCmd = command.trim()
                    logger.tx(TAG, cleanCmd)

                    while (inp.available() > 0) {
                        inp.read()
                    }
                    out.write((cleanCmd + "\r").toByteArray(Charsets.US_ASCII))
                    out.flush()

                    val raw = withTimeout(timeoutMs) {
                        val sb = StringBuilder()
                        val buf = ByteArray(1024)
                        while (true) {
                            if (inp.available() > 0) {
                                val read = inp.read(buf)
                                if (read < 0) throw IOException("TCP socket closed by adapter.")
                                sb.append(String(buf, 0, read, Charsets.US_ASCII))
                                if (sb.contains('>')) break
                            } else {
                                kotlinx.coroutines.delay(15)
                            }
                        }
                        sb.toString()
                    }
                    val formatted = raw.replace("\r", " ").replace("\n", " ").replace(">", "").trim()
                    logger.rx(TAG, formatted)
                    formatted
                }.onFailure { err ->
                    logger.error(TAG, "Wi-Fi CMD '$command' failed: ${err.message}")
                }
            }
        }
}
