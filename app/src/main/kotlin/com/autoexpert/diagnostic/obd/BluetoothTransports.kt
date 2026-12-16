package com.autoexpert.diagnostic.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import com.autoexpert.obd.transport.ObdTransport
import com.autoexpert.obd.transport.ObdTransportException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID

/** ELM327 Bluetooth Classic adapters expose the Serial Port Profile (RFCOMM). */
@SuppressLint("MissingPermission") // permissions are requested by the UI before any call
class BluetoothClassicTransport(private val adapter: BluetoothAdapter, private val device: BluetoothDevice) : ObdTransport {
    private var socket: BluetoothSocket? = null

    override val description: String get() = "Bluetooth ${device.name ?: device.address}"
    override val isOpen: Boolean get() = socket?.isConnected == true

    override suspend fun open() = withContext(Dispatchers.IO) {
        runCatching { adapter.cancelDiscovery() }
        val attempts = listOf<() -> BluetoothSocket>(
            { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
        )
        var last: Exception? = null
        for (create in attempts) {
            try {
                val s = create()
                s.connect()
                socket = s
                return@withContext
            } catch (e: IOException) {
                last = e
            }
        }
        throw ObdTransportException("Connexion Bluetooth impossible avec ${device.name ?: device.address}. Vérifiez l'appairage et que l'adaptateur est alimenté.", last)
    }

    override suspend fun write(data: ByteArray) = withContext(Dispatchers.IO) {
        try {
            socket?.outputStream?.apply { write(data); flush() } ?: throw ObdTransportException("Transport fermé")
        } catch (e: IOException) {
            throw ObdTransportException("Liaison Bluetooth perdue", e)
        }
        Unit
    }

    override suspend fun read(timeoutMs: Long): ByteArray = withContext(Dispatchers.IO) {
        val input = socket?.inputStream ?: throw ObdTransportException("Transport fermé")
        val deadline = System.currentTimeMillis() + timeoutMs
        try {
            while (System.currentTimeMillis() < deadline) {
                val n = input.available()
                if (n > 0) {
                    val buf = ByteArray(n)
                    val r = input.read(buf)
                    return@withContext if (r > 0) buf.copyOf(r) else ByteArray(0)
                }
                delay(10)
            }
        } catch (e: IOException) {
            throw ObdTransportException("Liaison Bluetooth perdue", e)
        }
        ByteArray(0)
    }

    override suspend fun close() = withContext(Dispatchers.IO) {
        runCatching { socket?.close() }
        socket = null
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}

/**
 * BLE ELM327 clones use a vendor serial service (often FFF0/FFF1/FFF2 or FFE0/FFE1).
 * The transport looks for a characteristic with NOTIFY and one with WRITE in the same
 * service, so it works with the common variants without hard-coding a single UUID.
 */
@SuppressLint("MissingPermission")
class BleTransport(private val context: Context, private val device: BluetoothDevice) : ObdTransport {
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private val incoming = Channel<ByteArray>(Channel.UNLIMITED)
    private var connected = CompletableDeferred<Boolean>()
    private var servicesReady = CompletableDeferred<Boolean>()
    private var writeDone: CompletableDeferred<Boolean>? = null

    override val description: String get() = "BLE ${device.name ?: device.address}"
    override val isOpen: Boolean get() = gatt != null && writeChar != null

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connected.complete(true)
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connected.complete(false)
                servicesReady.complete(false)
                incoming.close(ObdTransportException("Liaison BLE perdue"))
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            servicesReady.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            c.value?.let { incoming.trySend(it.copyOf()) }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            incoming.trySend(value.copyOf())
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            writeDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    override suspend fun open() {
        connected = CompletableDeferred(); servicesReady = CompletableDeferred()
        val g = withContext(Dispatchers.Main) { device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE) }
        gatt = g
        if (withTimeoutOrNull(10_000) { connected.await() } != true) { close(); throw ObdTransportException("Connexion BLE impossible") }
        if (withTimeoutOrNull(10_000) { servicesReady.await() } != true) { close(); throw ObdTransportException("Services BLE introuvables") }
        val candidates = g.services.filter { s -> !s.uuid.toString().startsWith("00001800") && !s.uuid.toString().startsWith("00001801") }
        var notify: BluetoothGattCharacteristic? = null
        var write: BluetoothGattCharacteristic? = null
        for (s in candidates) {
            val n = s.characteristics.firstOrNull { it.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0 }
            val w = s.characteristics.firstOrNull { it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 }
            if (n != null && w != null) { notify = n; write = w; break }
        }
        if (notify == null || write == null) { close(); throw ObdTransportException("Ce périphérique BLE n'expose pas de service série compatible ELM327") }
        g.setCharacteristicNotification(notify, true)
        notify.getDescriptor(CCCD)?.let { d ->
            val value = if (notify.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, value) else {
                @Suppress("DEPRECATION") run { d.value = value; g.writeDescriptor(d) }
            }
        }
        delay(300)
        writeChar = write
    }

    override suspend fun write(data: ByteArray) {
        val g = gatt ?: throw ObdTransportException("Transport fermé")
        val c = writeChar ?: throw ObdTransportException("Transport fermé")
        // Default ATT MTU allows 20 bytes per write.
        for (chunk in data.toList().chunked(20)) {
            val bytes = chunk.toByteArray()
            val noResponse = c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
            val type = if (noResponse) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            writeDone = CompletableDeferred()
            val ok = if (Build.VERSION.SDK_INT >= 33) g.writeCharacteristic(c, bytes, type) == BluetoothGatt.GATT_SUCCESS else {
                @Suppress("DEPRECATION") run { c.writeType = type; c.value = bytes; g.writeCharacteristic(c) }
            }
            if (!ok) throw ObdTransportException("Écriture BLE refusée")
            withTimeoutOrNull(1000) { writeDone?.await() }
        }
    }

    override suspend fun read(timeoutMs: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val first = try {
            withTimeoutOrNull(timeoutMs) { incoming.receive() }
        } catch (e: Exception) {
            throw ObdTransportException("Liaison BLE perdue", e)
        } ?: return ByteArray(0)
        out.write(first)
        while (true) { val more = incoming.tryReceive().getOrNull() ?: break; out.write(more) }
        return out.toByteArray()
    }

    override suspend fun close() {
        runCatching { gatt?.disconnect(); gatt?.close() }
        gatt = null
        writeChar = null
    }

    companion object {
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
