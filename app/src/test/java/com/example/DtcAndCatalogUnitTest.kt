package com.example

import com.example.core.DiagnosticLogger
import com.example.dtc.DtcDatabase
import com.example.hardware.ConnectionState
import com.example.hardware.HardwareCapabilities
import com.example.hardware.HardwareIdentity
import com.example.obd.ObdServiceEngine
import com.example.plugins.AdvancedAvailability
import com.example.plugins.AdvancedFunctionsEngine
import com.example.plugins.VehicleCompatibilityCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcAndCatalogUnitTest {

    @Test
    fun `offline DTC database resolves generic codes and searches by symptom`() {
        val misfire = DtcDatabase.lookup("P0300")
        assertTrue(misfire.description.contains("Misfire", ignoreCase = true))
        assertTrue(misfire.isGeneric)

        val oemUnknown = DtcDatabase.lookup("P1499")
        assertTrue(!oemUnknown.isGeneric)
        assertTrue(oemUnknown.description.contains("Manufacturer-Specific"))

        val searchResults = DtcDatabase.search("Catalyst")
        assertTrue(searchResults.any { it.code == "P0420" })
    }

    @Test
    fun `VIN decoder identifies manufacturer and model year`() {
        val (mfg, year) = VehicleCompatibilityCatalog.decodeVinInfo("MA3FL41S0N0123456")
        assertEquals("Suzuki", mfg)
        assertEquals(2022, year)

        val (toyota, yr2) = VehicleCompatibilityCatalog.decodeVinInfo("JTDKN3DU0F0123456")
        assertEquals("Toyota", toyota)
        assertEquals(2015, yr2)
    }

    @Test
    fun `advanced functions gate OEM-locked modules when no OEM security access`() {
        val standardElm = HardwareIdentity(
            manufacturer = "ELM327",
            model = "OBDII",
            connectionState = ConnectionState.CONNECTED,
            capabilities = HardwareCapabilities(
                standardObd2Supported = true,
                can11BitSupported = true,
                oemSecurityAccessAvailable = false
            )
        )
        val evaluated = AdvancedFunctionsEngine.evaluateModules(standardElm)
        val tcm = evaluated.first { it.module.id == "tcm_diag" }
        val epb = evaluated.first { it.module.id == "epb_service" }
        assertEquals(AdvancedAvailability.READY_STANDARD_CAN, tcm.availability)
        assertEquals(AdvancedAvailability.LOCKED_OEM_SECURITY, epb.availability)
    }

    @Test
    fun `ObdServiceEngine instantiates cleanly with DiagnosticLogger`() {
        val engine = ObdServiceEngine(DiagnosticLogger())
        assertTrue(engine.toString().isNotBlank())
    }
}
