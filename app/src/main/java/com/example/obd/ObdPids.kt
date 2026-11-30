package com.example.obd

data class PidDefinition(
    val pidHex: String,
    val pidByte: Int,
    val name: String,
    val shortLabel: String,
    val unit: String,
    val minRange: Double,
    val maxRange: Double,
    val expectedDataBytes: Int,
    val decode: (List<Int>) -> Double
)

object ObdPids {
    val ALL_STANDARD_PIDS: List<PidDefinition> = listOf(
        PidDefinition("04", 0x04, "Calculated Engine Load", "Load", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("05", 0x05, "Engine Coolant Temperature", "Coolant", "°C", -40.0, 150.0, 1) { b ->
            (b[0] - 40).toDouble()
        },
        PidDefinition("06", 0x06, "Short-Term Fuel Trim Bank 1", "STFT B1", "%", -100.0, 99.2, 1) { b ->
            (b[0] - 128) * 100.0 / 128.0
        },
        PidDefinition("07", 0x07, "Long-Term Fuel Trim Bank 1", "LTFT B1", "%", -100.0, 99.2, 1) { b ->
            (b[0] - 128) * 100.0 / 128.0
        },
        PidDefinition("08", 0x08, "Short-Term Fuel Trim Bank 2", "STFT B2", "%", -100.0, 99.2, 1) { b ->
            (b[0] - 128) * 100.0 / 128.0
        },
        PidDefinition("09", 0x09, "Long-Term Fuel Trim Bank 2", "LTFT B2", "%", -100.0, 99.2, 1) { b ->
            (b[0] - 128) * 100.0 / 128.0
        },
        PidDefinition("0A", 0x0A, "Fuel Pressure (Gauge)", "Fuel Press", "kPa", 0.0, 765.0, 1) { b ->
            b[0] * 3.0
        },
        PidDefinition("0B", 0x0B, "Intake Manifold Abs. Pressure", "MAP", "kPa", 0.0, 255.0, 1) { b ->
            b[0].toDouble()
        },
        PidDefinition("0C", 0x0C, "Engine Speed (RPM)", "RPM", "rpm", 0.0, 8000.0, 2) { b ->
            ((b[0] * 256) + b[1]) / 4.0
        },
        PidDefinition("0D", 0x0D, "Vehicle Speed", "Speed", "km/h", 0.0, 255.0, 1) { b ->
            b[0].toDouble()
        },
        PidDefinition("0E", 0x0E, "Timing Advance", "Timing", "°", -64.0, 63.5, 1) { b ->
            (b[0] / 2.0) - 64.0
        },
        PidDefinition("0F", 0x0F, "Intake Air Temperature", "IAT", "°C", -40.0, 120.0, 1) { b ->
            (b[0] - 40).toDouble()
        },
        PidDefinition("10", 0x10, "Mass Air Flow (MAF)", "MAF", "g/s", 0.0, 655.35, 2) { b ->
            ((b[0] * 256) + b[1]) / 100.0
        },
        PidDefinition("11", 0x11, "Throttle Position", "TPS", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("14", 0x14, "O2 Sensor B1S1 Voltage", "O2 B1S1", "V", 0.0, 1.275, 2) { b ->
            b[0] / 200.0
        },
        PidDefinition("15", 0x15, "O2 Sensor B1S2 Voltage", "O2 B1S2", "V", 0.0, 1.275, 2) { b ->
            b[0] / 200.0
        },
        PidDefinition("1F", 0x1F, "Run Time Since Engine Start", "Run Time", "s", 0.0, 65535.0, 2) { b ->
            ((b[0] * 256) + b[1]).toDouble()
        },
        PidDefinition("21", 0x21, "Distance Traveled with MIL On", "MIL Dist", "km", 0.0, 65535.0, 2) { b ->
            ((b[0] * 256) + b[1]).toDouble()
        },
        PidDefinition("22", 0x22, "Fuel Rail Pressure (Rel. Manifold)", "Rail Rel", "kPa", 0.0, 5177.26, 2) { b ->
            ((b[0] * 256) + b[1]) * 0.079
        },
        PidDefinition("23", 0x23, "Fuel Rail Gauge Pressure (Diesel/GDI)", "Rail Press", "kPa", 0.0, 655350.0, 2) { b ->
            ((b[0] * 256) + b[1]) * 10.0
        },
        PidDefinition("2C", 0x2C, "Commanded EGR", "EGR", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("2F", 0x2F, "Fuel Tank Level Input", "Fuel Lvl", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("33", 0x33, "Absolute Barometric Pressure", "Baro", "kPa", 0.0, 255.0, 1) { b ->
            b[0].toDouble()
        },
        PidDefinition("42", 0x42, "Control Module Voltage", "Module V", "V", 0.0, 65.535, 2) { b ->
            ((b[0] * 256) + b[1]) / 1000.0
        },
        PidDefinition("46", 0x46, "Ambient Air Temperature", "Ambient", "°C", -40.0, 120.0, 1) { b ->
            (b[0] - 40).toDouble()
        },
        PidDefinition("49", 0x49, "Accelerator Pedal Position D", "APP D", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("4A", 0x4A, "Accelerator Pedal Position E", "APP E", "%", 0.0, 100.0, 1) { b ->
            b[0] * 100.0 / 255.0
        },
        PidDefinition("5C", 0x5C, "Engine Oil Temperature", "Oil Temp", "°C", -40.0, 210.0, 1) { b ->
            (b[0] - 40).toDouble()
        }
    )

    fun findByHex(pidHex: String): PidDefinition? =
        ALL_STANDARD_PIDS.firstOrNull { it.pidHex.equals(pidHex, ignoreCase = true) }

    fun decodeSupportedPidBitmask(basePid: Int, dataBytes: List<Int>): Set<Int> {
        if (dataBytes.size < 4) return emptySet()
        val supported = mutableSetOf<Int>()
        for (byteIndex in 0 until 4) {
            val b = dataBytes[byteIndex]
            for (bit in 7 downTo 0) {
                if (((b shr bit) and 1) == 1) {
                    val offset = byteIndex * 8 + (7 - bit) + 1
                    supported += (basePid + offset)
                }
            }
        }
        return supported
    }
}
