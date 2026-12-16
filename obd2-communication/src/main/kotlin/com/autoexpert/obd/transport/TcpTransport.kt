package com.autoexpert.obd.transport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * Wi-Fi OBD2 adapters expose a raw TCP socket. Most ELM327 Wi-Fi clones use
 * 192.168.0.10:35000; the address stays configurable because it varies by adapter.
 */
class TcpTransport(
    private val host: String = DEFAULT_HOST,
    private val port: Int = DEFAULT_PORT,
    private val connectTimeoutMs: Int = 5000,
    private val socketFactory: () -> Socket = { Socket() },
) : ObdTransport {

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override val description: String get() = "Wi-Fi $host:$port"
    override val isOpen: Boolean get() = socket?.isConnected == true && socket?.isClosed == false

    override suspend fun open() = withContext(Dispatchers.IO) {
        try {
            val s = socketFactory()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket = s
            input = s.getInputStream()
            output = s.getOutputStream()
        } catch (e: IOException) {
            throw ObdTransportException("Connexion Wi-Fi impossible vers $host:$port", e)
        }
    }

    override suspend fun write(data: ByteArray) = withContext(Dispatchers.IO) {
        val out = output ?: throw ObdTransportException("Transport fermé")
        try {
            out.write(data)
            out.flush()
        } catch (e: IOException) {
            throw ObdTransportException("Liaison Wi-Fi perdue", e)
        }
    }

    override suspend fun read(timeoutMs: Long): ByteArray = withContext(Dispatchers.IO) {
        val s = socket ?: throw ObdTransportException("Transport fermé")
        val inp = input ?: throw ObdTransportException("Transport fermé")
        try {
            s.soTimeout = timeoutMs.coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
            val buf = ByteArray(1024)
            val n = inp.read(buf)
            if (n < 0) throw ObdTransportException("Adaptateur déconnecté")
            buf.copyOf(n)
        } catch (_: SocketTimeoutException) {
            ByteArray(0)
        } catch (e: IOException) {
            throw ObdTransportException("Liaison Wi-Fi perdue", e)
        }
    }

    override suspend fun close() = withContext(Dispatchers.IO) {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    companion object {
        const val DEFAULT_HOST = "192.168.0.10"
        const val DEFAULT_PORT = 35000
    }
}
