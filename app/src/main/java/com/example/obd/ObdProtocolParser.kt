package com.example.obd

/**
 * SAE J1979 / ISO 15031 & ISO 15765 CAN protocol response parser.
 * Handles headers, multi-frame ISO-TP assembly, negative responses (7F), and adapter error tokens.
 */
object ObdProtocolParser {

    private val ADAPTER_ERRORS = listOf(
        "NO DATA", "UNABLE TO CONNECT", "BUS INIT", "CAN ERROR",
        "STOPPED", "ERROR", "?", "LV RESET", "BUFFER FULL"
    )

    data class ParsedFrame(
        val ecuHeader: String,
        val bytes: List<Int>
    )

    sealed class ObdParseResult {
        data class Success(val frames: List<ParsedFrame>) : ObdParseResult()
        data class NegativeResponse(val ecuHeader: String, val serviceId: Int, val nrc: Int, val description: String) : ObdParseResult()
        data class TransportError(val message: String) : ObdParseResult()
    }

    fun isAdapterError(raw: String): String? {
        val upper = raw.uppercase()
        return ADAPTER_ERRORS.firstOrNull { token ->
            if (token == "?") upper.trim() == "?" || upper.endsWith(" ?")
            else upper.contains(token)
        }
    }

    /**
     * Parses raw adapter string (with ATH1 headers enabled, e.g., "7E8 04 41 0C 1A F8" or multi-line ISO-TP).
     */
    fun parseResponse(raw: String, expectedResponseSid: Int): ObdParseResult {
        val cleaned = raw.replace("\r", "\n").trim()
        if (cleaned.isEmpty()) return ObdParseResult.TransportError("Empty response from adapter")

        val strippedSearch = cleaned
            .replace("SEARCHING...", "", ignoreCase = true)
            .replace("BUS INIT: OK", "", ignoreCase = true)
            .trim()

        isAdapterError(strippedSearch)?.let { err ->
            return ObdParseResult.TransportError(err)
        }

        // Tokenize into hex tokens or ISO-TP numbered segments
        val tokens = strippedSearch
            .replace(":", " : ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        // Check for explicit UDS/OBD Negative Response 7F <SID> <NRC>
        for (i in 0 until tokens.size - 2) {
            if (tokens[i].equals("7F", ignoreCase = true)) {
                val sid = tokens[i + 1].toIntOrNull(16) ?: continue
                val nrc = tokens[i + 2].toIntOrNull(16) ?: continue
                if (nrc == 0x78) continue // ResponsePending — keep reading subsequent frame
                return ObdParseResult.NegativeResponse(
                    ecuHeader = if (i > 0 && isCanHeader(tokens[i - 1])) tokens[i - 1] else "ECU",
                    serviceId = sid,
                    nrc = nrc,
                    description = describeNegativeResponseCode(nrc)
                )
            }
        }

        // Group bytes by CAN header (e.g. 7E8, 7E9, 18DAF110) or assemble ISO-TP sequences
        val frames = extractFrames(tokens, expectedResponseSid)
        if (frames.isEmpty()) {
            return ObdParseResult.TransportError("No valid response for SID 0x${expectedResponseSid.toString(16).uppercase()}")
        }
        return ObdParseResult.Success(frames)
    }

    private fun extractFrames(tokens: List<String>, expectedSid: Int): List<ParsedFrame> {
        val expectedHex = expectedSid.toString(16).padStart(2, '0').uppercase()
        val result = mutableListOf<ParsedFrame>()

        // Detect multi-frame ELM327 ISO-TP format ("0: 49 02 01 ..." "1: ...") or raw hex stream
        val hasIsoTpIndex = tokens.any { it == ":" }
        if (hasIsoTpIndex) {
            val payloadBytes = mutableListOf<Int>()
            var header = "7E8"
            var idx = 0
            while (idx < tokens.size) {
                val tok = tokens[idx]
                if (isCanHeader(tok)) {
                    header = tok.uppercase()
                    idx++
                    continue
                }
                if (idx + 1 < tokens.size && tokens[idx + 1] == ":") {
                    idx += 2 // skip sequence prefix like "0 :"
                    continue
                }
                val b = tok.toIntOrNull(16)
                if (b != null && tok.length == 2) {
                    payloadBytes += b
                }
                idx++
            }
            val sidPos = payloadBytes.indexOf(expectedSid)
            if (sidPos >= 0) {
                result += ParsedFrame(header, payloadBytes.drop(sidPos))
            }
            return result
        }

        // Standard single/multi-ECU lines without ':'
        val hexBytes = mutableListOf<Int>()
        var currentHeader = "7E8"
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i].uppercase()
            if (isCanHeader(tok)) {
                if (hexBytes.isNotEmpty()) {
                    extractSidSlice(hexBytes, expectedSid)?.let { result += ParsedFrame(currentHeader, it) }
                    hexBytes.clear()
                }
                currentHeader = tok
                i++
                continue
            }
            // Handle packed hex string like "410C1AF8"
            if (tok.length > 2 && tok.length % 2 == 0 && tok.all { it in '0'..'9' || it in 'A'..'F' }) {
                for (p in tok.indices step 2) {
                    tok.substring(p, p + 2).toIntOrNull(16)?.let { hexBytes += it }
                }
                i++
                continue
            }
            val b = tok.toIntOrNull(16)
            if (b != null && tok.length <= 2) {
                hexBytes += b
            } else if (tok == expectedHex) {
                hexBytes += expectedSid
            }
            i++
        }
        if (hexBytes.isNotEmpty()) {
            extractSidSlice(hexBytes, expectedSid)?.let { result += ParsedFrame(currentHeader, it) }
        }
        return result
    }

    private fun extractSidSlice(bytes: List<Int>, expectedSid: Int): List<Int>? {
        // Strip optional ISO-TP PCI length byte (0x01..0x07) if immediately followed by expectedSid
        val pos = bytes.indexOf(expectedSid)
        if (pos >= 0) return bytes.drop(pos)
        return null
    }

    private fun isCanHeader(token: String): Boolean {
        val t = token.uppercase()
        if (t.length == 3 && t.startsWith("7") && t.all { it in '0'..'9' || it in 'A'..'F' }) return true
        if (t.length == 8 && t.startsWith("18DA") && t.all { it in '0'..'9' || it in 'A'..'F' }) return true
        return false
    }

    fun decodeDtcPair(highByte: Int, lowByte: Int): String? {
        if (highByte == 0 && lowByte == 0) return null
        val prefix = when ((highByte shr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            3 -> 'U'
            else -> 'P'
        }
        val secondDigit = (highByte shr 4) and 0x03
        val thirdDigit = (highByte and 0x0F).toString(16).uppercase()
        val fourthDigit = ((lowByte shr 4) and 0x0F).toString(16).uppercase()
        val fifthDigit = (lowByte and 0x0F).toString(16).uppercase()
        return "$prefix$secondDigit$thirdDigit$fourthDigit$fifthDigit"
    }

    fun describeNegativeResponseCode(nrc: Int): String = when (nrc) {
        0x10 -> "General Reject"
        0x11 -> "Service Not Supported"
        0x12 -> "Sub-Function Not Supported"
        0x13 -> "Incorrect Message Length / Format"
        0x22 -> "Conditions Not Correct"
        0x24 -> "Request Sequence Error"
        0x31 -> "Request Out of Range"
        0x33 -> "Security Access Denied (OEM Seed-Key Required)"
        0x35 -> "Invalid Key"
        0x36 -> "Exceeded Number of Attempts"
        0x72 -> "General Programming Failure"
        0x78 -> "Response Pending"
        0x7E -> "Sub-Function Not Supported in Active Session"
        0x7F -> "Service Not Supported in Active Session"
        else -> "NRC 0x${nrc.toString(16).uppercase().padStart(2, '0')}"
    }
}
