package com.autoexpert.obd.sim

import com.autoexpert.dtc.DtcCode
import com.autoexpert.obd.elm.ObdProtocol
import com.autoexpert.obd.transport.ObdTransport
import com.autoexpert.obd.transport.ObdTransportException

/**
 * Software ELM327 used by unit tests and by the app's clearly labelled simulation mode.
 * It answers like a real adapter (prompt, headers, ISO-TP multi-frame, K-line checksums)
 * so the whole communication stack is exercised. Values are SIMULATED, never real.
 */
class SimulatedElm327(
    val vehicleProtocol: ObdProtocol = ObdProtocol.ISO_15765_4_CAN_11_500,
    val state: State = State(),
) : ObdTransport {

    class State(
        var rpm: Double = 820.0,
        var speed: Int = 0,
        var coolant: Int = 88,
        var intakeAir: Int = 25,
        var map: Int = 33,
        var baro: Int = 100,
        var maf: Double = 3.1,
        var throttle: Double = 14.5,
        var load: Double = 22.0,
        var stft1: Double = 1.6,
        var ltft1: Double = 3.1,
        var o2b1s1: Double = 0.45,
        var batteryVolts: Double = 14.1,
        var railPressureKpa: Int? = null,
        var diesel: Boolean = false,
        val stored: MutableList<String> = mutableListOf(),
        val pending: MutableList<String> = mutableListOf(),
        val permanent: MutableList<String> = mutableListOf(),
        var freezeFrameDtc: String? = null,
        var vin: String = "VF1SIMULATION0001",
        var connected: Boolean = true,
    )

    private val input = StringBuilder()
    private var outQueue = ByteArray(0)
    private var open = false
    private var echo = true
    private var headers = false
    private var spaces = true
    private var protocol: ObdProtocol = ObdProtocol.AUTO
    private var searched = false
    val commandLog = mutableListOf<String>()

    override val description: String = "Simulateur ELM327 (${vehicleProtocol.label})"
    override val isOpen: Boolean get() = open

    override suspend fun open() { open = true }
    override suspend fun close() { open = false }

    override suspend fun write(data: ByteArray) {
        if (!open) throw ObdTransportException("closed")
        input.append(String(data, Charsets.US_ASCII))
        while (true) {
            val idx = input.indexOf("\r")
            if (idx < 0) break
            val cmd = input.substring(0, idx).trim().uppercase().replace(" ", "")
            input.delete(0, idx + 1)
            commandLog += cmd
            val reply = (if (echo) "$cmd\r" else "") + handle(cmd) + "\r\r>"
            outQueue += reply.toByteArray(Charsets.US_ASCII)
        }
    }

    override suspend fun read(timeoutMs: Long): ByteArray {
        if (!open) throw ObdTransportException("closed")
        val r = outQueue
        outQueue = ByteArray(0)
        return r
    }

    private fun handle(cmd: String): String {
        if (cmd.startsWith("AT")) return handleAt(cmd.substring(2))
        if (!state.connected) return if (searched) "NO DATA" else { "SEARCHING...\rUNABLE TO CONNECT" }
        val prefix = if (!searched && protocol == ObdProtocol.AUTO) "SEARCHING...\r" else ""
        searched = true
        val bytes = obd(cmd) ?: return prefix + "NO DATA"
        return prefix + frame(bytes)
    }

    private fun handleAt(c: String): String = when {
        c == "Z" -> { echo = true; headers = false; spaces = true; protocol = ObdProtocol.AUTO; searched = false; "\r\rELM327 v1.5" }
        c == "I" -> "ELM327 v1.5"
        c == "@1" -> "SIMULATEUR AUTO EXPERT"
        c == "E0" -> { echo = false; "OK" }
        c == "E1" -> { echo = true; "OK" }
        c == "H1" -> { headers = true; "OK" }
        c == "H0" -> { headers = false; "OK" }
        c == "S0" -> { spaces = false; "OK" }
        c == "S1" -> { spaces = true; "OK" }
        c == "L0" || c == "L1" || c.startsWith("AT") || c == "PC" -> "OK"
        c.startsWith("SP") -> { protocol = ObdProtocol.entries.firstOrNull { it.elmCode == c.last() } ?: ObdProtocol.AUTO; "OK" }
        c == "DPN" -> if (!searched) "0" else (if (protocol == ObdProtocol.AUTO) "A" else "") + vehicleProtocol.elmCode
        c == "DP" -> vehicleProtocol.label
        c == "RV" -> "%.1fV".format(java.util.Locale.US, state.batteryVolts)
        else -> "?"
    }

    private fun hex(v: Int) = "%02X".format(v and 0xFF)
    private fun sep() = if (spaces) " " else ""

    private fun frame(payload: List<Int>): String {
        val sb = StringBuilder()
        if (vehicleProtocol.isCan) {
            val header = if (vehicleProtocol.canHeaderBits == 29) listOf("18", "DA", "F1", "10") else listOf("7E8")
            fun line(bytes: List<Int>) {
                val parts = (if (headers) header else emptyList()) + bytes.map(::hex)
                sb.append(parts.joinToString(sep())).append("\r")
            }
            if (payload.size <= 7) {
                if (headers) line(listOf(payload.size) + payload + List(7 - payload.size) { 0x00 })
                else sb.append(payload.joinToString(sep(), transform = ::hex)).append("\r")
            } else {
                if (!headers) sb.append("%03X".format(payload.size)).append("\r")
                val first = listOf(0x10 or (payload.size shr 8), payload.size and 0xFF) + payload.take(6)
                if (headers) line(first) else sb.append("0:${sep()}" + payload.take(6).joinToString(sep(), transform = ::hex)).append("\r")
                var idx = 6
                var seq = 1
                while (idx < payload.size) {
                    val chunk = payload.subList(idx, minOf(idx + 7, payload.size))
                    if (headers) line(listOf(0x20 or (seq and 0x0F)) + chunk + List(7 - chunk.size) { 0 })
                    else sb.append("${seq and 0x0F}:${sep()}" + chunk.joinToString(sep(), transform = ::hex)).append("\r")
                    idx += 7; seq++
                }
            }
        } else {
            // K-line style: split service 03/09 answers into several messages like a real ECU
            val messages = splitLegacy(payload)
            for (msg in messages) {
                val header = listOf(0x48, 0x6B, 0x10)
                val full = header + msg
                val checksum = full.sum() and 0xFF
                val parts = (if (headers) full + checksum else msg).map(::hex)
                sb.append(parts.joinToString(sep())).append("\r")
            }
        }
        return sb.toString().trimEnd('\r')
    }

    private fun splitLegacy(payload: List<Int>): List<List<Int>> {
        val svc = payload[0]
        return when {
            svc == 0x43 || svc == 0x47 || svc == 0x4A -> {
                val codes = payload.drop(1).chunked(6).ifEmpty { listOf(emptyList()) }
                codes.map { listOf(svc) + it + List(6 - it.size) { 0 } }
            }
            svc == 0x49 && payload[1] == 0x02 -> {
                val data = List(3) { 0 } + payload.drop(3)
                data.chunked(4).mapIndexed { i, c -> listOf(0x49, 0x02, i + 1) + c }
            }
            else -> listOf(payload)
        }
    }

    private fun bitmap(pids: Set<Int>, base: Int): List<Int> {
        var v = 0L
        for (i in 1..32) if ((base + i) in pids) v = v or (1L shl (32 - i))
        return listOf((v shr 24).toInt() and 0xFF, (v shr 16).toInt() and 0xFF, (v shr 8).toInt() and 0xFF, v.toInt() and 0xFF)
    }

    private val supported: Set<Int>
        get() = buildSet {
            addAll(listOf(0x01, 0x04, 0x05, 0x06, 0x07, 0x0B, 0x0C, 0x0D, 0x0F, 0x10, 0x11, 0x1F, 0x20, 0x33, 0x40, 0x42))
            if (!state.diesel) addAll(listOf(0x0E, 0x14))
            if (state.railPressureKpa != null) add(0x23)
        }

    private fun dtcBytes(list: List<String>) = list.flatMap { DtcCode.parse(it).toBytes().map { b -> b.toInt() and 0xFF } }

    private fun obd(cmd: String): List<Int>? {
        if (cmd.length < 2) return null
        val svc = cmd.substring(0, 2)
        val pid = cmd.drop(2).take(2).toIntOrNull(16)
        val isCan = vehicleProtocol.isCan
        return when (svc) {
            "01" -> pid?.let { p -> mode01(p)?.let { listOf(0x41, p) + it } }
            "02" -> {
                val ff = state.freezeFrameDtc ?: return null
                when (pid) {
                    0x00 -> listOf(0x42, 0x00, 0x00) + bitmap(setOf(0x02, 0x05, 0x0C, 0x0D), 0)
                    0x02 -> listOf(0x42, 0x02, 0x00) + dtcBytes(listOf(ff))
                    0x05, 0x0C, 0x0D -> mode01(pid)?.let { listOf(0x42, pid, 0x00) + it }
                    else -> null
                }
            }
            "03" -> listOf(0x43) + (if (isCan) listOf(state.stored.size) else emptyList()) + dtcBytes(state.stored)
            "07" -> listOf(0x47) + (if (isCan) listOf(state.pending.size) else emptyList()) + dtcBytes(state.pending)
            "0A" -> listOf(0x4A) + (if (isCan) listOf(state.permanent.size) else emptyList()) + dtcBytes(state.permanent)
            "04" -> { state.stored.clear(); state.pending.clear(); state.freezeFrameDtc = null; listOf(0x44) }
            "09" -> when (pid) {
                0x02 -> listOf(0x49, 0x02, 0x01) + state.vin.map { it.code }
                0x0A -> listOf(0x49, 0x0A, 0x01) + "ECM-EngineControl".padEnd(20, '\u0000').map { it.code }
                else -> null
            }
            else -> null
        }
    }

    private fun mode01(pid: Int): List<Int>? {
        val s = state
        fun trimByte(v: Double) = ((v * 128.0 / 100.0) + 128).toInt().coerceIn(0, 255)
        if (pid % 0x20 == 0 && pid <= 0xC0) return if (supported.any { it > pid && it <= pid + 0x20 } || pid == 0) bitmap(supported, pid) else null
        if (pid !in supported) return null
        return when (pid) {
            0x01 -> {
                val a = (if (s.stored.isNotEmpty()) 0x80 else 0) or s.stored.size
                val b = if (s.diesel) 0x0F else 0x07
                listOf(a, b, if (s.diesel) 0x00 else 0x65, if (s.diesel) 0x00 else 0x00)
            }
            0x04 -> listOf((s.load * 255 / 100).toInt())
            0x05 -> listOf(s.coolant + 40)
            0x06 -> listOf(trimByte(s.stft1))
            0x07 -> listOf(trimByte(s.ltft1))
            0x0B -> listOf(s.map)
            0x0C -> (s.rpm * 4).toInt().let { listOf(it shr 8, it and 0xFF) }
            0x0D -> listOf(s.speed)
            0x0E -> listOf(((10.0 + 64) * 2).toInt())
            0x0F -> listOf(s.intakeAir + 40)
            0x10 -> (s.maf * 100).toInt().let { listOf(it shr 8, it and 0xFF) }
            0x11 -> listOf((s.throttle * 255 / 100).toInt())
            0x14 -> listOf((s.o2b1s1 * 200).toInt(), trimByte(s.stft1))
            0x1F -> listOf(0x01, 0x2C)
            0x23 -> (s.railPressureKpa!! / 10).let { listOf(it shr 8, it and 0xFF) }
            0x33 -> listOf(s.baro)
            0x42 -> (s.batteryVolts * 1000).toInt().let { listOf(it shr 8, it and 0xFF) }
            else -> null
        }
    }
}
