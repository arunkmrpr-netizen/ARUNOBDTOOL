package com.example.plugins

import com.example.hardware.ConnectionState
import com.example.hardware.HardwareIdentity

enum class AdvancedModuleCategory(val label: String) {
    CHASSIS_SAFETY("Chassis & Safety Systems"),
    POWERTRAIN_SERVICE("Powertrain & Emission Service"),
    MAINTENANCE_RESETS("Maintenance & Resets"),
    BODY_CALIBRATION("Body, Steering & TPMS"),
    ACTUATORS_CODING("Actuators & ECU Configuration")
}

enum class AdvancedAvailability {
    READY_STANDARD_CAN,
    LOCKED_OEM_SECURITY,
    UNAVAILABLE_NO_HARDWARE
}

data class AdvancedFunctionModule(
    val id: String,
    val title: String,
    val category: AdvancedModuleCategory,
    val description: String,
    val requiredCapability: String,
    val safetyWarning: String,
    val requiresOemAuthorization: Boolean
)

data class AdvancedFunctionState(
    val module: AdvancedFunctionModule,
    val availability: AdvancedAvailability,
    val statusReason: String
)

object AdvancedFunctionsEngine {
    val ALL_MODULES: List<AdvancedFunctionModule> = listOf(
        AdvancedFunctionModule(
            "abs_diag", "ABS / ESC Diagnostics", AdvancedModuleCategory.CHASSIS_SAFETY,
            "Read ABS/ESC module ID, wheel speed status, and brake hydraulic faults over UDS/CAN.",
            "ISO 15765-4 CAN + OEM ABS Routine",
            "Safety-critical braking system. Never road-test solely on scan status.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "srs_diag", "SRS / Airbag Diagnostics", AdvancedModuleCategory.CHASSIS_SAFETY,
            "Query SRS/Airbag module identification and restraint fault status where accessible.",
            "ISO 15765-4 CAN + OEM SRS Protocol",
            "Pyrotechnic airbag circuits. Never probe squib resistance or clear SRS faults without physical repair.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "tcm_diag", "Transmission (TCM) Diagnostics", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Read Transmission Control Module faults, fluid temp, and shift solenoid state.",
            "SAE J1979 / ISO 15765-4 CAN (7E1/7E9)",
            "Verify transmission fluid level and park/neutral state before any service test.",
            requiresOemAuthorization = false
        ),
        AdvancedFunctionModule(
            "oem_dtc", "Manufacturer-Specific DTCs", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Read extended OEM P1xxx/C1xxx/B1xxx/U1xxx fault definitions.",
            "OEM Diagnostic Database & Protocol",
            "Manufacturer-specific definitions vary by engine code and market.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "service_reset", "Service Interval Reset", AdvancedModuleCategory.MAINTENANCE_RESETS,
            "Reset instrument cluster inspection & periodic maintenance reminders.",
            "UDS WriteDataByIdentifier + OEM Auth",
            "Perform scheduled mechanical service before resetting interval counters.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "oil_reset", "Oil Maintenance Reset", AdvancedModuleCategory.MAINTENANCE_RESETS,
            "Reset engine oil life monitor and oil dilution counters.",
            "UDS / OEM Cluster Reset Sequence",
            "Confirm oil & filter replacement is complete before resetting oil life.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "epb_service", "Electronic Parking Brake (EPB) Service Mode", AdvancedModuleCategory.CHASSIS_SAFETY,
            "Retract and re-calibrate rear electric parking brake calipers for pad replacement.",
            "OEM Bi-Directional RoutineControl (0x31)",
            "Ensure wheel chocks are installed and brake pads are seated before exiting service mode.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "sas_cal", "Steering Angle Sensor (SAS) Calibration", AdvancedModuleCategory.BODY_CALIBRATION,
            "Zero-point calibration of steering angle sensor after wheel alignment.",
            "OEM ABS/EPS Security Access (0x27)",
            "Center steering wheel on level alignment rack before calibration.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "bms_reg", "Battery Registration (BMS)", AdvancedModuleCategory.MAINTENANCE_RESETS,
            "Register new 12V AGM/EFB battery capacity and serial number in power management ECU.",
            "OEM Gateway / BCM Coding",
            "Match exact Ah rating and battery chemistry to prevent alternator overcharging.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "throttle_adapt", "Throttle Body Adaptation", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Relearn closed/wide-open throttle stop limits after intake cleaning.",
            "OEM ECM Routine + Key-On Engine-Off",
            "Engine must be at normal operating temperature with zero accelerator input.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "dpf_service", "DPF Service & Regeneration", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Monitor soot mass, differential pressure, and trigger static DPF regeneration.",
            "OEM Diesel ECM Security Access",
            "High exhaust temperatures (>600°C). Perform outdoors away from flammables with sufficient oil/coolant.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "injector_coding", "Injector IQA / IMA Coding", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Program replacement fuel injector calibration codes into the ECM.",
            "OEM ECM Security Access + Seed-Key",
            "Incorrect injector coding can cause rough idle, knocking, or piston damage.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "tpms_relearn", "TPMS Sensor ID Relearn", AdvancedModuleCategory.BODY_CALIBRATION,
            "Write tire pressure sensor IDs and trigger stationary/OBD relearn.",
            "OEM BCM/TPMS Routine + LF Trigger Tool",
            "Verify physical tire pressures match door-jamb placard specifications.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "etc_relearn", "Electronic Throttle Relearn", AdvancedModuleCategory.POWERTRAIN_SERVICE,
            "Reset learned idle air volume and pedal correlation tables.",
            "OEM ECM Adaptation Routine",
            "Turn off A/C and electrical loads during idle relearn.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "hvac_service", "HVAC Flap & Compressor Service", AdvancedModuleCategory.BODY_CALIBRATION,
            "Run HVAC blend-door actuator calibration and pressure telemetry.",
            "OEM HVAC CAN Bus + RoutineControl",
            "Verify refrigerant charge and blower operation.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "awd_diag", "4WD / AWD Transfer Case Diagnostics", AdvancedModuleCategory.CHASSIS_SAFETY,
            "Query transfer case / coupling ECU faults and engagement status.",
            "ISO 15765-4 CAN (7E2/7EA) + OEM Protocol",
            "Ensure vehicle is stationary on lift or level ground before testing engagement.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "actuator_tests", "Bi-Directional Actuator Tests", AdvancedModuleCategory.ACTUATORS_CODING,
            "Command cooling fans, fuel pump relay, EVAP purge valve, and solenoids.",
            "UDS InputOutputControlByIdentifier (0x2F) + OEM Auth",
            "Actuating vehicle components can move mechanical parts or pressurize fuel lines.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "bidirectional_ctrl", "Bi-Directional Controls", AdvancedModuleCategory.ACTUATORS_CODING,
            "Interactive subsystem output control with live sensor feedback.",
            "Authorized OEM Protocol + Security Access",
            "Always monitor live voltage and stay clear of moving belts/fans.",
            requiresOemAuthorization = true
        ),
        AdvancedFunctionModule(
            "ecu_config", "ECU Configuration & Adaptations", AdvancedModuleCategory.ACTUATORS_CODING,
            "Read/write variant coding and adaptation channels (No unauthorized ECU flashing).",
            "OEM Security Token (SGW / SFD / Seed-Key)",
            "ECU flashing/programming is disabled without a separately authorized OEM implementation.",
            requiresOemAuthorization = true
        )
    )

