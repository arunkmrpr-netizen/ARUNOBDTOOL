package com.example.dtc

enum class DtcSeverity(val label: String) {
    CRITICAL("Critical — Immediate Inspection"),
    MODERATE("Moderate — Service Required"),
    ADVISORY("Advisory / Pending")
}

data class DtcDefinition(
    val code: String,
    val description: String,
    val system: String,
    val severity: DtcSeverity,
    val possibleCauses: String,
    val isGeneric: Boolean = true
)

object DtcDatabase {

    private val ENTRIES: Map<String, DtcDefinition> = listOf(
        // Fuel & Air Metering (P01xx - P02xx)
        DtcDefinition("P0100", "Mass or Volume Air Flow (MAF) Circuit Malfunction", "Fuel & Air Metering", DtcSeverity.MODERATE, "Dirty/faulty MAF sensor, air intake leak, wiring harness open/short"),
        DtcDefinition("P0101", "Mass or Volume Air Flow (MAF) Circuit Range/Performance", "Fuel & Air Metering", DtcSeverity.MODERATE, "Restricted air filter, vacuum leak downstream of MAF, contaminated MAF element"),
        DtcDefinition("P0102", "Mass or Volume Air Flow (MAF) Circuit Low Input", "Fuel & Air Metering", DtcSeverity.MODERATE, "Unplugged MAF connector, open power/signal wire, failed MAF sensor"),
        DtcDefinition("P0105", "Manifold Absolute Pressure (MAP) / Barometric Circuit", "Fuel & Air Metering", DtcSeverity.MODERATE, "Faulty MAP sensor, cracked vacuum hose, wiring fault"),
        DtcDefinition("P0110", "Intake Air Temperature (IAT) Sensor 1 Circuit", "Fuel & Air Metering", DtcSeverity.ADVISORY, "Open or shorted IAT thermistor circuit"),
        DtcDefinition("P0113", "Intake Air Temperature (IAT) Sensor 1 Circuit High", "Fuel & Air Metering", DtcSeverity.ADVISORY, "Unplugged IAT connector or open ground return"),
        DtcDefinition("P0115", "Engine Coolant Temperature (ECT) Sensor 1 Circuit", "Cooling & Thermal", DtcSeverity.MODERATE, "Faulty ECT sensor, corroded connector, low coolant"),
        DtcDefinition("P0118", "Engine Coolant Temperature (ECT) Sensor Circuit High", "Cooling & Thermal", DtcSeverity.MODERATE, "Open ECT circuit or disconnected sensor"),
        DtcDefinition("P0120", "Throttle/Pedal Position Sensor A Circuit", "Throttle Control", DtcSeverity.CRITICAL, "TPS track wear, throttle body wiring issue, ECM reference fault"),
        DtcDefinition("P0128", "Coolant Thermostat (Coolant Temp Below Regulating Temp)", "Cooling & Thermal", DtcSeverity.MODERATE, "Stuck-open thermostat, low coolant level, slow-reading ECT"),
        DtcDefinition("P0130", "O2 Sensor Circuit (Bank 1 Sensor 1)", "Oxygen Sensors", DtcSeverity.MODERATE, "Aged upstream O2 sensor, exhaust leak before sensor, heater fault"),
        DtcDefinition("P0131", "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 1)", "Oxygen Sensors", DtcSeverity.MODERATE, "Lean fuel condition, vacuum leak, shorted O2 signal wire"),
        DtcDefinition("P0134", "O2 Sensor Circuit No Activity Detected (Bank 1 Sensor 1)", "Oxygen Sensors", DtcSeverity.MODERATE, "Dead O2 element, open heater circuit, broken harness"),
        DtcDefinition("P0135", "O2 Sensor Heater Circuit (Bank 1 Sensor 1)", "Oxygen Sensors", DtcSeverity.MODERATE, "Blown O2 heater fuse, open internal heater coil"),
        DtcDefinition("P0171", "System Too Lean (Bank 1)", "Fuel Trim", DtcSeverity.MODERATE, "Vacuum/intake leak, weak fuel pump, clogged injectors, dirty MAF"),
        DtcDefinition("P0172", "System Too Rich (Bank 1)", "Fuel Trim", DtcSeverity.MODERATE, "Leaking fuel injector, high fuel pressure, stuck purge valve, faulty O2"),
        DtcDefinition("P0174", "System Too Lean (Bank 2)", "Fuel Trim", DtcSeverity.MODERATE, "Intake manifold gasket leak, PCV hose crack, MAF error"),
        DtcDefinition("P0191", "Fuel Rail Pressure Sensor A Circuit Range/Performance", "Fuel Injection", DtcSeverity.MODERATE, "Clogged fuel filter, faulty rail pressure sensor, weak lift pump"),
        DtcDefinition("P0201", "Injector Circuit / Open — Cylinder 1", "Fuel Injection", DtcSeverity.CRITICAL, "Failed injector coil, broken injector harness, ECM driver fault"),
        DtcDefinition("P0202", "Injector Circuit / Open — Cylinder 2", "Fuel Injection", DtcSeverity.CRITICAL, "Failed injector coil, loose plug, wiring open"),
        DtcDefinition("P0203", "Injector Circuit / Open — Cylinder 3", "Fuel Injection", DtcSeverity.CRITICAL, "Failed injector coil, loose plug, wiring open"),
        DtcDefinition("P0204", "Injector Circuit / Open — Cylinder 4", "Fuel Injection", DtcSeverity.CRITICAL, "Failed injector coil, loose plug, wiring open"),
        DtcDefinition("P0234", "Turbocharger/Supercharger Overboost Condition", "Boost Control", DtcSeverity.CRITICAL, "Stuck wastegate/VGT vanes, boost solenoid fault, split reference hose"),
        DtcDefinition("P0299", "Turbocharger/Supercharger Underboost Condition", "Boost Control", DtcSeverity.MODERATE, "Charge pipe/intercooler leak, failing turbocharger, N75/boost actuator"),

        // Ignition & Misfire (P03xx)
        DtcDefinition("P0300", "Random/Multiple Cylinder Misfire Detected", "Ignition & Combustion", DtcSeverity.CRITICAL, "Worn spark plugs, vacuum leak, low fuel pressure, compression issue"),
        DtcDefinition("P0301", "Cylinder 1 Misfire Detected", "Ignition & Combustion", DtcSeverity.CRITICAL, "Faulty ignition coil/plug #1, clogged injector #1, low compression"),
        DtcDefinition("P0302", "Cylinder 2 Misfire Detected", "Ignition & Combustion", DtcSeverity.CRITICAL, "Faulty ignition coil/plug #2, clogged injector #2"),
        DtcDefinition("P0303", "Cylinder 3 Misfire Detected", "Ignition & Combustion", DtcSeverity.CRITICAL, "Faulty ignition coil/plug #3, clogged injector #3"),
        DtcDefinition("P0304", "Cylinder 4 Misfire Detected", "Ignition & Combustion", DtcSeverity.CRITICAL, "Faulty ignition coil/plug #4, clogged injector #4"),
        DtcDefinition("P0325", "Knock Sensor 1 Circuit (Bank 1)", "Ignition & Combustion", DtcSeverity.MODERATE, "Faulty knock sensor, loose sensor torque, harness damage"),
        DtcDefinition("P0335", "Crankshaft Position (CKP) Sensor A Circuit", "Engine Timing", DtcSeverity.CRITICAL, "Failed CKP sensor, damaged reluctor wheel, harness open/short"),
        DtcDefinition("P0340", "Camshaft Position (CMP) Sensor A Circuit (Bank 1)", "Engine Timing", DtcSeverity.CRITICAL, "Failed CMP sensor, stretched timing chain, VVT phaser issue"),

        // Emissions, EGR, Catalyst, EVAP (P04xx)
        DtcDefinition("P0401", "Exhaust Gas Recirculation (EGR) Flow Insufficient", "Emissions / EGR", DtcSeverity.MODERATE, "Carbon-clogged EGR valve/cooler, stuck EGR actuator, DPFE fault"),
        DtcDefinition("P0404", "EGR Control Circuit Range/Performance", "Emissions / EGR", DtcSeverity.MODERATE, "Sticking EGR pintle, carbon buildup, position sensor failure"),
        DtcDefinition("P0420", "Catalyst System Efficiency Below Threshold (Bank 1)", "Catalytic Converter", DtcSeverity.MODERATE, "Degraded catalytic converter, exhaust leak, lazy rear O2 sensor"),
        DtcDefinition("P0430", "Catalyst System Efficiency Below Threshold (Bank 2)", "Catalytic Converter", DtcSeverity.MODERATE, "Degraded bank 2 catalyst, exhaust leak"),
        DtcDefinition("P0442", "Evaporative Emission System Leak Detected (Small Leak)", "EVAP System", DtcSeverity.ADVISORY, "Loose fuel cap, cracked EVAP line, weeping purge/vent valve"),
        DtcDefinition("P0455", "Evaporative Emission System Leak Detected (Large Leak)", "EVAP System", DtcSeverity.MODERATE, "Missing/damaged gas cap, disconnected EVAP hose"),

        // Speed, Idle & Auxiliary (P05xx - P06xx)
        DtcDefinition("P0500", "Vehicle Speed Sensor (VSS) A", "Speed & Drivetrain", DtcSeverity.MODERATE, "Faulty wheel/output speed sensor, ABS tone ring damage"),
        DtcDefinition("P0505", "Idle Air Control System", "Idle Control", DtcSeverity.MODERATE, "Dirty throttle body/IAC valve, vacuum leak"),
        DtcDefinition("P0562", "System Voltage Low", "Charging & Power", DtcSeverity.MODERATE, "Weak 12V battery, failing alternator, corroded battery ground"),
        DtcDefinition("P0606", "ECM / PCM Processor Fault", "Control Module", DtcSeverity.CRITICAL, "Internal ECM processor reset, unstable battery voltage"),

        // Transmission (P07xx)
        DtcDefinition("P0700", "Transmission Control System (MIL Request)", "Transmission", DtcSeverity.CRITICAL, "TCM has stored one or more transmission fault codes; scan TCM directly"),
        DtcDefinition("P0715", "Input/Turbine Speed Sensor A Circuit", "Transmission", DtcSeverity.CRITICAL, "Failed input speed sensor or internal transmission harness"),
        DtcDefinition("P0730", "Incorrect Gear Ratio", "Transmission", DtcSeverity.CRITICAL, "Low ATF level, worn clutch packs, valve body pressure loss"),
        DtcDefinition("P0741", "Torque Converter Clutch (TCC) Circuit Performance / Stuck Off", "Transmission", DtcSeverity.MODERATE, "TCC solenoid failure, worn converter seal, degraded ATF"),

        // Diesel / GDI / Modern Powertrain (P2xxx)
        DtcDefinition("P2002", "Diesel Particulate Filter (DPF) Efficiency Below Threshold", "Aftertreatment / DPF", DtcSeverity.CRITICAL, "Ash-loaded/cracked DPF substrate, failed differential pressure sensor"),
        DtcDefinition("P20EE", "SCR NOx Catalyst Efficiency Below Threshold (Bank 1)", "Aftertreatment / SCR", DtcSeverity.MODERATE, "Degraded AdBlue/DEF quality, crystallised DEF injector, NOx sensor drift"),
        DtcDefinition("P2135", "Throttle/Pedal Position Sensor/Switch A/B Voltage Correlation", "Throttle Control", DtcSeverity.CRITICAL, "Dual-track TPS failure, moisture in throttle connector"),
        DtcDefinition("P2279", "Intake Air System Leak", "Fuel & Air Metering", DtcSeverity.MODERATE, "Split intercooler/intake boot, PCV diaphragm tear"),
        DtcDefinition("P2463", "Diesel Particulate Filter Restriction — Soot Accumulation", "Aftertreatment / DPF", DtcSeverity.CRITICAL, "Interrupted regens, faulty glow plugs/EGR preventing passive regen"),

        // Chassis / ABS (C0xxx)
        DtcDefinition("C0035", "Left Front Wheel Speed Sensor Circuit", "ABS / ESC", DtcSeverity.CRITICAL, "Damaged ABS sensor, corroded hub tone ring, pinched wheel-well wire"),
        DtcDefinition("C0040", "Right Front Wheel Speed Sensor Circuit", "ABS / ESC", DtcSeverity.CRITICAL, "Damaged ABS sensor, magnetic encoder contamination"),
        DtcDefinition("C0051", "Steering Wheel Position Sensor", "Stability / EPS", DtcSeverity.MODERATE, "Loss of steering angle zero-point calibration or clockspring sensor fault"),

        // Body / SRS (B0xxx)
        DtcDefinition("B0001", "Driver Frontal Stage 1 Deployment Control", "Airbag / SRS", DtcSeverity.CRITICAL, "Open/high resistance in clockspring or airbag squib connector"),
        DtcDefinition("B1000", "ECU Malfunction / Body Control Module Internal Fault", "Body Control", DtcSeverity.MODERATE, "Low system voltage event or BCM hardware error"),

        // Network / CAN Bus (U0xxx)
        DtcDefinition("U0100", "Lost Communication with ECM / PCM 'A'", "CAN Network", DtcSeverity.CRITICAL, "CAN-H/CAN-L wiring open/short, blown ECM main relay fuse"),
        DtcDefinition("U0101", "Lost Communication with TCM", "CAN Network", DtcSeverity.CRITICAL, "TCM power/ground loss or CAN bus termination fault"),
        DtcDefinition("U0121", "Lost Communication with Anti-Lock Brake System (ABS) Control Module", "CAN Network", DtcSeverity.CRITICAL, "ABS module power loss, CAN bus fault, gateway timeout"),
        DtcDefinition("U0140", "Lost Communication with Body Control Module (BCM)", "CAN Network", DtcSeverity.MODERATE, "CAN bus disruption or BCM sleep/power issue"),
        DtcDefinition("U0155", "Lost Communication with Instrument Panel Cluster (IPC)", "CAN Network", DtcSeverity.MODERATE, "CAN bus interruption or cluster power feed fault")
    ).associateBy { it.code }

