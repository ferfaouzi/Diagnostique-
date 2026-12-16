package com.autoexpert.wiring

import com.autoexpert.engine.VehicleProfile

/** Merged, indexed view over the installed wiring packs. Later packs override earlier ids. */
class WiringLibrary(val packs: List<WiringPack>) {
    private fun <T> merge(sel: (WiringPack) -> List<T>, key: (T) -> String): Map<String, T> {
        val out = LinkedHashMap<String, T>()
        packs.forEach { p -> sel(p).forEach { out[key(it)] = it } }
        return out
    }

    val sources = merge({ it.sources }) { it.id }
    val components = merge({ it.components }) { it.id }
    val references = merge({ it.references }) { it.id }
    val connectors = merge({ it.connectors }) { it.id }
    val pins = merge({ it.pins }) { "${it.connectorId}#${it.pin}" }
    val wires = merge({ it.wires }) { it.id }
    val fuses = merge({ it.fuses }) { it.id }
    val relays = merge({ it.relays }) { it.id }
    val grounds = merge({ it.grounds }) { it.id }
    val splices = merge({ it.splices }) { it.id }
    val diagrams = merge({ it.diagrams }) { it.id }
    val gearboxes = merge({ it.gearboxes }) { it.id }
    val specifications = merge({ it.specifications }) { it.id }
    val images = merge({ it.images }) { it.id }
    val ecuConnections = merge({ it.ecuConnections }) { "${it.ecuConnectorId}#${it.ecuPin}" }

    fun pinsOf(connectorId: String): List<ConnectorPin> {
        val c = connectors[connectorId] ?: return emptyList()
        val byPin = pins.values.filter { it.connectorId == connectorId }.associateBy { it.pin }
        return c.orderedPins.mapNotNull { byPin[it] }
    }

    fun connectorsOf(componentId: String): List<Connector> = connectors.values.filter { it.componentId == componentId }

    fun wiresAt(e: Endpoint): List<Wire> = wiresByEndpoint[e.key].orEmpty()

    private val wiresByEndpoint: Map<String, List<Wire>> by lazy {
        val m = HashMap<String, MutableList<Wire>>()
        wires.values.forEach { w -> m.getOrPut(w.from.key) { mutableListOf() } += w; m.getOrPut(w.to.key) { mutableListOf() } += w }
        m
    }

    // ---------- Wire tracing ----------

    data class TraceResult(
        val start: Endpoint,
        val wires: List<Wire>,
        /** Endpoints the trace went through: inline connectors and splices. */
        val passedThrough: List<Endpoint>,
        /** Where the circuit ends: component or ECU pins, grounds, fuses, relays. */
        val ends: List<Endpoint>,
    )

    private fun isPassThrough(e: Endpoint): Boolean = when (e.kind) {
        EndpointKind.SPLICE -> true
        EndpointKind.PIN -> connectors[e.ref]?.kind == ConnectorKind.INLINE
        else -> false
    }

    /**
     * Follows the conductor connected to [start] through inline connectors and splices, up to
     * the next component/ECU pins, ground points, fuses or relays. Fuses and relays are circuit
     * ends: crossing them would join different circuits.
     */
    fun trace(start: Endpoint): TraceResult {
        val visited = HashSet<String>()
        val wireSet = LinkedHashMap<String, Wire>()
        val through = mutableListOf<Endpoint>()
        val ends = mutableListOf<Endpoint>()
        val queue = ArrayDeque<Endpoint>()
        queue += start
        visited += start.key
        while (queue.isNotEmpty()) {
            val e = queue.removeFirst()
            for (w in wiresAt(e)) {
                if (wireSet.put(w.id, w) != null) continue
                val other = if (w.from.key == e.key) w.to else w.from
                if (!visited.add(other.key)) continue
                if (isPassThrough(other)) { through += other; queue += other } else ends += other
            }
        }
        return TraceResult(start, wireSet.values.toList(), through, ends)
    }

    // ---------- Vehicle availability ----------

    data class VehicleMatch(
        val diagrams: List<WiringDiagram>,
        val connectors: List<Connector>,
        val references: List<ComponentReference>,
        val gearboxes: List<Gearbox>,
        val images: List<VehicleImage>,
    ) {
        val hasVehicleData: Boolean get() = diagrams.isNotEmpty() || connectors.isNotEmpty() || references.isNotEmpty() || gearboxes.isNotEmpty()
    }

    /** Vehicle-specific items (restricted scope) that match the vehicle exactly. Generic items are not included. */
    fun forVehicle(v: VehicleProfile, version: String = "", ecuType: String = ""): VehicleMatch {
        fun ok(s: VehicleScope) = !s.isUnrestricted && s.matchesExactly(v, version, ecuType)
        return VehicleMatch(
            diagrams.values.filter { ok(it.scope) },
            connectors.values.filter { ok(it.scope) },
            references.values.filter { ok(it.scope) },
            gearboxes.values.filter { ok(it.scope) },
            images.values.filter { ok(it.scope) },
        )
    }

    /** Vehicle-specific connectors of a component for the vehicle, then generic typical layouts. */
    fun connectorsForComponent(componentId: String, v: VehicleProfile?): Pair<List<Connector>, List<Connector>> {
        val all = connectorsOf(componentId) + (components[componentId]?.typicalConnectors.orEmpty().mapNotNull { connectors[it] })
        val distinct = all.distinctBy { it.id }
        val specific = distinct.filter { !it.scope.isUnrestricted && v != null && it.scope.matchesExactly(v) }
        val generic = distinct.filter { it.scope.isUnrestricted }
        return specific to generic
    }
}