    fun evaluateModules(identity: HardwareIdentity): List<AdvancedFunctionState> {
        val connected = identity.connectionState == ConnectionState.CONNECTED
        val canOk = connected && identity.capabilities.can11BitSupported
        val oemAuth = connected && identity.capabilities.oemSecurityAccessAvailable

        return ALL_MODULES.map { module ->
            when {
                !connected -> AdvancedFunctionState(
                    module = module,
                    availability = AdvancedAvailability.UNAVAILABLE_NO_HARDWARE,
                    statusReason = "Disabled: Connect and validate an OBD-II adapter first."
                )
                !module.requiresOemAuthorization && canOk -> AdvancedFunctionState(
                    module = module,
                    availability = AdvancedAvailability.READY_STANDARD_CAN,
                    statusReason = "Enabled via ISO 15765 CAN (${identity.activeProtocol})."
                )
                module.requiresOemAuthorization && oemAuth -> AdvancedFunctionState(
                    module = module,
                    availability = AdvancedAvailability.READY_STANDARD_CAN,
                    statusReason = "Authorized OEM session active."
                )
                else -> AdvancedFunctionState(
                    module = module,
                    availability = AdvancedAvailability.LOCKED_OEM_SECURITY,
                    statusReason = "Requires OEM security access / authorized manufacturer interface (${module.requiredCapability})."
                )
            }
        }
    }
}
