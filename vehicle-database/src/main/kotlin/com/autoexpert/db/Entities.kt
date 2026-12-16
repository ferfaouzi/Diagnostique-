package com.autoexpert.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ---------------- Vehicle catalogue ----------------

@Entity(tableName = "Manufacturers", indices = [Index(value = ["name"], unique = true)])
data class ManufacturerEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val country: String = "")

@Entity(
    tableName = "Models",
    foreignKeys = [ForeignKey(entity = ManufacturerEntity::class, parentColumns = ["id"], childColumns = ["manufacturerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("manufacturerId")],
)
data class ModelEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val manufacturerId: Long, val name: String)

/** Engine family. `source` says where the data comes from: "user" or a pack id. */
@Entity(tableName = "Engines")
data class EngineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val fuel: String,
    val aspiration: String?,
    val injection: String,
    val displacementCc: Int?,
    val powerKw: Int?,
    val source: String,
)

@Entity(tableName = "EngineCodes", indices = [Index("engineId")])
data class EngineCodeEntity(@PrimaryKey val code: String, val engineId: Long?, val notes: String = "")

@Entity(tableName = "Vehicles")
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val make: String,
    val model: String,
    val year: Int?,
    val fuel: String?,
    val aspiration: String?,
    val injection: String,
    val engineCode: String,
    val displacementCc: Int?,
    val powerKw: Int?,
    val vin: String,
    val mileageKm: Int?,
    val createdAt: Long,
)

// ---------------- Knowledge (indexed projection of the packs) ----------------

/** Source of truth for the diagnostic engine: the raw JSON of each installed pack. */
@Entity(tableName = "Knowledge_Packs")
data class KnowledgePackEntity(
    @PrimaryKey val packId: String,
    val version: Int,
    val title: String,
    val source: String, // "bundled" or "imported"
    val installedAt: Long,
    val json: String,
)

@Entity(tableName = "DTC_Codes", indices = [Index("packId")])
data class DtcCodeEntity(
    @PrimaryKey val code: String,
    val descFr: String,
    val descEn: String,
    val descAr: String,
    val system: String,
    val scope: String,
    val packId: String,
)

@Entity(tableName = "DTC_Causes", primaryKeys = ["pattern", "faultId"], indices = [Index("faultId")])
data class DtcCauseEntity(val pattern: String, val faultId: String, val strength: String, val packId: String)

@Entity(tableName = "Symptoms")
data class SymptomEntity(@PrimaryKey val id: String, val nameFr: String, val nameEn: String, val nameAr: String, val category: String, val packId: String)

@Entity(tableName = "Diagnostic_Tests", indices = [Index("system")])
data class DiagnosticTestEntity(@PrimaryKey val id: String, val nameFr: String, val system: String, val cost: Int, val packId: String, val payload: String)

@Entity(tableName = "Repair_Procedures")
data class RepairProcedureEntity(@PrimaryKey val id: String, val nameFr: String, val difficulty: Int, val packId: String, val payload: String)

@Entity(tableName = "Sensor_Reference_Values")
data class ReferenceValueEntity(
    @PrimaryKey val id: String,
    val nameFr: String,
    val unit: String,
    val min: Double?,
    val max: Double?,
    val scope: String,
    val packId: String,
    val payload: String,
)

@Entity(tableName = "Electrical_Faults", indices = [Index("system")])
data class ElectricalFaultEntity(@PrimaryKey val id: String, val nameFr: String, val system: String, val frequency: String, val packId: String, val payload: String)

@Entity(tableName = "Mechanical_Faults", indices = [Index("system")])
data class MechanicalFaultEntity(@PrimaryKey val id: String, val nameFr: String, val system: String, val frequency: String, val packId: String, val payload: String)

@Entity(tableName = "Parts")
data class PartEntity(@PrimaryKey val id: String, val nameFr: String, val system: String, val packId: String)

/** Live data rules and adaptive questions. */
@Entity(tableName = "Knowledge_Rules")
data class KnowledgeRuleEntity(@PrimaryKey val id: String, val type: String, val labelFr: String, val packId: String, val payload: String)

// ---------------- User data ----------------

@Entity(
    tableName = "Diagnostic_Sessions",
    foreignKeys = [ForeignKey(entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("vehicleId")],
)
data class DiagnosticSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long?,
    val createdAt: Long,
    val mileageKm: Int?,
    /** Serialized DiagnosticCase. */
    val caseJson: String,
    /** Serialized list of BackupCause (top causes at save time). */
    val causesJson: String,
    val provisional: Boolean,
    val origin: String, // MANUAL, QUICK, OBD
    val notes: String = "",
)

@Entity(
    tableName = "Vehicle_History",
    foreignKeys = [ForeignKey(entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class RepairEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: Long,
    val mileageKm: Int?,
    val description: String,
    val partsJson: String,
    val result: String,
    val beforeSessionId: Long?,
    val afterSessionId: Long?,
)

@Entity(
    tableName = "Obd_Sessions",
    foreignKeys = [ForeignKey(entity = VehicleEntity::class, parentColumns = ["id"], childColumns = ["vehicleId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("vehicleId")],
)
data class ObdSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long?,
    val startedAt: Long,
    val protocol: String,
    val adapter: String,
    val simulated: Boolean,
    val dtcsJson: String,
    val notes: String = "",
)

@Entity(
    tableName = "Obd_Samples",
    foreignKeys = [ForeignKey(entity = ObdSessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class ObdSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val key: String,
    val value: Double,
    val t: Long,
)
