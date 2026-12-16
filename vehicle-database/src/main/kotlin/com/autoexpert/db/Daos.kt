package com.autoexpert.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM Vehicles ORDER BY createdAt DESC") fun observeAll(): Flow<List<VehicleEntity>>
    @Query("SELECT * FROM Vehicles ORDER BY createdAt DESC") suspend fun all(): List<VehicleEntity>
    @Query("SELECT * FROM Vehicles WHERE id = :id") suspend fun get(id: Long): VehicleEntity?
    @Upsert suspend fun upsert(v: VehicleEntity): Long
    @Delete suspend fun delete(v: VehicleEntity)
    @Query("DELETE FROM Vehicles") suspend fun deleteAll()

    @Query("SELECT * FROM Manufacturers ORDER BY name") suspend fun manufacturers(): List<ManufacturerEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertManufacturers(list: List<ManufacturerEntity>)
    @Query("SELECT * FROM Models WHERE manufacturerId = :m ORDER BY name") suspend fun models(m: Long): List<ModelEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertModel(m: ModelEntity): Long
    @Query("SELECT * FROM Engines ORDER BY label") suspend fun engines(): List<EngineEntity>
    @Insert suspend fun insertEngine(e: EngineEntity): Long
    @Upsert suspend fun upsertEngineCode(c: EngineCodeEntity)
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM Knowledge_Packs ORDER BY source, packId") fun observePacks(): Flow<List<KnowledgePackEntity>>
    @Query("SELECT * FROM Knowledge_Packs ORDER BY CASE source WHEN 'bundled' THEN 0 ELSE 1 END, installedAt") suspend fun packs(): List<KnowledgePackEntity>
    @Query("SELECT * FROM Knowledge_Packs WHERE packId = :id") suspend fun pack(id: String): KnowledgePackEntity?
    @Upsert suspend fun upsertPack(p: KnowledgePackEntity)
    @Query("DELETE FROM Knowledge_Packs WHERE packId = :id") suspend fun deletePack(id: String)

    @Upsert suspend fun upsertDtcs(l: List<DtcCodeEntity>)
    @Upsert suspend fun upsertDtcCauses(l: List<DtcCauseEntity>)
    @Upsert suspend fun upsertSymptoms(l: List<SymptomEntity>)
    @Upsert suspend fun upsertTests(l: List<DiagnosticTestEntity>)
    @Upsert suspend fun upsertRepairs(l: List<RepairProcedureEntity>)
    @Upsert suspend fun upsertRefs(l: List<ReferenceValueEntity>)
    @Upsert suspend fun upsertElectrical(l: List<ElectricalFaultEntity>)
    @Upsert suspend fun upsertMechanical(l: List<MechanicalFaultEntity>)
    @Upsert suspend fun upsertParts(l: List<PartEntity>)
    @Upsert suspend fun upsertRules(l: List<KnowledgeRuleEntity>)

    @Query("DELETE FROM DTC_Codes WHERE packId = :p") suspend fun clearDtcs(p: String)
    @Query("DELETE FROM DTC_Causes WHERE packId = :p") suspend fun clearDtcCauses(p: String)
    @Query("DELETE FROM Symptoms WHERE packId = :p") suspend fun clearSymptoms(p: String)
    @Query("DELETE FROM Diagnostic_Tests WHERE packId = :p") suspend fun clearTests(p: String)
    @Query("DELETE FROM Repair_Procedures WHERE packId = :p") suspend fun clearRepairs(p: String)
    @Query("DELETE FROM Sensor_Reference_Values WHERE packId = :p") suspend fun clearRefs(p: String)
    @Query("DELETE FROM Electrical_Faults WHERE packId = :p") suspend fun clearElectrical(p: String)
    @Query("DELETE FROM Mechanical_Faults WHERE packId = :p") suspend fun clearMechanical(p: String)
    @Query("DELETE FROM Parts WHERE packId = :p") suspend fun clearParts(p: String)
    @Query("DELETE FROM Knowledge_Rules WHERE packId = :p") suspend fun clearRules(p: String)

    @Query("SELECT * FROM DTC_Codes WHERE code LIKE :q || '%' OR descFr LIKE '%' || :q || '%' OR descEn LIKE '%' || :q || '%' ORDER BY code LIMIT 100")
    suspend fun searchDtc(q: String): List<DtcCodeEntity>
    @Query("SELECT COUNT(*) FROM DTC_Codes") suspend fun dtcCount(): Int
    @Query("SELECT COUNT(*) FROM Electrical_Faults") suspend fun electricalCount(): Int
    @Query("SELECT COUNT(*) FROM Mechanical_Faults") suspend fun mechanicalCount(): Int

    @Transaction
    suspend fun replacePackIndex(
        packId: String, dtcs: List<DtcCodeEntity>, causes: List<DtcCauseEntity>, symptoms: List<SymptomEntity>, tests: List<DiagnosticTestEntity>,
        repairs: List<RepairProcedureEntity>, refs: List<ReferenceValueEntity>, electrical: List<ElectricalFaultEntity>,
        mechanical: List<MechanicalFaultEntity>, parts: List<PartEntity>, rules: List<KnowledgeRuleEntity>,
    ) {
        clearPackIndex(packId)
        upsertDtcs(dtcs); upsertDtcCauses(causes); upsertSymptoms(symptoms); upsertTests(tests); upsertRepairs(repairs)
        upsertRefs(refs); upsertElectrical(electrical); upsertMechanical(mechanical); upsertParts(parts); upsertRules(rules)
    }

    @Transaction
    suspend fun clearPackIndex(packId: String) {
        clearDtcs(packId); clearDtcCauses(packId); clearSymptoms(packId); clearTests(packId); clearRepairs(packId)
        clearRefs(packId); clearElectrical(packId); clearMechanical(packId); clearParts(packId); clearRules(packId)
    }
}

