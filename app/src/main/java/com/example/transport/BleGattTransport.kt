package com.example.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.example.core.DiagnosticLogger
import com.example.hardware.ConnectionType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

class BleGattTransport(
    private val context: Context,
    private val bluetoothAdapter: BluetoothAdapter?,
    private val macAddress: String,
    override val deviceLabel: String,
    private val logger: DiagnosticLogger
) : ObdTransport {

    companion object {
        private const val TAG = "BLE-GATT"
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        // Known BLE OBD UART / ThinkCar / Vgate / Veepeak / Nordic GATT service UUIDs
        private val CANDIDATE_SERVICES = listOf(
            UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
            UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
            UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"), // Vgate/iCar BLE
            UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"), // Nordic UART
            UUID.fromString("000018f0-0000-1000-8000-00805f9b34fb")  // Dual-mode OBD
        )
    }

    override val connectionType: ConnectionType = ConnectionType.BLE

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var connectedFlag = false

    private var connectDeferred: CompletableDeferred<Unit>? = null
    private var responseDeferred: CompletableDeferred<String>? = null
    private val responseBuffer = StringBuilder()
    private val cmdMutex = Mutex()

    override val isConnected: Boolean
        get() = connectedFlag && gatt != null && writeChar != null

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                connectedFlag = false
                connectDeferred?.completeExceptionally(
                    IOException("BLE GATT connection error (status=$status)")
                )
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                logger.info(TAG, "GATT connected; discovering services…")
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectedFlag = false
                logger.warn(TAG, "BLE GATT disconnected.")
                connectDeferred?.completeExceptionally(IOException("BLE device disconnected."))
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                connectDeferred?.completeExceptionally(
                    IOException("BLE service discovery failed (status=$status)")
                )
                return
            }
            val services = g.services.orEmpty()
            logger.info(TAG, "Discovered ${services.size} GATT services.")
            val matched = services.firstOrNull { it.uuid in CANDIDATE_SERVICES }
                ?: services.firstOrNull { svc ->
                    svc.characteristics.any { c ->
                        (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0 ||
                            c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) &&
                            svc.characteristics.any { n ->
                                n.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
                            }
                    }
                }

            if (matched == null) {
                connectDeferred?.completeExceptionally(
                    IllegalStateException(
                        "No compatible BLE UART/OBD GATT service found. Device may use a proprietary encrypted BLE protocol."
                    )
                )
                return
            }

            val chars = matched.characteristics
            writeChar = chars.firstOrNull {
                (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) ||
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0)
            }
            notifyChar = chars.firstOrNull {
                (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) ||
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0)
            }

            val nChar = notifyChar
            if (writeChar == null || nChar == null) {
                connectDeferred?.completeExceptionally(
                    IllegalStateException("GATT service ${matched.uuid} lacks TX/RX characteristics.")
                )
                return
            }

            g.setCharacteristicNotification(nChar, true)
            val cccd = nChar.getDescriptor(CCCD_UUID)
            if (cccd != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(cccd)
                }
            } else {
                connectedFlag = true
                connectDeferred?.complete(Unit)
            }
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                connectedFlag = true
                logger.info(TAG, "BLE notifications enabled.")
                connectDeferred?.complete(Unit)
            } else {
                connectDeferred?.completeExceptionally(
                    IOException("Failed to enable BLE notifications (status=$status)")
                )
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: return
            handleIncomingBytes(data)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value)
        }
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
        val text = String(bytes, Charsets.US_ASCII)
        synchronized(responseBuffer) {
            responseBuffer.append(text)
            if (responseBuffer.contains('>')) {
                val full = responseBuffer.toString()
                responseBuffer.clear()
                responseDeferred?.complete(full)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val adapter = bluetoothAdapter
                ?: throw IllegalStateException("Bluetooth adapter is unavailable.")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth is disabled.")
            }
            disconnectInternal()
            val deferred = CompletableDeferred<Unit>()
            connectDeferred = deferred
            val device = adapter.getRemoteDevice(macAddress)
            logger.info(TAG, "Connecting BLE GATT to $deviceLabel ($macAddress)…")
            gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, false, gattCallback, android.bluetooth.BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, false, gattCallback)
            }
            withTimeout(12_000L) {
                deferred.await()
            }
        }.onFailure { err ->
            logger.error(TAG, "BLE connect failed: ${err.message}")
            disconnectInternal()
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        connectedFlag = false
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
        notifyChar = null
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendCommand(command: String, timeoutMs: Long): Result<String> =
        cmdMutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    val g = gatt ?: throw IOException("BLE GATT not connected.")
                    val wChar = writeChar ?: throw IOException("BLE write characteristic missing.")
                    val cleanCmd = command.trim()
                    logger.tx(TAG, cleanCmd)

                    synchronized(responseBuffer) { responseBuffer.clear() }
                    val deferred = CompletableDeferred<String>()
                    responseDeferred = deferred

                    val payload = (cleanCmd + "\r").toByteArray(Charsets.US_ASCII)
                    val writeOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val writeType = if (wChar.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) {
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        } else {
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        }
                        g.writeCharacteristic(wChar, payload, writeType) == BluetoothStatusCodes.SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        wChar.value = payload
                        @Suppress("DEPRECATION")
                        g.writeCharacteristic(wChar)
                    }
                    if (!writeOk) {
                        throw IOException("BLE characteristic write failed.")
                    }

                    val raw = withTimeout(timeoutMs) { deferred.await() }
                    val formatted = raw.replace("\r", " ").replace("\n", " ").replace(">", "").trim()
                    logger.rx(TAG, formatted)
                    formatted
                }.onFailure { err ->
                    logger.error(TAG, "BLE CMD '$command' failed: ${err.message}")
                }
            }
        }
}
