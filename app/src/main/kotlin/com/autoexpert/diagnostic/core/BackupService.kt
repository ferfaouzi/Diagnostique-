package com.autoexpert.diagnostic.core

import androidx.room.withTransaction
import com.autoexpert.db.AppDatabase
import com.autoexpert.db.DiagnosticSessionEntity
import com.autoexpert.db.KnowledgeRepository
import com.autoexpert.db.ObdSampleEntity
import com.autoexpert.db.ObdSessionEntity
import com.autoexpert.db.RepairEntity
import com.autoexpert.db.toEntity
import com.autoexpert.db.toProfile
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.io.Backup
import com.autoexpert.io.BackupCause
import com.autoexpert.io.BackupCodec
import com.autoexpert.io.BackupDiagnosticSession
import com.autoexpert.io.BackupObdSession
import com.autoexpert.io.BackupRepair
import com.autoexpert.io.BackupSample
import com.autoexpert.io.BackupVehicle
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Local backup: one JSON file written where the user chooses (Storage Access Framework). */
class BackupService(private val db: AppDatabase, private val knowledge: KnowledgeRepository) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val strings = ListSerializer(String.serializer())

    suspend fun export(appVersion: String): String {
        val s = db.sessions()
        val backup = Backup(
            exportedAt = System.currentTimeMillis(),
            appVersion = appVersion,
            vehicles = db.vehicles().all().map { BackupVehicle(it.id, it.label, it.toProfile(), it.createdAt) },
            diagnostics = s.allDiagnostics().map {
                BackupDiagnosticSession(
                    it.id, it.vehicleId, it.createdAt, it.mileageKm,
                    DiagnosisController.decodeCase(it.caseJson) ?: DiagnosticCase(),
                    DiagnosisController.decodeCauses(it.causesJson), it.provisional, it.notes,
                )
            },
            obdSessions = s.allObd().map { o ->
                BackupObdSession(
                    o.id, o.vehicleId, o.startedAt, o.protocol, o.adapter, o.simulated,
                    runCatching { json.decodeFromString(strings, o.dtcsJson) }.getOrDefault(emptyList()),
                    s.samples(o.id).map { BackupSample(it.key, it.value, it.t) }, o.notes,
                )
            },
            repairs = s.allRepairs().map {
                BackupRepair(it.id, it.vehicleId, it.date, it.mileageKm, it.description,
                    runCatching { json.decodeFromString(strings, it.partsJson) }.getOrDefault(emptyList()), it.result, it.beforeSessionId, it.afterSessionId)
            },
            importedPacks = knowledge.importedPackJsons(),
        )
        return BackupCodec.encode(backup)
    }

    data class ImportSummary(val vehicles: Int, val diagnostics: Int, val obdSessions: Int, val repairs: Int, val packs: Int, val packErrors: Int)

    /** Adds the backup content to the existing data (new ids are assigned, nothing is overwritten). */
    suspend fun import(text: String): ImportSummary {
        val b = BackupCodec.decode(text)
        val vehicleIds = HashMap<Long, Long>()
        val diagIds = HashMap<Long, Long>()
        db.withTransaction {
            b.vehicles.forEach { v -> vehicleIds[v.id] = db.vehicles().upsert(v.profile.toEntity(0, v.label, v.createdAt)) }
            b.diagnostics.forEach { d ->
                diagIds[d.id] = db.sessions().insertDiagnostic(
                    DiagnosticSessionEntity(
                        vehicleId = d.vehicleId?.let { vehicleIds[it] }, createdAt = d.createdAt, mileageKm = d.mileageKm,
                        caseJson = json.encodeToString(DiagnosticCase.serializer(), d.case),
                        causesJson = json.encodeToString(ListSerializer(BackupCause.serializer()), d.causes),
                        provisional = d.provisional, origin = "MANUAL", notes = d.notes,
                    ),
                )
            }
            b.obdSessions.forEach { o ->
                val id = db.sessions().insertObd(
                    ObdSessionEntity(vehicleId = o.vehicleId?.let { vehicleIds[it] }, startedAt = o.startedAt, protocol = o.protocol, adapter = o.adapter,
                        simulated = o.simulated, dtcsJson = json.encodeToString(strings, o.dtcs), notes = o.notes),
                )
                db.sessions().insertSamples(o.samples.map { ObdSampleEntity(sessionId = id, key = it.key, value = it.value, t = it.t) })
            }
            b.repairs.forEach { r ->
                val vid = vehicleIds[r.vehicleId] ?: return@forEach
                db.sessions().upsertRepair(
                    RepairEntity(vehicleId = vid, date = r.date, mileageKm = r.mileageKm, description = r.description,
                        partsJson = json.encodeToString(strings, r.partsReplaced), result = r.result,
                        beforeSessionId = r.beforeSessionId?.let { diagIds[it] }, afterSessionId = r.afterSessionId?.let { diagIds[it] }),
                )
            }
        }
        var packErrors = 0
        b.importedPacks.forEach { if (!knowledge.importPack(it).ok) packErrors++ }
        return ImportSummary(b.vehicles.size, b.diagnostics.size, b.obdSessions.size, b.repairs.count { it.vehicleId in vehicleIds }, b.importedPacks.size - packErrors, packErrors)
    }
}
