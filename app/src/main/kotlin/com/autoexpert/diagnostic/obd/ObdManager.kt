package com.autoexpert.diagnostic.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.autoexpert.db.AppDatabase
import com.autoexpert.db.ObdSampleEntity
import com.autoexpert.db.ObdSessionEntity
import com.autoexpert.dtc.DtcStatus
import com.autoexpert.obd.analysis.Sample
import com.autoexpert.obd.elm.AdapterInfo
import com.autoexpert.obd.elm.Elm327Client
import com.autoexpert.obd.elm.ObdProtocol
import com.autoexpert.obd.pid.PidRegistry
import com.autoexpert.obd.service.EcuDtc
import com.autoexpert.obd.service.FreezeFrame
import com.autoexpert.obd.service.LiveDataPoller
import com.autoexpert.obd.service.MonitorStatus
import com.autoexpert.obd.service.ObdService
import com.autoexpert.obd.service.VehicleInfo
import com.autoexpert.obd.sim.SimulatedElm327
import com.autoexpert.obd.transport.ObdTransport
import com.autoexpert.obd.transport.TcpTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.net.Socket

/** Connection and data state of the OBD2 scanner, kept across screens. */
class ObdManager(private val context: Context, private val db: AppDatabase, private val scope: CoroutineScope) {

    enum class Status { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

    data class State(
        val status: Status = Status.DISCONNECTED,
        val transport: String = "",
        val simulated: Boolean = false,
        val adapter: AdapterInfo? = null,
        val adapterVoltage: Double? = null,
        val error: String? = null,
        val supported: Map<String, Set<Int>> = emptyMap(),
        val dtcs: List<EcuDtc>? = null,
        val freezeFrames: List<FreezeFrame>? = null,
        val monitors: List<MonitorStatus>? = null,
        val vehicleInfo: VehicleInfo? = null,
        val live: Map<String, Double> = emptyMap(),
        val history: Map<String, List<Pair<Long, Double>>> = emptyMap(),
        val polling: Boolean = false,
        val recording: Boolean = false,
        val selectedPids: List<Int> = PidRegistry.DEFAULT_LIVE,
        val busy: String? = null,
        val log: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var elm: Elm327Client? = null
    private var service: ObdService? = null
    private var pollJob: Job? = null
    private val recorded = mutableListOf<Sample>()

    private val btManager get() = context.getSystemService(BluetoothManager::class.java)

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BluetoothDevice> = runCatching { btManager?.adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())

    fun bluetoothAvailable(): Boolean = btManager?.adapter != null
    fun bluetoothEnabled(): Boolean = btManager?.adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun scanBle(onResult: (List<BluetoothDevice>) -> Unit): () -> Unit {
        val scanner = btManager?.adapter?.bluetoothLeScanner ?: run { onResult(emptyList()); return {} }
        val found = LinkedHashMap<String, BluetoothDevice>()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                found[result.device.address] = result.device
                onResult(found.values.toList())
            }
        }
        scanner.startScan(cb)
        val stop = { runCatching { scanner.stopScan(cb) }; Unit }
        scope.launch { delay(12_000); stop() }
        return stop
    }

    private fun log(dir: Char, text: String) {
        _state.update { it.copy(log = (it.log + "$dir ${text.replace("\r", " ")}").takeLast(200)) }
    }

    fun connectBluetooth(device: BluetoothDevice) = connect(BluetoothClassicTransport(btManager!!.adapter, device), false)
    fun connectBle(device: BluetoothDevice) = connect(BleTransport(context, device), false)
    fun connectSimulator(diesel: Boolean) = connect(SimulatedElm327(ObdProtocol.ISO_15765_4_CAN_11_500, SimulatedElm327.State().apply {
        if (diesel) { this.diesel = true; railPressureKpa = 30000; stored += listOf("P0299", "P2002"); freezeFrameDtc = "P0299" }
        else { stored += listOf("P0171"); pending += "P0302"; ltft1 = 14.0; stft1 = 6.0; freezeFrameDtc = "P0171" }
    }), true)

    fun connectWifi(host: String, port: Int) {
        // Use the Wi-Fi network explicitly: the adapter's hotspot has no internet and Android could otherwise route through mobile data.
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val wifi = cm?.allNetworks?.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
        connect(TcpTransport(host, port, socketFactory = { wifi?.socketFactory?.createSocket() ?: Socket() }), false)
    }

