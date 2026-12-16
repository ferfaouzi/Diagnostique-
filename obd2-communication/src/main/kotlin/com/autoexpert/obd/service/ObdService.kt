package com.autoexpert.obd.service

import com.autoexpert.dtc.DtcCode
import com.autoexpert.dtc.DtcStatus
import com.autoexpert.obd.elm.Elm327Client
import com.autoexpert.obd.elm.ElmError
import com.autoexpert.obd.elm.ObdResponseException
import com.autoexpert.obd.elm.ResponseParser.EcuMessage
import com.autoexpert.obd.pid.PidRegistry

/**
 * Generic OBD2 services (SAE J1979) through an ELM327. Only what the ECUs actually
 * answer is returned: an unsupported PID or service yields an empty result, never a
 * placeholder value. Manufacturer specific modules (ABS, airbag, gearbox on many cars)
 * are NOT reachable through these generic services.
 */
class ObdService(private val elm: Elm327Client, private val clock: () -> Long = System::currentTimeMillis) {

    private var supportedCache: Map<String, Set<Int>>? = null

    private suspend fun requestOrEmpty(cmd: String, timeout: Long = Elm327Client.DEFAULT_TIMEOUT_MS): List<EcuMessage> =
        try {
            elm.request(cmd, timeout)
        } catch (e: ObdResponseException) {
            if (e.error == ElmError.NO_DATA) emptyList() else throw e
        }

    /** Supported service 01 PIDs per ECU, from the 0x00/0x20/0x40... bitmaps. */
    suspend fun supportedPids(refresh: Boolean = false): Map<String, Set<Int>> {
        if (!refresh) supportedCache?.let { return it }
        val result = HashMap<String, MutableSet<Int>>()
        var base = 0x00
        while (base <= 0xC0) {
            val msgs = requestOrEmpty("01%02X".format(base))
            var any = false
            for (m in msgs) {
                val d = m.data
                if (d.size < 6 || d[0] != 0x41 || d[1] != base) continue
                any = true
                val set = result.getOrPut(m.ecu) { mutableSetOf() }
                for (i in 0 until 32) {
                    val byte = d[2 + i / 8]
                    if (byte and (0x80 shr (i % 8)) != 0) set += base + i + 1
                }
            }
            val next = base + 0x20
            if (!any || result.values.none { next in it }) break
            base = next
        }
        supportedCache = result
        return result
    }

    /** The ECU with the most supported PIDs (normally the engine ECU). */
    suspend fun primaryEcu(): String? = supportedPids().maxByOrNull { it.value.size }?.key

    suspend fun readPid(pid: Int): List<PidReading> {
        val def = PidRegistry.get(pid) ?: return emptyList()
        val now = clock()
        return requestOrEmpty("01%02X".format(pid)).mapNotNull { m ->
            val d = m.data
            if (d.size < 2 + def.bytes || d[0] != 0x41 || d[1] != pid) return@mapNotNull null
            val values = def.decode(d.copyOfRange(2, 2 + def.bytes))
            if (values.isEmpty()) null else PidReading(m.ecu, pid, values, now)
        }
    }

    suspend fun readDtcs(status: DtcStatus): List<EcuDtc> {
        val (cmd, reply) = when (status) {
            DtcStatus.STORED -> "03" to 0x43
            DtcStatus.PENDING -> "07" to 0x47
            DtcStatus.PERMANENT -> "0A" to 0x4A
        }
        val msgs = requestOrEmpty(cmd, 6000)
        val out = LinkedHashSet<EcuDtc>()
        for (m in msgs) {
            val d = m.data
            if (d.isEmpty() || d[0] != reply) continue
            val payload = if (elm.protocol.isCan) {
                // CAN: byte 1 is the number of DTCs
                val count = d.getOrNull(1) ?: 0
                d.drop(2).take(count * 2)
            } else {
                d.drop(1)
            }
            payload.chunked(2).filter { it.size == 2 }.forEach { (h, l) ->
                DtcCode.fromBytes(h, l)?.let { out += EcuDtc(m.ecu, it, status) }
            }
        }
        return out.toList()
    }

    suspend fun readAllDtcs(): List<EcuDtc> = buildList {
        addAll(readDtcs(DtcStatus.STORED))
        addAll(runCatching { readDtcs(DtcStatus.PENDING) }.getOrDefault(emptyList()))
        addAll(runCatching { readDtcs(DtcStatus.PERMANENT) }.getOrDefault(emptyList()))
    }

    /**
     * Service 04. Erases stored/pending codes, freeze frames and readiness monitors.
     * Must only be called after explicit user confirmation (enforced by the UI).
     * @return true if at least one ECU acknowledged.
     */
    suspend fun clearDtcs(): Boolean = requestOrEmpty("04", 8000).any { it.data.firstOrNull() == 0x44 }

    suspend fun readMonitorStatus(): List<MonitorStatus> = requestOrEmpty("0101").mapNotNull { m ->
        val d = m.data
        if (d.size < 6 || d[0] != 0x41 || d[1] != 0x01) return@mapNotNull null
        decodeMonitors(m.ecu, d[2], d[3], d[4], d[5])
    }