    fun lookup(code: String): DtcDefinition {
        val norm = code.trim().uppercase()
        return ENTRIES[norm] ?: inferGenericDefinition(norm)
    }

    fun search(query: String): List<DtcDefinition> {
        val q = query.trim().uppercase()
        if (q.isEmpty()) return ENTRIES.values.toList()
        return ENTRIES.values.filter {
            it.code.contains(q) ||
                it.description.uppercase().contains(q) ||
                it.system.uppercase().contains(q)
        }
    }

    private fun inferGenericDefinition(code: String): DtcDefinition {
        val system = when {
            code.startsWith("P0") || code.startsWith("P2") -> "Standard OBD-II Powertrain"
            code.startsWith("P1") || code.startsWith("P3") -> "Manufacturer-Specific Powertrain (Verify OEM Manual)"
            code.startsWith("C") -> "Chassis / ABS / Steering System"
            code.startsWith("B") -> "Body / SRS / Climate System"
            code.startsWith("U") -> "CAN / Network Communication"
            else -> "Vehicle Control System"
        }
        val isGeneric = code.length >= 2 && code[1] in listOf('0', '2')
        val desc = if (isGeneric) {
            "SAE J2012 Generic Code $code — Consult vehicle service manual for sub-system test procedure."
        } else {
            "Manufacturer-Specific Code $code — Reliable OEM description requires verified factory service data."
        }
        return DtcDefinition(
            code = code,
            description = desc,
            system = system,
            severity = DtcSeverity.MODERATE,
            possibleCauses = "Check wiring, connector integrity, and OEM diagnostic flow chart.",
            isGeneric = isGeneric
        )
    }
}
