package com.autoexpert.db.wiring

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Tables of the "Schémas & câblage" module. They live in a separate database (wiring.db) so the
 * existing diagnostic database is never migrated or altered.
 *
 * Source of truth: the raw JSON of each wiring pack (table WiringPacks). The 18 tables below are an
 * indexed projection rebuilt on each install. Every row carries the traceability required by the
 * specification: source, vehicle reference, version, years, verification date, reliability, status.
 */

/** Composite key shared by every projection table. */
data class WiringKey(
    val packId: String,
    val itemId: String,
)

/** Traceability columns shared by every projection table. */
data class WiringMeta(
    /** Display label (default language). */
    val label: String,
    /** CONFIRMED, GENERIC or UNVERIFIED. */
    val status: String,
    val sourceId: String?,
    /** Readable vehicle scope ("" = not tied to a vehicle). */
    val vehicleRef: String,
    /** Vehicle version(s) of the scope. */
    val vehicleVersion: String,
    val yearFrom: Int?,
    val yearTo: Int?,
    @ColumnInfo(name = "verifiedOn") val verifiedOn: String?,
    val reliability: Int,
    /** Version of the pack the row comes from. */
    val packVersion: Int,
    /** Parent id (component, connector, gearbox, diagram) when relevant, for indexed lookups. */
    val parentId: String?,
    /** JSON of the item, decoded with the wiring-library model. */
    val payload: String,
)

@Entity(tableName = "WiringPacks")
data class WiringPackEntity(
    @PrimaryKey val packId: String,
    val version: Int,
    val title: String,
    val json: String,
    val installedAt: Long,
    /** Packs shipped with the app cannot be removed. */
    val builtIn: Boolean,
)

@Entity(tableName = "WiringDiagrams", indices = [Index("parentId"), Index("status")])
data class WiringDiagramRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "WireColors", indices = [Index("parentId"), Index("status")])
data class WireColorRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "WireSections", indices = [Index("parentId"), Index("status")])
data class WireSectionRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "Connectors", indices = [Index("parentId"), Index("status")])
data class ConnectorRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "ConnectorPins", indices = [Index("parentId"), Index("status")])
data class ConnectorPinRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "PinFunctions", indices = [Index("parentId"), Index("status")])
data class PinFunctionRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "ElectricalSpecifications", indices = [Index("parentId"), Index("status")])
data class ElectricalSpecificationRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "Components", indices = [Index("parentId"), Index("status")])
data class ComponentRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "ComponentReferences", indices = [Index("parentId"), Index("status")])
data class ComponentReferenceRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "Gearboxes", indices = [Index("parentId"), Index("status")])
data class GearboxRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "GearboxSensors", indices = [Index("parentId"), Index("status")])
data class GearboxSensorRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "ECUConnections", indices = [Index("parentId"), Index("status")])
data class EcuConnectionRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "Fuses", indices = [Index("parentId"), Index("status")])
data class FuseRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "Relays", indices = [Index("parentId"), Index("status")])
data class RelayRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "GroundPoints", indices = [Index("parentId"), Index("status")])
data class GroundPointRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "CircuitPaths", indices = [Index("parentId"), Index("status")])
data class CircuitPathRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "VehicleImages", indices = [Index("parentId"), Index("status")])
data class VehicleImageRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)

@Entity(tableName = "TechnicalSources", indices = [Index("parentId"), Index("status")])
data class TechnicalSourceRow(@PrimaryKey @Embedded val key: WiringKey, @Embedded val meta: WiringMeta)