    suspend fun readFreezeFrame(frame: Int = 0): List<FreezeFrame> {
        val trigger = requestOrEmpty("0202%02X".format(frame)).associate { m ->
            val d = m.data
            m.ecu to if (d.size >= 5 && d[0] == 0x42 && d[1] == 0x02) DtcCode.fromBytes(d[3], d[4]) else null
        }
        if (trigger.values.all { it == null }) return emptyList()
        val supported = HashMap<String, MutableSet<Int>>()
        var base = 0
        while (base <= 0xC0) {
            val msgs = requestOrEmpty("02%02X%02X".format(base, frame))
            var any = false
            for (m in msgs) {
                val d = m.data
                if (d.size < 7 || d[0] != 0x42 || d[1] != base) continue
                any = true
                val set = supported.getOrPut(m.ecu) { mutableSetOf() }
                for (i in 0 until 32) if (d[3 + i / 8] and (0x80 shr (i % 8)) != 0) set += base + i + 1
            }
            if (!any || supported.values.none { (base + 0x20) in it }) break
            base += 0x20
        }
        val frames = mutableListOf<FreezeFrame>()
        for ((ecu, dtc) in trigger) {
            if (dtc == null) continue
            val values = supported[ecu].orEmpty().filter { it != 0x02 && PidRegistry.get(it) != null }.sorted().flatMap { pid ->
                val def = PidRegistry.get(pid)!!
                requestOrEmpty("02%02X%02X".format(pid, frame)).filter { it.ecu == ecu }.flatMap { m ->
                    val d = m.data
                    if (d.size >= 3 + def.bytes && d[0] == 0x42 && d[1] == pid) def.decode(d.copyOfRange(3, 3 + def.bytes)) else emptyList()
                }
            }
            frames += FreezeFrame(ecu, dtc, values)
        }
        return frames
    }

    suspend fun readVehicleInfo(): VehicleInfo {
        val vinMsgs = runCatching { requestOrEmpty("0902", 6000) }.getOrDefault(emptyList())
        val vin = decodeVin(vinMsgs)
        val calIds = runCatching { requestOrEmpty("0904", 6000) }.getOrDefault(emptyList())
            .groupBy { it.ecu }
            .flatMap { (_, msgs) -> asciiChunks(msgs, 0x04, 16) }
        val names = runCatching { requestOrEmpty("090A", 6000) }.getOrDefault(emptyList())
            .groupBy { it.ecu }
            .mapValues { (_, msgs) -> asciiChunks(msgs, 0x0A, 20).joinToString(" ") }
            .filterValues { it.isNotBlank() }
        return VehicleInfo(vin, calIds, names)
    }

    companion object {
        /** Service 09 PID 02. CAN: one message 49 02 01 + 17 bytes; K-line/J1850: 5 messages of 4 bytes. */
        fun decodeVin(msgs: List<EcuMessage>): String? {
            val bytes = msgs.filter { it.data.size > 3 && it.data[0] == 0x49 && it.data[1] == 0x02 }
                .sortedBy { it.data[2] }
                .flatMap { it.data.drop(3) }
            val text = bytes.filter { it in 0x30..0x5A }.map { it.toChar() }.joinToString("")
            return text.takeLast(17).takeIf { it.length == 17 }
        }

        private fun asciiChunks(msgs: List<EcuMessage>, pid: Int, size: Int): List<String> {
            val bytes = msgs.filter { it.data.size > 3 && it.data[0] == 0x49 && it.data[1] == pid }
                .sortedBy { it.data[2] }
                .let { list -> if (list.size == 1) list.first().data.drop(3) else list.flatMap { it.data.drop(3) } }
            return bytes.chunked(size).map { chunk -> chunk.filter { it in 0x20..0x7E }.map { it.toChar() }.joinToString("").trim() }
                .filter { it.isNotEmpty() }
        }

        fun decodeMonitors(ecu: String, a: Int, b: Int, c: Int, d: Int): MonitorStatus {
            val diesel = b and 0x08 != 0
            val list = mutableListOf(
                Monitor("MISFIRE", "Ratés d'allumage/combustion", "Misfire", b and 0x01 != 0, b and 0x10 == 0),
                Monitor("FUEL", "Système carburant", "Fuel system", b and 0x02 != 0, b and 0x20 == 0),
                Monitor("COMPONENTS", "Composants", "Comprehensive components", b and 0x04 != 0, b and 0x40 == 0),
            )
            val names = if (!diesel) listOf(
                Triple("CATALYST", "Catalyseur", "Catalyst"),
                Triple("HEATED_CAT", "Catalyseur chauffé", "Heated catalyst"),
                Triple("EVAP", "Système EVAP", "Evaporative system"),
                Triple("SECONDARY_AIR", "Air secondaire", "Secondary air system"),
                Triple("RESERVED_4", "Réservé", "Reserved"),
                Triple("O2_SENSOR", "Sondes lambda", "Oxygen sensor"),
                Triple("O2_HEATER", "Chauffage sondes lambda", "Oxygen sensor heater"),
                Triple("EGR_VVT", "EGR / VVT", "EGR and/or VVT system"),
            ) else listOf(
                Triple("NMHC_CAT", "Catalyseur NMHC", "NMHC catalyst"),
                Triple("NOX_SCR", "NOx / SCR", "NOx/SCR monitor"),
                Triple("RESERVED_2", "Réservé", "Reserved"),
                Triple("BOOST", "Pression de suralimentation", "Boost pressure"),
                Triple("RESERVED_4", "Réservé", "Reserved"),
                Triple("EXHAUST_SENSOR", "Capteur gaz d'échappement", "Exhaust gas sensor"),
                Triple("PM_FILTER", "Filtre à particules", "PM filter"),
                Triple("EGR_VVT", "EGR / VVT", "EGR and/or VVT system"),
            )
            names.forEachIndexed { i, (id, fr, en) ->
                if (id.startsWith("RESERVED")) return@forEachIndexed
                val bit = 1 shl i
                list += Monitor(id, fr, en, c and bit != 0, d and bit == 0)
            }
            return MonitorStatus(ecu, milOn = a and 0x80 != 0, dtcCount = a and 0x7F, compressionIgnition = diesel, monitors = list)
        }
    }
}