@Dao
interface SessionDao {
    @Insert suspend fun insertDiagnostic(s: DiagnosticSessionEntity): Long
    @Upsert suspend fun upsertDiagnostic(s: DiagnosticSessionEntity): Long
    @Query("SELECT * FROM Diagnostic_Sessions WHERE id = :id") suspend fun diagnostic(id: Long): DiagnosticSessionEntity?
    @Query("SELECT * FROM Diagnostic_Sessions WHERE vehicleId = :v ORDER BY createdAt DESC") fun observeDiagnostics(v: Long): Flow<List<DiagnosticSessionEntity>>
    @Query("SELECT * FROM Diagnostic_Sessions WHERE vehicleId IS NULL ORDER BY createdAt DESC") fun observeUnassignedDiagnostics(): Flow<List<DiagnosticSessionEntity>>
    @Query("SELECT * FROM Diagnostic_Sessions ORDER BY createdAt DESC") suspend fun allDiagnostics(): List<DiagnosticSessionEntity>
    @Query("DELETE FROM Diagnostic_Sessions WHERE id = :id") suspend fun deleteDiagnostic(id: Long)

    @Insert suspend fun insertObd(s: ObdSessionEntity): Long
    @Insert suspend fun insertSamples(l: List<ObdSampleEntity>)
    @Query("SELECT * FROM Obd_Sessions ORDER BY startedAt DESC") fun observeObd(): Flow<List<ObdSessionEntity>>
    @Query("SELECT * FROM Obd_Sessions ORDER BY startedAt DESC") suspend fun allObd(): List<ObdSessionEntity>
    @Query("SELECT * FROM Obd_Sessions WHERE vehicleId = :v ORDER BY startedAt DESC") fun observeObdForVehicle(v: Long): Flow<List<ObdSessionEntity>>
    @Query("SELECT * FROM Obd_Samples WHERE sessionId = :id ORDER BY t") suspend fun samples(id: Long): List<ObdSampleEntity>
    @Query("DELETE FROM Obd_Sessions WHERE id = :id") suspend fun deleteObd(id: Long)

    @Upsert suspend fun upsertRepair(r: RepairEntity): Long
    @Query("SELECT * FROM Vehicle_History WHERE vehicleId = :v ORDER BY date DESC") fun observeRepairs(v: Long): Flow<List<RepairEntity>>
    @Query("SELECT * FROM Vehicle_History ORDER BY date DESC") suspend fun allRepairs(): List<RepairEntity>
    @Query("DELETE FROM Vehicle_History WHERE id = :id") suspend fun deleteRepair(id: Long)
}
