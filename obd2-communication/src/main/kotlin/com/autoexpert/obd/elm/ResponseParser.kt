package com.autoexpert.obd.elm

/**
 * Turns ELM327 text output (headers ON, ATH1) into complete messages per responding ECU.
 * Handles ISO 15765-4 ISO-TP framing (single / first / consecutive frames) for CAN and
 * the 3-byte header + checksum format of SAE J1850 / ISO 9141-2 / ISO 14230-4.
 */
object ResponseParser {

    data class EcuMessage(val ecu: String, val data: IntArray) {
        override fun equals(other: Any?): Boolean = other is EcuMessage && other.ecu == ecu && other.data.contentEquals(data)
        override fun hashCode(): Int = ecu.hashCode() * 31 + data.contentHashCode()
        override fun toString(): String = "$ecu:" + data.joinToString(" ") { "%02X".format(it) }
    }

    private val NOISE = listOf("SEARCHING...", "SEARCHING", "BUS INIT: ...OK", "BUS INIT:...OK", "BUS INIT: OK", "OK")

    /** Splits raw adapter text into meaningful data lines. */
    fun dataLines(raw: String, echoedCommand: String? = null): List<String> =
        raw.replace("\r", "\n").lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != ">" }
            .filter { line -> NOISE.none { line.equals(it, ignoreCase = true) } }
            .filter { echoedCommand == null || !it.replace(" ", "").equals(echoedCommand.replace(" ", ""), true) }

    fun parse(raw: String, protocol: ObdProtocol, echoedCommand: String? = null): List<EcuMessage> {
        val lines = dataLines(raw, echoedCommand)
        val parsed = if (protocol.isCan) parseCan(lines, protocol.canHeaderBits) else parseLegacy(lines)
        return parsed.ifEmpty { parseWithoutHeaders(lines) }
    }

    /**
     * Fallback for adapters that ignore ATH1. The ECU address is then unknown ("--").
     * Supports the ELM327 CAN multi-frame layout: a length line ("014") then "0: ..", "1: ..".
     */
    fun parseWithoutHeaders(lines: List<String>): List<EcuMessage> {
        val out = mutableListOf<EcuMessage>()
        var expected = -1
        val buf = mutableListOf<Int>()
        for (line in lines) {
            val l = line.trim()
            if (Regex("^[0-9A-Fa-f]{3}$").matches(l)) {
                if (buf.isNotEmpty()) out += EcuMessage("--", buf.toIntArray())
                buf.clear(); expected = l.toInt(16); continue
            }
            val m = Regex("^([0-9A-Fa-f]):\\s*(.*)$").find(l)
            val body = (m?.groupValues?.get(2) ?: l).replace(" ", "")
            if (body.isEmpty() || body.length % 2 != 0 || !body.all { it.isDigit() || it.uppercaseChar() in 'A'..'F' }) continue
            val bytes = body.chunked(2).map { it.toInt(16) }
            if (m != null && expected > 0) {
                buf += bytes
                if (buf.size >= expected) { out += EcuMessage("--", buf.take(expected).toIntArray()); buf.clear(); expected = -1 }
            } else {
                out += EcuMessage("--", bytes.toIntArray())
            }
        }
        if (buf.isNotEmpty()) out += EcuMessage("--", buf.toIntArray())
        return out
    }

    private fun tokens(line: String, headerChars: Int): Pair<String, List<Int>>? {
        val compact = line.replace(" ", "")
        if (compact.isEmpty() || !compact.all { it.isDigit() || it.uppercaseChar() in 'A'..'F' }) return null
        if (compact.length <= headerChars) return null
        val header = compact.substring(0, headerChars).uppercase()
        val body = compact.substring(headerChars)
        if (body.length % 2 != 0) return null
        val bytes = body.chunked(2).map { it.toInt(16) }
        return header to bytes
    }

    private fun parseCan(lines: List<String>, headerBits: Int): List<EcuMessage> {
        val headerChars = if (headerBits == 29) 8 else 3
        val pending = LinkedHashMap<String, MutableList<Int>>()
        val expected = HashMap<String, Int>()
        val out = mutableListOf<EcuMessage>()
        for (line in lines) {
            val (header, frame) = tokens(line, headerChars) ?: continue
            if (frame.isEmpty()) continue
            val ecu = if (headerBits == 29) header.takeLast(2) else header
            val pci = frame[0]
            when (pci shr 4) {
                0x0 -> {
                    val len = pci and 0x0F
                    if (len in 1..(frame.size - 1)) out += EcuMessage(ecu, frame.subList(1, 1 + len).toIntArray())
                }
                0x1 -> {
                    if (frame.size < 2) continue
                    val len = ((pci and 0x0F) shl 8) or frame[1]
                    expected[ecu] = len
                    pending[ecu] = frame.drop(2).toMutableList()
                }
                0x2 -> {
                    val buf = pending[ecu] ?: continue
                    buf += frame.drop(1)
                    val len = expected[ecu] ?: continue
                    if (buf.size >= len) {
                        out += EcuMessage(ecu, buf.take(len).toIntArray())
                        pending.remove(ecu)
                        expected.remove(ecu)
                    }
                }
                else -> Unit // flow control or unknown: ignored
            }
        }
        // Incomplete multi-frame messages are kept with what was received (truncated data is flagged by callers).
        pending.forEach { (ecu, buf) -> if (buf.isNotEmpty()) out += EcuMessage(ecu, buf.toIntArray()) }
        return out
    }

    private fun parseLegacy(lines: List<String>): List<EcuMessage> {
        val out = mutableListOf<EcuMessage>()
        for (line in lines) {
            val (header, bytes) = tokens(line, 6) ?: continue
            if (bytes.size < 2) continue
            val ecu = header.takeLast(2) // source address byte
            out += EcuMessage(ecu, bytes.dropLast(1).toIntArray()) // last byte is the checksum
        }
        return out
    }
}
