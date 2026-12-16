package com.autoexpert.wiring

import java.text.Normalizer

/**
 * Offline search over the wiring library. Matches component names, part numbers, connector codes,
 * pin numbers ("pin 3", "T5/3"), gearbox names, DTC codes and vehicle scopes (make, model, engine
 * code, displacement, power in kW or hp, year).
 */
object WiringSearch {
    enum class Kind { COMPONENT, REFERENCE, CONNECTOR, PIN, DIAGRAM, GEARBOX }

    data class Hit(val kind: Kind, val id: String, val title: String, val detail: String, val score: Int, val status: DataStatus)

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9./ ]"), " ")

    private fun tokens(q: String): List<String> = normalize(q).split(' ', '/').filter { it.length >= 2 || it.all(Char::isDigit) }

    private fun scopeText(s: VehicleScope): String = buildString {
        append(s.makes.joinToString(" ")); append(' '); append(s.models.joinToString(" ")); append(' ')
        append(s.versions.joinToString(" ")); append(' '); append(s.engineCodes.joinToString(" ")); append(' ')
        append(s.ecuTypes.joinToString(" ")); append(' ')
        s.displacementsCc.forEach { append("$it ${"%.1f".format(java.util.Locale.US, it / 1000.0)} ") }
        s.powersKw.forEach { append("${it}kw $it ${(it * 1.35962).toInt()}cv ${(it * 1.35962).toInt()} ") }
        val from = s.yearFrom; val to = s.yearTo
        if (from != null || to != null) for (y in (from ?: to!!)..(to ?: from!!).coerceAtMost((from ?: to!!) + 30)) append("$y ")
    }

    fun search(lib: WiringLibrary, query: String, lang: String = "fr", limit: Int = 60): List<Hit> {
        val toks = tokens(query)
        if (toks.isEmpty()) return emptyList()
        val hits = mutableListOf<Hit>()
        fun score(text: String): Int {
            val n = " " + normalize(text) + " "
            var s = 0
            for (t in toks) { if (n.contains(" $t ")) s += 3 else if (n.contains(t)) s += 1 else return 0 }
            return s
        }
        lib.components.values.forEach { c ->
            val text = c.name.fr + " " + c.name.get(lang) + " " + c.menus.joinToString(" ") + " " + c.relatedDtcs.joinToString(" ") + " " + scopeText(c.scope)
            score(text).takeIf { it > 0 }?.let { hits += Hit(Kind.COMPONENT, c.id, c.name.get(lang), c.category.name, it, c.provenance.status) }
        }
        lib.references.values.forEach { r ->
            val comp = lib.components[r.componentId]
            val text = r.partNumber + " " + r.partNumber.replace(" ", "") + " " + r.supplier + " " + (comp?.name?.fr ?: "") + " " + scopeText(r.scope)
            score(text).takeIf { it > 0 }?.let { hits += Hit(Kind.REFERENCE, r.id, "${r.supplier} ${r.partNumber}".trim(), (comp?.name?.get(lang) ?: "") + " – " + r.scope.describe(), it + 1, r.provenance.status) }
        }
        lib.connectors.values.forEach { c ->
            val text = c.code + " " + c.name.fr + " " + c.name.get(lang) + " " + (c.componentId?.let { lib.components[it]?.name?.fr } ?: "") + " " + scopeText(c.scope)
            score(text).takeIf { it > 0 }?.let { hits += Hit(Kind.CONNECTOR, c.id, c.name.get(lang) + if (c.code.isNotBlank()) " (${c.code})" else "", "${c.pinCount} broches – " + c.scope.describe().ifBlank { "générique" }, it, c.provenance.status) }
        }
        // Pin queries: "pin 3", "broche 3", "T5/3" (connector code / pin)
        val pinNumber = Regex("(?:pin|broche|pine)\\s*([0-9a-z]+)").find(normalize(query))?.groupValues?.get(1)
        val codeSlash = Regex("([A-Za-z0-9]+)/([0-9]+)").find(query)
        lib.pins.values.forEach { p ->
            val conn = lib.connectors[p.connectorId] ?: return@forEach
            val matchesPin = (pinNumber != null && p.pin.equals(pinNumber, true)) ||
                (codeSlash != null && conn.code.equals(codeSlash.groupValues[1], true) && p.pin == codeSlash.groupValues[2])
            if (!matchesPin) return@forEach
            val rest = toks.filterNot { it == pinNumber || it == "pin" || it == "broche" || it == codeSlash?.value?.lowercase() }
            val text = conn.code + " " + conn.name.fr + " " + (conn.componentId?.let { lib.components[it]?.name?.fr } ?: "") + " " + scopeText(conn.scope)
            val n = normalize(text)
            if (rest.all { n.contains(it) }) hits += Hit(Kind.PIN, "${p.connectorId}#${p.pin}", "${conn.name.get(lang)} – PIN ${p.pin}", p.function.get(lang), 5, p.provenance.status)
        }
        lib.diagrams.values.forEach { d ->
            score(d.title.fr + " " + d.title.get(lang) + " " + d.menus.joinToString(" ") + " " + scopeText(d.scope)).takeIf { it > 0 }
                ?.let { hits += Hit(Kind.DIAGRAM, d.id, d.title.get(lang), d.scope.describe().ifBlank { "générique" }, it, d.provenance.status) }
        }
        lib.gearboxes.values.forEach { g ->
            score(g.name + " " + g.family + " " + g.manufacturerRef + " " + g.type.name + " " + scopeText(g.scope)).takeIf { it > 0 }
                ?.let { hits += Hit(Kind.GEARBOX, g.id, g.name, g.family, it, g.provenance.status) }
        }
        val statusRank = mapOf(DataStatus.CONFIRMED to 0, DataStatus.UNVERIFIED to 1, DataStatus.GENERIC to 2)
        return hits.sortedWith(compareByDescending<Hit> { it.score }.thenBy { statusRank[it.status] }).take(limit)
    }

    /** Finds part numbers of the library inside a text (e.g. OCR of a label). Spaces and dashes are ignored. */
    fun findReferencesInText(lib: WiringLibrary, text: String): List<ComponentReference> {
        val compact = text.uppercase().replace(Regex("[^A-Z0-9]"), "")
        return lib.references.values.filter { r ->
            val pn = r.partNumber.uppercase().replace(Regex("[^A-Z0-9]"), "")
            pn.length >= 5 && compact.contains(pn)
        }
    }
}
