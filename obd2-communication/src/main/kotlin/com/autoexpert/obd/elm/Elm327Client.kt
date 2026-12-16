package com.autoexpert.obd.elm

import com.autoexpert.obd.transport.ObdTransport
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Low level ELM327 command channel: sends one command at a time and returns the
 * text received before the '>' prompt.
 */
class Elm327Client(
    val transport: ObdTransport,
    private val clock: () -> Long = System::currentTimeMillis,
    private val logger: (direction: Char, text: String) -> Unit = { _, _ -> },
) {
    private val mutex = Mutex()

    var adapterInfo: AdapterInfo? = null
        private set
    var protocol: ObdProtocol = ObdProtocol.AUTO
        private set

    suspend fun send(command: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): String = mutex.withLock {
        logger('>', command)
        transport.write((command + "\r").toByteArray(Charsets.US_ASCII))
        val sb = StringBuilder()
        val deadline = clock() + timeoutMs
        while (true) {
            val remaining = deadline - clock()
            if (remaining <= 0) throw ObdTimeoutException(command)
            val chunk = transport.read(minOf(remaining, 250L))
            if (chunk.isNotEmpty()) {
                sb.append(String(chunk, Charsets.US_ASCII))
                if (sb.indexOf(">") >= 0) break
            }
        }
        val text = sb.substring(0, sb.indexOf(">")).replace("\u0000", "")
        logger('<', text.trim())
        text
    }

    /** Sends an OBD request and returns parsed messages; throws on ELM error tokens. */
    suspend fun request(command: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): List<ResponseParser.EcuMessage> {
        val raw = send(command, timeoutMs)
        ElmError.detect(raw)?.let { throw ObdResponseException(command, it, raw.trim()) }
        return ResponseParser.parse(raw, protocol, command)
    }

    /**
     * Resets and configures the adapter, then lets it search for the vehicle protocol.
     * @param forced protocol to use instead of automatic detection.
     */
    suspend fun initialize(forced: ObdProtocol = ObdProtocol.AUTO): AdapterInfo {
        val reset = send("ATZ", 5000)
        val version = Regex("ELM327\\s*v?([0-9.]+)", RegexOption.IGNORE_CASE).find(reset)?.groupValues?.get(1)
        send("ATE0")          // echo off
        send("ATL0")          // linefeeds off
        send("ATS1")          // spaces on (parser accepts both)
        send("ATH1")          // headers on: identify each responding ECU
        runCatching { send("ATAT1") } // adaptive timing (not on every clone)
        send("ATSP${forced.elmCode}")
        // First request triggers the protocol search; can take several seconds on K-line.
        val probe = send("0100", 15000)
        val probeError = ElmError.detect(probe)
        val dpn = send("ATDPN")
        val found = ObdProtocol.fromDpn(ResponseParser.dataLines(dpn).firstOrNull() ?: "")
        protocol = found ?: forced
        val description = runCatching { send("AT@1").trim() }.getOrNull()?.takeIf { ElmError.detect(it) == null }
        val info = AdapterInfo(
            elmVersion = version,
            description = description,
            protocol = protocol,
            vehicleResponded = probeError == null && found != null,
            probeError = probeError,
        )
        adapterInfo = info
        return info
    }

    /** Voltage measured by the adapter on OBD pin 16 (ATRV). Null if unsupported. */
    suspend fun readAdapterVoltage(): Double? {
        val r = runCatching { send("ATRV") }.getOrNull() ?: return null
        return Regex("([0-9]+(?:\\.[0-9]+)?)\\s*V", RegexOption.IGNORE_CASE).find(r)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    suspend fun close() {
        runCatching { send("ATPC", 1000) } // protocol close
        transport.close()
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 4000L
    }
}

data class AdapterInfo(
    val elmVersion: String?,
    val description: String?,
    val protocol: ObdProtocol,
    val vehicleResponded: Boolean,
    val probeError: ElmError?,
)
