package com.autoexpert.db.wiring

import androidx.room.withTransaction
import com.autoexpert.wiring.WiringImportResult
import com.autoexpert.wiring.WiringIssue
import com.autoexpert.wiring.WiringLibrary
import com.autoexpert.wiring.WiringPack
import com.autoexpert.wiring.WiringPackCodec
import com.autoexpert.wiring.WiringProjection
import com.autoexpert.wiring.WiringUserData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Wiring data access. Packs are stored as JSON (source of truth) and projected into the 18 indexed
 * tables. The in-memory [library] merges: generic pack, then imported packs, then the user's pack.
 */
class WiringRepository(private val db: WiringDatabase) {
    private val dao = db.wiring()
    private val mutex = Mutex()
    private val _library = MutableStateFlow(WiringLibrary(emptyList()))
    val library: StateFlow<WiringLibrary> = _library

    private fun now() = System.currentTimeMillis()

    /** Installs or updates the built-in generic pack and the reference tables, then loads everything. */
    suspend fun initialize(loadGeneric: () -> String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val generic = WiringPackCodec.decode(loadGeneric())
            val installed = dao.pack(generic.packId)
            if (installed == null || installed.version < generic.version) {
                db.withTransaction { writePack(generic, builtIn = true) }
            }
            if (dao.pack(WiringProjection.REFERENCE_PACK_ID) == null) {
                db.withTransaction {
                    writeRows(WiringProjection.REFERENCE_PACK_ID, 1, WiringProjection.reference())
                    dao.upsertPack(WiringPackEntity(WiringProjection.REFERENCE_PACK_ID, 1, "Tables de référence", "", now(), builtIn = true))
                }
            }
            reload()
        }
    }

    private fun reload() {
        val packs = dao.packs().filter { it.json.isNotBlank() }.mapNotNull { runCatching { WiringPackCodec.decode(it.json) }.getOrNull() }
        val ordered = packs.filter { it.packId == WiringPackCodec.GENERIC_PACK_ID } +
            packs.filter { it.packId != WiringPackCodec.GENERIC_PACK_ID && it.packId != WiringUserData.USER_PACK_ID } +
            packs.filter { it.packId == WiringUserData.USER_PACK_ID }
        _library.value = WiringLibrary(ordered)
    }

    private fun deleteRows(packId: String) {
        val w = db.openHelper.writableDatabase
        WiringDatabase.TABLES.forEach { w.execSQL("DELETE FROM `$it` WHERE packId = ?", arrayOf(packId)) }
    }

    private fun writePack(p: WiringPack, builtIn: Boolean) {
        deleteRows(p.packId)
        writeRows(p.packId, p.version, WiringProjection.project(p))
        dao.upsertPack(WiringPackEntity(p.packId, p.version, p.title.fr, WiringPackCodec.encode(p), now(), builtIn))
    }

    private fun writeRows(packId: String, version: Int, tables: Map<String, List<WiringProjection.Row>>) {
        fun k(r: WiringProjection.Row) = WiringKey(packId, r.itemId)
        fun m(r: WiringProjection.Row) = WiringMeta(
            label = r.label, status = r.status.name, sourceId = r.sourceId, vehicleRef = r.vehicleRef, vehicleVersion = r.vehicleVersion,
            yearFrom = r.scope.yearFrom, yearTo = r.scope.yearTo, verifiedOn = r.verifiedOn, reliability = r.reliability,
            packVersion = version, parentId = r.parentId, payload = r.payload,
        )
        tables.forEach { (table, rows) ->
            if (rows.isEmpty()) return@forEach
            when (table) {
                "WiringDiagrams" -> dao.insertWiringDiagram(rows.map { WiringDiagramRow(k(it), m(it)) })
                "WireColors" -> dao.insertWireColor(rows.map { WireColorRow(k(it), m(it)) })
                "WireSections" -> dao.insertWireSection(rows.map { WireSectionRow(k(it), m(it)) })
                "Connectors" -> dao.insertConnector(rows.map { ConnectorRow(k(it), m(it)) })
                "ConnectorPins" -> dao.insertConnectorPin(rows.map { ConnectorPinRow(k(it), m(it)) })
                "PinFunctions" -> dao.insertPinFunction(rows.map { PinFunctionRow(k(it), m(it)) })
                "ElectricalSpecifications" -> dao.insertElectricalSpecification(rows.map { ElectricalSpecificationRow(k(it), m(it)) })
                "Components" -> dao.insertComponent(rows.map { ComponentRow(k(it), m(it)) })
                "ComponentReferences" -> dao.insertComponentReference(rows.map { ComponentReferenceRow(k(it), m(it)) })
                "Gearboxes" -> dao.insertGearbox(rows.map { GearboxRow(k(it), m(it)) })
                "GearboxSensors" -> dao.insertGearboxSensor(rows.map { GearboxSensorRow(k(it), m(it)) })
                "ECUConnections" -> dao.insertEcuConnection(rows.map { EcuConnectionRow(k(it), m(it)) })
                "Fuses" -> dao.insertFuse(rows.map { FuseRow(k(it), m(it)) })
                "Relays" -> dao.insertRelay(rows.map { RelayRow(k(it), m(it)) })
                "GroundPoints" -> dao.insertGroundPoint(rows.map { GroundPointRow(k(it), m(it)) })
                "CircuitPaths" -> dao.insertCircuitPath(rows.map { CircuitPathRow(k(it), m(it)) })
                "VehicleImages" -> dao.insertVehicleImage(rows.map { VehicleImageRow(k(it), m(it)) })
                "TechnicalSources" -> dao.insertTechnicalSource(rows.map { TechnicalSourceRow(k(it), m(it)) })
                else -> error("Table inconnue $table")
            }
        }
    }

    /** Validates then installs a wiring pack (JSON). Nothing is written if there is any error. */
    suspend fun importPack(text: String): WiringImportResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            val r = WiringPackCodec.parse(text, _library.value)
            val p = r.pack
            when {
                p == null || r.issues.any { it.error } -> r
                p.packId == WiringPackCodec.GENERIC_PACK_ID || p.packId == WiringUserData.USER_PACK_ID || p.packId == WiringProjection.REFERENCE_PACK_ID ->
                    WiringImportResult(null, r.issues + WiringIssue(true, "Identifiant de paquet réservé : ${p.packId}"))
                else -> {
                    db.withTransaction { writePack(p, builtIn = false) }
                    reload()
                    r
                }
            }
        }
    }

    suspend fun removePack(packId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val p = dao.pack(packId) ?: return@withLock
            if (p.builtIn) return@withLock
            db.withTransaction { deleteRows(packId); dao.deletePack(packId) }
            reload()
        }
    }

    data class PackInfo(val packId: String, val version: Int, val title: String, val builtIn: Boolean, val installedAt: Long)

    suspend fun packs(): List<PackInfo> = withContext(Dispatchers.IO) {
        dao.packs().filter { it.json.isNotBlank() }.map { PackInfo(it.packId, it.version, it.title, it.builtIn, it.installedAt) }
    }

    fun userPack(): WiringPack = _library.value.packs.firstOrNull { it.packId == WiringUserData.USER_PACK_ID } ?: WiringUserData.empty()

    /** Applies a change to the user's pack; refused if the result does not validate. */
    suspend fun updateUserPack(change: (WiringPack) -> WiringPack): List<WiringIssue> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = userPack()
            val next = change(current).copy(version = current.version + 1)
            val issues = WiringPackCodec.validate(next, _library.value)
            if (issues.none { it.error }) {
                db.withTransaction { writePack(next, builtIn = false) }
                reload()
            }
            issues
        }
    }

    /** Row count of each of the 18 tables. */
    suspend fun tableCounts(): Map<String, Int> = withContext(Dispatchers.IO) {
        val r = db.openHelper.readableDatabase
        WiringDatabase.TABLES.associateWith { t -> r.query("SELECT COUNT(*) FROM `$t`").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 } }
    }
}
