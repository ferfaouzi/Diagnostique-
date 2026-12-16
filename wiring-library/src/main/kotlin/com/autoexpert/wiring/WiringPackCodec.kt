package com.autoexpert.wiring

import kotlinx.serialization.json.Json

data class WiringIssue(val error: Boolean, val message: String)

data class WiringImportResult(val pack: WiringPack?, val issues: List<WiringIssue>) {
    val ok: Boolean get() = pack != null && issues.none { it.error }
}

object WiringPackCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; prettyPrint = false }

    fun decode(text: String): WiringPack = json.decodeFromString(WiringPack.serializer(), text)
    fun encode(p: WiringPack): String = json.encodeToString(WiringPack.serializer(), p)

    fun parse(text: String, existing: WiringLibrary = WiringLibrary(emptyList())): WiringImportResult {
        val pack = try { decode(text) } catch (e: Exception) {
            return WiringImportResult(null, listOf(WiringIssue(true, "JSON invalide : ${e.message?.take(200)}")))
        }
        return WiringImportResult(pack, validate(pack, existing))
    }

    /**
     * Checks references between items and the honesty rules:
     * - CONFIRMED data must cite a known source, a verification date and a restricted vehicle scope;
     * - wire colours must be valid DIN IEC 60757 codes;
     * - pins must exist on their connector.
     */
    fun validate(p: WiringPack, existing: WiringLibrary = WiringLibrary(emptyList())): List<WiringIssue> {
        val out = mutableListOf<WiringIssue>()
        fun err(m: String) { out += WiringIssue(true, m) }
        fun warn(m: String) { out += WiringIssue(false, m) }
        if (p.packId.isBlank()) err("packId manquant")
        if (p.packId == GENERIC_PACK_ID && p.components.any { it.provenance.status == DataStatus.CONFIRMED }) err("Le paquet générique ne peut pas contenir de données confirmées")

        val lib = WiringLibrary(existing.packs.filter { it.packId != p.packId } + p)
        val sourceIds = lib.sources.keys

        fun dup(name: String, ids: List<String>) = ids.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("$name en double : $it") }
        dup("Composant", p.components.map { it.id }); dup("Connecteur", p.connectors.map { it.id }); dup("Fil", p.wires.map { it.id })
        dup("Broche", p.pins.map { "${it.connectorId}#${it.pin}" }); dup("Schéma", p.diagrams.map { it.id })

        fun checkProv(what: String, prov: Provenance, scope: VehicleScope?) {
            if (prov.sourceId != null && prov.sourceId !in sourceIds) err("$what : source inconnue ${prov.sourceId}")
            if (prov.reliability !in 0..5) err("$what : fiabilité hors plage 0–5")
            if (prov.verifiedOn != null && !Regex("\\d{4}-\\d{2}-\\d{2}").matches(prov.verifiedOn)) err("$what : date de vérification invalide (AAAA-MM-JJ)")
            if (prov.status == DataStatus.CONFIRMED) {
                if (prov.sourceId == null) err("$what : statut confirmé sans source")
                if (prov.verifiedOn == null) err("$what : statut confirmé sans date de vérification")
                if (scope != null && scope.isUnrestricted) err("$what : statut confirmé sans véhicule précis")
            }
        }

        p.components.forEach { c ->
            checkProv("Composant ${c.id}", c.provenance, null)
            c.typicalConnectors.forEach { if (it !in lib.connectors) err("Composant ${c.id} : connecteur type inconnu $it") }
        }
        p.references.forEach { r ->
            if (r.componentId !in lib.components) err("Référence ${r.id} : composant inconnu ${r.componentId}")
            if (r.connectorId != null && r.connectorId !in lib.connectors) err("Référence ${r.id} : connecteur inconnu")
            checkProv("Référence ${r.partNumber}", r.provenance, r.scope)
        }
        p.connectors.forEach { c ->
            if (c.pinCount !in 1..250) err("Connecteur ${c.id} : nombre de broches invalide")
            if (c.pinOrder.isNotEmpty() && c.pinOrder.size != c.pinCount) err("Connecteur ${c.id} : pinOrder ne contient pas ${c.pinCount} broches")
            if (c.componentId != null && c.componentId !in lib.components) err("Connecteur ${c.id} : composant inconnu")
            checkProv("Connecteur ${c.id}", c.provenance, c.scope)
        }
        p.pins.forEach { pin ->
            val c = lib.connectors[pin.connectorId]
            if (c == null) err("Broche ${pin.connectorId}#${pin.pin} : connecteur inconnu")
            else if (pin.pin !in c.orderedPins) err("Broche ${pin.pin} absente du connecteur ${c.id}")
            if (pin.color != null && WireColors.parse(pin.color) == null) err("Broche ${pin.connectorId}#${pin.pin} : couleur inconnue « ${pin.color} »")
            if (pin.sectionMm2 != null && pin.sectionMm2 !in 0.1..120.0) err("Broche ${pin.connectorId}#${pin.pin} : section invalide")
            val connectorScope = c?.scope
            if (pin.color != null && connectorScope != null && connectorScope.isUnrestricted) err("Broche ${pin.connectorId}#${pin.pin} : une couleur de fil n'a de sens que pour un véhicule précis")
            checkProv("Broche ${pin.connectorId}#${pin.pin}", pin.provenance, connectorScope)
        }
        fun endpointOk(e: Endpoint): Boolean = when (e.kind) {
            EndpointKind.PIN -> lib.connectors[e.ref]?.orderedPins?.contains(e.pin) == true
            EndpointKind.SPLICE -> e.ref in lib.splices
            EndpointKind.GROUND -> e.ref in lib.grounds
            EndpointKind.FUSE -> e.ref in lib.fuses
            EndpointKind.RELAY -> e.ref in lib.relays
        }
        p.wires.forEach { w ->
            if (!endpointOk(w.from)) err("Fil ${w.id} : extrémité inconnue ${w.from.key}")
            if (!endpointOk(w.to)) err("Fil ${w.id} : extrémité inconnue ${w.to.key}")
            if (w.color != null && WireColors.parse(w.color) == null) err("Fil ${w.id} : couleur inconnue « ${w.color} »")
            if (w.color == null) warn("Fil ${w.id} : couleur non documentée")
            if (w.sectionMm2 != null && w.sectionMm2 !in 0.1..120.0) err("Fil ${w.id} : section invalide")
            checkProv("Fil ${w.id}", w.provenance, null)
        }
        p.diagrams.forEach { d ->
            d.wires.forEach { if (it !in lib.wires) err("Schéma ${d.id} : fil inconnu $it") }
            d.nodes.forEach { n -> if (!endpointOk(Endpoint(n.kind, n.ref, if (n.kind == EndpointKind.PIN) (lib.connectors[n.ref]?.orderedPins?.firstOrNull() ?: "") else ""))) err("Schéma ${d.id} : élément inconnu ${n.ref}") }
            checkProv("Schéma ${d.id}", d.provenance, d.scope)
            val wiresConfirmed = d.wires.mapNotNull { lib.wires[it] }.all { it.provenance.status == DataStatus.CONFIRMED }
            if (d.provenance.status == DataStatus.CONFIRMED && !wiresConfirmed) err("Schéma ${d.id} confirmé mais certains fils ne le sont pas")
        }
        p.gearboxes.forEach { g -> g.connectorIds.forEach { if (it !in lib.connectors) err("Boîte ${g.id} : connecteur inconnu $it") }; checkProv("Boîte ${g.id}", g.provenance, g.scope) }
        p.specifications.forEach { s ->
            if (s.componentId !in lib.components) err("Valeur ${s.id} : composant inconnu")
            if (s.min != null && s.max != null && s.min > s.max) err("Valeur ${s.id} : min > max")
            checkProv("Valeur ${s.id}", s.provenance, s.scope)
        }
        p.images.forEach { i ->
            if (i.exactVehicle && i.scope.isUnrestricted) err("Image ${i.id} : « véhicule exact » sans véhicule précis")
            if (i.componentId != null && i.componentId !in lib.components) err("Image ${i.id} : composant inconnu")
        }
        p.ecuConnections.forEach { e ->
            if (lib.connectors[e.ecuConnectorId]?.orderedPins?.contains(e.ecuPin) != true) err("Liaison ECU : broche inconnue ${e.ecuConnectorId}#${e.ecuPin}")
            if (lib.connectors[e.connectorId]?.orderedPins?.contains(e.pin) != true) err("Liaison ECU : broche composant inconnue ${e.connectorId}#${e.pin}")
            e.wireIds.forEach { if (it !in lib.wires) err("Liaison ECU : fil inconnu $it") }
        }
        return out
    }

    const val GENERIC_PACK_ID = "wiring-generic"
}
