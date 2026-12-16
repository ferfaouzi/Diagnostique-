package com.autoexpert.obd.transport

/**
 * Byte stream to an OBD2 adapter (ELM327 or compatible).
 * Implementations: Bluetooth Classic SPP and BLE (Android, in the app module),
 * Wi-Fi TCP ([TcpTransport]) and [com.autoexpert.obd.sim.SimulatedElm327] for tests.
 */
interface ObdTransport {
    /** Human readable description, e.g. "Wi-Fi 192.168.0.10:35000". */
    val description: String
    val isOpen: Boolean

    suspend fun open()

    suspend fun write(data: ByteArray)

    /**
     * Returns the bytes received so far, waiting at most [timeoutMs] for at least one byte.
     * Returns an empty array on timeout. Throws [ObdTransportException] if the link is lost.
     */
    suspend fun read(timeoutMs: Long): ByteArray

    suspend fun close()
}

open class ObdTransportException(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class TransportKind { BLUETOOTH_CLASSIC, BLUETOOTH_LE, WIFI, SIMULATOR }
