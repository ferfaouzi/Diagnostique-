package com.autoexpert.obd.service

import com.autoexpert.dtc.DtcCode
import com.autoexpert.dtc.DtcStatus
import com.autoexpert.obd.pid.ChannelValue

data class EcuDtc(val ecu: String, val code: DtcCode, val status: DtcStatus)

data class PidReading(val ecu: String, val pid: Int, val values: List<ChannelValue>, val timestampMs: Long)

data class FreezeFrame(val ecu: String, val triggerDtc: DtcCode?, val values: List<ChannelValue>)

data class VehicleInfo(
    val vin: String?,
    val calibrationIds: List<String>,
    val ecuNames: Map<String, String>,
)

/** Readiness monitors from service 01 PID 01. */
data class MonitorStatus(
    val ecu: String,
    val milOn: Boolean,
    val dtcCount: Int,
    val compressionIgnition: Boolean,
    val monitors: List<Monitor>,
)

data class Monitor(val id: String, val nameFr: String, val nameEn: String, val available: Boolean, val complete: Boolean)

/** Normalises ECU identifiers to a readable name where the address is standard. */
fun ecuLabel(ecu: String): String = when (ecu.uppercase()) {
    "7E8" -> "ECU #1 (7E8, moteur en général)"
    "7E9" -> "ECU #2 (7E9, souvent boîte)"
    "7EA" -> "ECU #3 (7EA)"
    "7EB" -> "ECU #4 (7EB)"
    "10" -> "ECU 10 (moteur en général)"
    "18" -> "ECU 18 (souvent boîte)"
    "--" -> "ECU (adresse inconnue)"
    else -> "ECU $ecu"
}
