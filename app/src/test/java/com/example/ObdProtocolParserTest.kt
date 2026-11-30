package com.example

import com.example.obd.ObdPids
import com.example.obd.ObdProtocolParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdProtocolParserTest {

    @Test
    fun `decodeDtcPair decodes P, C, B, U codes accurately`() {
        assertEquals("P0300", ObdProtocolParser.decodeDtcPair(0x03, 0x00))
        assertEquals("C0035", ObdProtocolParser.decodeDtcPair(0x40, 0x35))
        assertEquals("B0001", ObdProtocolParser.decodeDtcPair(0x80, 0x01))
        assertEquals("U0100", ObdProtocolParser.decodeDtcPair(0xC1, 0x00))
        assertEquals(null, ObdProtocolParser.decodeDtcPair(0x00, 0x00))
    }

    @Test
    fun `parseResponse decodes multi-frame ISO-TP Mode 09 VIN`() {
        val raw = "7E8 0: 49 02 01 4D 41 33 1: 46 4C 34 31 53 30 30 2: 31 32 33 34 35 36"
        val res = ObdProtocolParser.parseResponse(raw, 0x49)
        assertTrue(res is ObdProtocolParser.ObdParseResult.Success)
        val bytes = (res as ObdProtocolParser.ObdParseResult.Success).frames.first().bytes
        val vin = bytes.drop(3).map { it.toChar() }.joinToString("")
        assertEquals("MA3FL41S00123456", vin)
    }

    @Test
    fun `parseResponse detects UDS negative response NRC 0x33`() {
        val res = ObdProtocolParser.parseResponse("7B8 03 7F 27 33", 0x67)
        assertTrue(res is ObdProtocolParser.ObdParseResult.NegativeResponse)
        val neg = res as ObdProtocolParser.ObdParseResult.NegativeResponse
        assertEquals(0x33, neg.nrc)
        assertTrue(neg.description.contains("Security Access Denied"))
    }

    @Test
    fun `decodeSupportedPidBitmask extracts RPM and Coolant Temp`() {
        // Bit 31 (PID 01), Bit 27 (PID 05), Bit 20 (PID 0C), Bit 19 (PID 0D)
        val mask = ObdPids.decodeSupportedPidBitmask(0x00, listOf(0x98, 0x18, 0x00, 0x00))
        assertTrue(0x01 in mask)
        assertTrue(0x04 in mask)
        assertTrue(0x05 in mask)
        assertTrue(0x0C in mask)
        assertTrue(0x0D in mask)
    }
}
