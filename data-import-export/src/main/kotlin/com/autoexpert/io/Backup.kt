package com.autoexpert.io

import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.VehicleProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupVehicle(val id: Long, val label: String, val profile: VehicleProfile, val createdAt: Long)

@Serializable
data class BackupCause(val faultId: String, val name: String, val probability: Double, val confidence: String)

@Serializable
data class BackupDiagnosticSession(
    val id: Long,
    val vehicleId: Long?,
    val createdAt: Long,
    val mileageKm: Int?,
    val case: DiagnosticCase,
    val causes: List<BackupCause>,
    val provisional: Boolean,
    val notes: String = "",
)

@Serializable
data class BackupSample(val key: String, val value: Double, val t: Long)

@Serializable
data class BackupObdSession(
    val id: Long,
    val vehicleId: Long?,
    val startedAt: Long,
    val protocol: String,
    val adapter: String,
    val simulated: Boolean,
    val dtcs: List<String>,
    val samples: List<BackupSample>,
    val notes: String = "",
)

@Serializable
data class BackupRepair(
    val id: Long,
    val vehicleId: Long,
    val date: Long,
    val mileageKm: Int?,
    val description: String,
    val partsReplaced: List<String>,
    val result: String,
    val beforeSessionId: Long? = null,
    val afterSessionId: Long? = null,
)

@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: Long,
    val appVersion: String,
    val vehicles: List<BackupVehicle> = emptyList(),
    val diagnostics: List<BackupDiagnosticSession> = emptyList(),
    val obdSessions: List<BackupObdSession> = emptyList(),
    val repairs: List<BackupRepair> = emptyList(),
    /** Raw JSON of knowledge packs imported by the user (the bundled base pack is not exported). */
    val importedPacks: List<String> = emptyList(),
) {
    companion object { const val FORMAT = "auto-expert-backup" }
}

object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    fun encode(b: Backup): String = json.encodeToString(Backup.serializer(), b)

    fun decode(text: String): Backup {
        val b = json.decodeFromString(Backup.serializer(), text)
        require(b.format == Backup.FORMAT) { "Ce fichier n'est pas une sauvegarde Auto Expert" }
        require(b.version <= 1) { "Sauvegarde créée par une version plus récente de l'application" }
        return b
    }
}