    private fun connect(transport: ObdTransport, simulated: Boolean) {
        scope.launch {
            disconnectInternal()
            _state.value = State(status = Status.CONNECTING, transport = transport.description, simulated = simulated, selectedPids = _state.value.selectedPids)
            try {
                transport.open()
                val client = Elm327Client(transport, logger = ::log)
                val info = client.initialize()
                elm = client
                val svc = ObdService(client)
                service = svc
                val supported = if (info.vehicleResponded) runCatching { svc.supportedPids(refresh = true) }.getOrDefault(emptyMap()) else emptyMap()
                _state.update {
                    it.copy(
                        status = Status.CONNECTED, adapter = info, supported = supported, adapterVoltage = client.readAdapterVoltage(),
                        error = if (!info.vehicleResponded) "L'adaptateur répond mais le véhicule ne répond pas (${info.probeError?.token ?: "?"}). Contact mis ? Véhicule compatible OBD2 ?" else null,
                    )
                }
            } catch (e: Exception) {
                runCatching { transport.close() }
                _state.update { it.copy(status = Status.ERROR, error = e.message ?: e.toString()) }
            }
        }
    }

    private suspend fun disconnectInternal() {
        pollJob?.cancel(); pollJob = null
        runCatching { elm?.close() }
        elm = null; service = null
    }

    fun disconnect() = scope.launch {
        if (_state.value.recording) stopRecording(null)
        disconnectInternal()
        _state.value = State(selectedPids = _state.value.selectedPids)
    }

    private fun op(label: String, block: suspend (ObdService) -> Unit) {
        val svc = service ?: return
        if (_state.value.polling) stopPolling()
        scope.launch {
            _state.update { it.copy(busy = label, error = null) }
            try { block(svc) } catch (e: Exception) { _state.update { it.copy(error = "$label : ${e.message}") } }
            _state.update { it.copy(busy = null) }
        }
    }

    fun readDtcs() = op("Lecture des codes") { svc ->
        val all = buildList {
            addAll(svc.readDtcs(DtcStatus.STORED))
            addAll(runCatching { svc.readDtcs(DtcStatus.PENDING) }.getOrDefault(emptyList()))
            addAll(runCatching { svc.readDtcs(DtcStatus.PERMANENT) }.getOrDefault(emptyList()))
        }
        _state.update { it.copy(dtcs = all) }
    }

    /** Service 04. Only called from the UI after the user confirmed the dialog. */
    fun clearDtcsConfirmed(onDone: (Boolean) -> Unit) = op("Effacement des codes") { svc ->
        val ok = svc.clearDtcs()
        onDone(ok)
        _state.update { it.copy(dtcs = null, freezeFrames = null, monitors = null) }
    }

    fun readFreezeFrame() = op("Lecture freeze frame") { svc -> _state.update { it.copy(freezeFrames = svc.readFreezeFrame()) } }
    fun readMonitors() = op("Lecture des moniteurs") { svc -> _state.update { it.copy(monitors = svc.readMonitorStatus()) } }
    fun readVehicleInfo() = op("Lecture des informations véhicule") { svc -> _state.update { it.copy(vehicleInfo = svc.readVehicleInfo()) } }

    fun setSelectedPids(pids: List<Int>) = _state.update { it.copy(selectedPids = pids) }

    fun startPolling() {
        val svc = service ?: return
        if (pollJob != null) return
        _state.update { it.copy(polling = true, error = null) }
        pollJob = scope.launch {
            try {
                val poller = LiveDataPoller(svc)
                val pids = poller.availablePids(_state.value.selectedPids)
                if (pids.isEmpty()) { _state.update { it.copy(error = "Aucun des paramètres choisis n'est pris en charge par le véhicule") } }
                poller.poll(pids, 250).collect { s ->
                    if (_state.value.recording) synchronized(recorded) { recorded += s }
                    _state.update {
                        val h = (it.history[s.key].orEmpty() + (s.timestampMs to s.value)).takeLast(240)
                        it.copy(live = it.live + (s.key to s.value), history = it.history + (s.key to h))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "Données en direct : ${e.message}") }
            } finally {
                _state.update { it.copy(polling = false) }
                pollJob = null
            }
        }
    }

    fun stopPolling() { pollJob?.cancel(); pollJob = null; _state.update { it.copy(polling = false) } }

    fun startRecording() { synchronized(recorded) { recorded.clear() }; _state.update { it.copy(recording = true) } }

    suspend fun stopRecording(vehicleId: Long?): Long? {
        _state.update { it.copy(recording = false) }
        val samples = synchronized(recorded) { recorded.toList().also { recorded.clear() } }
        if (samples.isEmpty()) return null
        val s = _state.value
        val id = db.sessions().insertObd(
            ObdSessionEntity(
                vehicleId = vehicleId, startedAt = samples.first().timestampMs, protocol = s.adapter?.protocol?.label ?: "",
                adapter = s.transport, simulated = s.simulated,
                dtcsJson = Json.encodeToString(ListSerializer(String.serializer()), s.dtcs.orEmpty().map { it.code.code }.distinct()),
            ),
        )
        db.sessions().insertSamples(samples.map { ObdSampleEntity(sessionId = id, key = it.key, value = it.value, t = it.timestampMs) })
        return id
    }
}
