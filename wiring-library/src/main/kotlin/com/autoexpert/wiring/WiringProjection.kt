package com.autoexpert.wiring

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Flattens a wiring pack into rows for the 18 indexed tables. Each row keeps the item's traceability
 * (status, source, vehicle reference, years, verification date, reliability) and its JSON payload.
 */
object WiringProjection {
    data class Row(
        val itemId: String,
        val label: String,
        val status: DataStatus,
        val sourceId: String?,
        val scope: VehicleScope,
        val verifiedOn: String?,
        val reliability: Int,
        val parentId: String?,
        val payload: String,
    ) {
        val vehicleRef: String get() = scope.describe()
        val vehicleVersion: String get() = scope.versions.joinToString("/")
    }

    /** Pack id under which the vehicle-independent reference tables are stored. */
    const val REFERENCE_PACK_ID = "wiring-reference"

    private val json = Json { encodeDefaults = false }
    private fun <T> enc(s: KSerializer<T>, v: T) = json.encodeToString(s, v)

    private fun row(id: String, label: String, p: Provenance, scope: VehicleScope, parent: String?, payload: String) =
        Row(id, label, p.status, p.sourceId, scope, p.verifiedOn, p.reliability, parent, payload)

    /** Table name → rows. Table names match WiringDatabase.TABLES. */
    fun project(p: WiringPack): Map<String, List<Row>> {
        val noScope = VehicleScope()
        val connectors = p.connectors.associateBy { it.id }
        fun connectorScope(id: String) = connectors[id]?.scope ?: noScope
        val out = LinkedHashMap<String, List<Row>>()
        out["WiringDiagrams"] = p.diagrams.map { row(it.id, it.title.fr, it.provenance, it.scope, null, enc(WiringDiagram.serializer(), it)) }
        out["Connectors"] = p.connectors.map { row(it.id, it.name.fr, it.provenance, it.scope, it.componentId, enc(Connector.serializer(), it)) }
        out["ConnectorPins"] = p.pins.map {
            row("${it.connectorId}#${it.pin}", "${it.connectorId} / ${it.pin}", it.provenance, connectorScope(it.connectorId), it.connectorId, enc(ConnectorPin.serializer(), it))
        }
        out["ElectricalSpecifications"] = p.specifications.map { row(it.id, it.parameter.fr, it.provenance, it.scope, it.componentId, enc(ElectricalSpecification.serializer(), it)) }
        out["Components"] = p.components.map { row(it.id, it.name.fr, it.provenance, it.scope, null, enc(Component.serializer(), it)) }
        out["ComponentReferences"] = p.references.map { row(it.id, it.partNumber, it.provenance, it.scope, it.componentId, enc(ComponentReference.serializer(), it)) }
        out["Gearboxes"] = p.gearboxes.map { row(it.id, it.name, it.provenance, it.scope, null, enc(Gearbox.serializer(), it)) }
        out["GearboxSensors"] = p.gearboxes.flatMap { g ->
            (g.sensors + g.actuators).mapIndexed { i, s -> row("${g.id}#$i", s.name.fr, g.provenance, g.scope, g.id, enc(GearboxSensor.serializer(), s)) }
        }
        out["ECUConnections"] = p.ecuConnections.map {
            row("${it.ecuConnectorId}#${it.ecuPin}", "${it.ecuConnectorId}/${it.ecuPin} → ${it.connectorId}/${it.pin}", it.provenance,
                connectorScope(it.ecuConnectorId), it.componentId, enc(EcuConnection.serializer(), it))
        }
        out["Fuses"] = p.fuses.map { row(it.id, it.name, it.provenance, noScope, null, enc(Fuse.serializer(), it)) }
        out["Relays"] = p.relays.map { row(it.id, it.name, it.provenance, noScope, null, enc(Relay.serializer(), it)) }
        out["GroundPoints"] = p.grounds.map { row(it.id, it.name, it.provenance, noScope, null, enc(GroundPoint.serializer(), it)) }
        out["CircuitPaths"] = p.diagrams.flatMap { d ->
            val wires = p.wires.associateBy { it.id }
            val inDiagram = d.wires.mapNotNull { wires[it] }
            val circuits = d.circuits.ifEmpty { inDiagram.map { it.circuit }.distinct().map { Circuit(it, com.autoexpert.engine.Txt(it, it, it)) } }
            circuits.map { c ->
                val ids = inDiagram.filter { it.circuit == c.id }.map { it.id }
                row("${d.id}#${c.id}", c.name.fr, d.provenance, d.scope, d.id, json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Wire.serializer()), inDiagram.filter { it.id in ids }))
            }
        }
        out["VehicleImages"] = p.images.map { row(it.id, it.caption.fr.ifBlank { it.file }, it.provenance, it.scope, it.componentId, enc(VehicleImage.serializer(), it)) }
        out["TechnicalSources"] = p.sources.map { row(it.id, it.title, Provenance(DataStatus.UNVERIFIED), noScope, null, enc(TechnicalSource.serializer(), it)) }
        // Wires are stored with their circuit (CircuitPaths); colour and section tables are reference data.
        return out
    }

    /** Vehicle-independent reference tables: wire colours, wire sections, pin functions. */
    fun reference(): Map<String, List<Row>> {
        val g = Provenance.GENERIC
        val s = VehicleScope()
        return linkedMapOf(
            "WireColors" to WireColors.ALL.map {
                row(it.code, it.name.fr, g, s, null, """{"code":"${it.code}","argb":${it.argb},"aliases":"${it.aliases.joinToString(",")}"}""")
            },
            "WireSections" to WiringReference.SECTIONS.map { row(it.mm2.toString(), "${it.mm2} mm²", g, s, null, enc(WiringReference.Section.serializer(), it)) },
            "PinFunctions" to WiringReference.ROLES.map { row(it.role.name, it.name.fr, g, s, null, enc(WiringReference.RoleInfo.serializer(), it)) },
        )
    }
}
