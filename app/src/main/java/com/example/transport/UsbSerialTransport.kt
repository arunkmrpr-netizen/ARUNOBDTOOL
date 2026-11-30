package com.example.transport

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import com.example.core.DiagnosticLogger
import com.example.hardware.ConnectionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException

class UsbSerialTransport(
    private val context: Context,
    private val usbDevice: UsbDevice,
    override val deviceLabel: String,
    private val logger: DiagnosticLogger,
    private val baudRate: Int = 38400
) : ObdTransport {

    companion object {
        private const val TAG = "USB-OTG"
        const val ACTION_USB_PERMISSION = "com.aistudio.arunobdpro.USB_PERMISSION"
    }

    override val connectionType: ConnectionType = ConnectionType.USB_OTG

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var inEndpoint: UsbEndpoint? = null
    private var outEndpoint: UsbEndpoint? = null
    private val mutex = Mutex()

    override val isConnected: Boolean
        get() = connection != null && inEndpoint != null && outEndpoint != null

    override suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = usbManager ?: throw IllegalStateException("USB Host service unavailable.")
            if (!manager.hasPermission(usbDevice)) {
                val flags = PendingIntent.FLAG_IMMUTABLE
                val pi = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION), flags)
                manager.requestPermission(usbDevice, pi)
                throw SecurityException("USB permission requested. Grant access in system dialog and tap Connect again.")
            }

            disconnectInternal()
            logger.info(TAG, "Opening USB OTG device VID=0x${usbDevice.vendorId.toString(16)} PID=0x${usbDevice.productId.toString(16)}")

            // Select data interface containing bulk IN & OUT endpoints
            var selectedIface: UsbInterface? = null
            var epIn: UsbEndpoint? = null
            var epOut: UsbEndpoint? = null

            for (i in 0 until usbDevice.interfaceCount) {
                val iface = usbDevice.getInterface(i)
                var candidateIn: UsbEndpoint? = null
                var candidateOut: UsbEndpoint? = null
                for (e in 0 until iface.endpointCount) {
                    val ep = iface.getEndpoint(e)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) candidateIn = ep
                        else if (ep.direction == UsbConstants.USB_DIR_OUT) candidateOut = ep
                    }
                }
                if (candidateIn != null && candidateOut != null) {
                    selectedIface = iface
                    epIn = candidateIn
                    epOut = candidateOut
                    break
                }
            }

            val iface = selectedIface ?: throw IOException("No bulk serial interface found on USB device.")
            val conn = manager.openDevice(usbDevice) ?: throw IOException("Failed to open USB device connection.")
            if (!conn.claimInterface(iface, true)) {
                conn.close()
                throw IOException("Failed to claim USB serial interface.")
            }

            connection = conn
            usbInterface = iface
            inEndpoint = epIn
            outEndpoint = epOut

            configureSerialChipset(conn, usbDevice.vendorId, baudRate)
            logger.info(TAG, "USB OTG serial link configured at $baudRate bps.")
        }.onFailure { err ->
            logger.error(TAG, "USB OTG connect failed: ${err.message}")
            disconnectInternal()
        }
    }

    private fun configureSerialChipset(conn: UsbDeviceConnection, vendorId: Int, baud: Int) {
        when (vendorId) {
            0x0403 -> { // FTDI FT232R / FT231X
                conn.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 500) // Reset
                conn.controlTransfer(0x40, 0x01, 0x0303, 0, null, 0, 500) // DTR/RTS
                val divisor = (3_000_000 / baud).coerceAtLeast(1)
                conn.controlTransfer(0x40, 0x03, divisor, 0, null, 0, 500) // Baud
            }
            0x10C4 -> { // Silicon Labs CP210x
                conn.controlTransfer(0x41, 0x00, 0x0001, 0, null, 0, 500) // Enable UART
                val baudBytes = byteArrayOf(
                    (baud and 0xFF).toByte(),
                    ((baud shr 8) and 0xFF).toByte(),
                    ((baud shr 16) and 0xFF).toByte(),
                    ((baud shr 24) and 0xFF).toByte()
                )
                conn.controlTransfer(0x41, 0x1E, 0, 0, baudBytes, 4, 500)
            }
            0x1A86 -> { // QinHeng CH340 / CH341
                conn.controlTransfer(0x40, 0xA1, 0, 0, null, 0, 500)
                conn.controlTransfer(0x40, 0xA4, 0x00DF.inv(), 0, null, 0, 500)
            }
            else -> { // Generic USB CDC-ACM SET_LINE_CODING
                val lineCoding = byteArrayOf(
                    (baud and 0xFF).toByte(),
                    ((baud shr 8) and 0xFF).toByte(),
                    ((baud shr 16) and 0xFF).toByte(),
                    ((baud shr 24) and 0xFF).toByte(),
                    0x00, // 1 stop bit
                    0x00, // No parity
                    0x08  // 8 data bits
                )
                conn.controlTransfer(0x21, 0x20, 0, 0, lineCoding, lineCoding.size, 500)
                conn.controlTransfer(0x21, 0x22, 0x0003, 0, null, 0, 500) // DTR | RTS
            }
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
    }

    private fun disconnectInternal() {
        runCatching { usbInterface?.let { connection?.releaseInterface(it) } }
        runCatching { connection?.close() }
        connection = null
        usbInterface = null
        inEndpoint = null
        outEndpoint = null
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): Result<String> =
        mutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = connection ?: throw IOException("USB connection closed.")
                    val epIn = inEndpoint ?: throw IOException("USB IN endpoint missing.")
                    val epOut = outEndpoint ?: throw IOException("USB OUT endpoint missing.")

                    val cleanCmd = command.trim()
                    logger.tx(TAG, cleanCmd)

                    val txBytes = (cleanCmd + "\r").toByteArray(Charsets.US_ASCII)
                    val written = conn.bulkTransfer(epOut, txBytes, txBytes.size, 1000)
                    if (written < 0) throw IOException("USB bulkTransfer write failed.")

                    val raw = withTimeout(timeoutMs) {
                        val sb = StringBuilder()
                        val rxBuf = ByteArray(epIn.maxPacketSize.coerceAtLeast(64))
                        while (true) {
                            val read = conn.bulkTransfer(epIn, rxBuf, rxBuf.size, 200)
                            if (read > 0) {
                                // Skip FTDI 2-byte modem status header if vendor is 0x0403
                                val offset = if (usbDevice.vendorId == 0x0403 && read >= 2) 2 else 0
                                if (read > offset) {
                                    sb.append(String(rxBuf, offset, read - offset, Charsets.US_ASCII))
                                    if (sb.contains('>')) break
                                }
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
                    logger.error(TAG, "USB CMD '$command' failed: ${err.message}")
                }
            }
        }
}
