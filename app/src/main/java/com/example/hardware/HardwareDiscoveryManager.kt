package com.example.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.example.core.DiagnosticLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HardwareDiscoveryManager(
    private val context: Context,
    private val logger: DiagnosticLogger
) {
    companion object {
        private const val TAG = "HW-DISC"
        private val THINKCAR_NAME_TOKENS = listOf(
            "THINKCAR", "THINKDIAG", "THINKTOOL", "THINKDRIVER", "THINKSAFE",
            "MUZICAR", "MUCAR", "LAUNCH", "DBSCAR", "EASYDIAG", "GOLO"
        )
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private val _usbDevicesMap = mutableMapOf<String, UsbDevice>()

    fun getUsbDevice(id: String): UsbDevice? = _usbDevicesMap[id]

    @SuppressLint("MissingPermission")
    fun refreshBondedAndUsbAndWifi(wifiHost: String, wifiPort: Int, hasBluetoothPermission: Boolean) {
        val list = mutableListOf<DiscoveredDevice>()

        // 1. Bonded Bluetooth Classic / Dual-mode devices
        if (hasBluetoothPermission && bluetoothAdapter?.isEnabled == true) {
            val bonded = runCatching { bluetoothAdapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
            bonded.forEach { dev ->
                val name = dev.name ?: "Bluetooth Device"
                val connType = when (dev.type) {
                    BluetoothDevice.DEVICE_TYPE_LE -> ConnectionType.BLE
                    else -> ConnectionType.BLUETOOTH_CLASSIC
                }
                list += DiscoveredDevice(
                    id = "bt_${dev.address}",
                    name = name,
                    address = dev.address,
                    connectionType = connType,
                    isThinkCarHint = isThinkCarName(name)
                )
            }
            logger.info(TAG, "Enumerated ${bonded.size} paired Bluetooth device(s).")
        } else {
            logger.warn(TAG, "Bluetooth disabled or BLUETOOTH_CONNECT permission not granted; skipping BT enumeration.")
        }

        // 2. USB Host OTG devices
        _usbDevicesMap.clear()
        val usbList = usbManager?.deviceList?.values.orEmpty()
        usbList.forEach { usb ->
            val key = "usb_${usb.deviceName}"
            _usbDevicesMap[key] = usb
            val chipset = identifyUsbChipset(usb.vendorId)
            val label = usb.productName ?: "USB OBD Serial (${chipset})"
            list += DiscoveredDevice(
                id = key,
                name = label,
                address = "VID:0x${usb.vendorId.toString(16).uppercase()} PID:0x${usb.productId.toString(16).uppercase()}",
                connectionType = ConnectionType.USB_OTG,
                vendorId = usb.vendorId,
                productId = usb.productId,
                chipsetHint = chipset,
                isThinkCarHint = isThinkCarName(label) || usb.vendorId == 0x0483 && isThinkCarName(usb.manufacturerName)
            )
        }
        if (usbList.isNotEmpty()) {
            logger.info(TAG, "Enumerated ${usbList.size} USB OTG device(s).")
        }

        // 3. Configured Wi-Fi OBD endpoint
        list += DiscoveredDevice(
            id = "wifi_${wifiHost}_$wifiPort",
            name = "Wi-Fi OBD Adapter",
            address = "$wifiHost:$wifiPort",
            connectionType = ConnectionType.WIFI_TCP
        )

        _discoveredDevices.value = list.distinctBy { it.id }
    }

    @SuppressLint("MissingPermission")
    suspend fun scanBleAdapters(durationMs: Long = 4000L, hasScanPermission: Boolean) {
        if (!hasScanPermission) {
            logger.warn(TAG, "BLUETOOTH_SCAN permission not granted; cannot run BLE scan.")
            return
        }
        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null || bluetoothAdapter?.isEnabled != true) {
            logger.warn(TAG, "BLE scanner unavailable or Bluetooth is off.")
            return
        }

        logger.info(TAG, "Starting BLE scan for ${durationMs / 1000}s…")
        val found = mutableMapOf<String, DiscoveredDevice>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = result.scanRecord?.deviceName ?: dev.name ?: return
                val id = "ble_${dev.address}"
                found[id] = DiscoveredDevice(
                    id = id,
                    name = name,
                    address = dev.address,
                    connectionType = ConnectionType.BLE,
                    rssi = result.rssi,
                    isThinkCarHint = isThinkCarName(name)
                )
            }
        }

        runCatching {
            scanner.startScan(callback)
            delay(durationMs)
            scanner.stopScan(callback)
        }.onFailure {
            logger.error(TAG, "BLE scan error: ${it.message}")
        }

        if (found.isNotEmpty()) {
            val current = _discoveredDevices.value.associateBy { it.id }.toMutableMap()
            current.putAll(found)
            _discoveredDevices.value = current.values.toList()
            logger.info(TAG, "BLE scan discovered ${found.size} named peripheral(s).")
        } else {
            logger.info(TAG, "BLE scan completed with 0 new peripherals.")
        }
    }

    private fun isThinkCarName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val upper = name.uppercase()
        return THINKCAR_NAME_TOKENS.any { upper.contains(it) }
    }

    private fun identifyUsbChipset(vendorId: Int): String = when (vendorId) {
        0x0403 -> "FTDI FT232/FT231"
        0x10C4 -> "Silicon Labs CP210x"
        0x1A86 -> "QinHeng CH340/CH341"
        0x067B -> "Prolific PL2303"
        0x0483 -> "STMicroelectronics CDC/VCP"
        else -> "USB CDC-ACM"
    }
}
