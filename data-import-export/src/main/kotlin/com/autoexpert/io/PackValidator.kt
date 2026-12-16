package com.autoexpert.io

import com.autoexpert.dtc.DtcCode
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.KnowledgeJson
import com.autoexpert.engine.KnowledgePack
import kotlinx.serialization.SerializationException

data class PackIssue(val severity: Level, val message: String) {
    enum class Level { ERROR, WARNING }
}

data class PackImportResult(val pack: KnowledgePack?, val issues: List<PackIssue>) {
    val ok: Boolean get() = pack != null && issues.none { it.severity == PackIssue.Level.ERROR }
}

/**
 * Validates a knowledge pack before it is accepted. References may point to items of
 * packs already installed ([existing]) so that packs can extend each other.
 */
object PackValidator {

    fun parse(text: String, existing: KnowledgeBase = KnowledgeBase.EMPTY): PackImportResult {
        val pack = try {
            KnowledgeJson.decodePack(text)
        } catch (e: SerializationException) {
            return PackImportResult(null, listOf(PackIssue(PackIssue.Level.ERROR, "JSON invalide : ${e.message?.take(300)}")))
        } catch (e: IllegalArgumentException) {
            return PackImportResult(null, listOf(PackIssue(PackIssue.Level.ERROR, "JSON invalide : ${e.message?.take(300)}")))
        }
        return PackImportResult(pack, validate(pack, existing))
    }

    fun validate(pack: KnowledgePack, existing: KnowledgeBase = KnowledgeBase.EMPTY): List<PackIssue> {
        val issues = mutableListOf<PackIssue>()
        fun err(m: String) { issues += PackIssue(PackIssue.Level.ERROR, m) }
        fun warn(m: String) { issues += PackIssue(PackIssue.Level.WARNING, m) }

        if (pack.packId.isBlank() || !pack.packId.matches(Regex("[A-Za-z0-9._-]+"))) err("packId invalide : '${pack.packId}'")
        if (pack.version < 1) err("version doit être ≥ 1")
        if (pack.title.fr.isBlank() && pack.title.en.isBlank()) err("titre manquant")

        fun dup(name: String, ids: List<String>) {
            ids.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("$name en double : $it") }
        }
        dup("section", pack.sections.map { it.id })
        dup("symptôme", pack.symptoms.map { it.id })
        dup("question", pack.questions.map { it.id })
        dup("panne", pack.faults.map { it.id })
        dup("test", pack.tests.map { it.id })
        dup("valeur de référence", pack.referenceValues.map { it.id })
        dup("procédure", pack.repairs.map { it.id })
        dup("code", pack.dtcs.map { it.code.uppercase() })
        dup("règle", pack.liveRules.map { it.id })

        val merged = KnowledgeBase(existing.packs.filter { it.packId != pack.packId } + pack)
        for (f in pack.faults) {
            if (f.name.fr.isBlank() && f.name.en.isBlank()) err("${f.id} : nom manquant")
            if (f.evidence.isEmpty()) err("${f.id} : aucun indice (evidence) défini")
            f.tests.filter { it !in merged.tests }.forEach { err("${f.id} : test inconnu $it") }
            f.repair?.let { if (it !in merged.repairs) err("${f.id} : procédure inconnue $it") }
            if (f.system !in merged.sections) warn("${f.id} : section '${f.system}' inconnue")
            for (e in f.evidence) {
                val kind = e.evidence.substringBefore(':', "")
                val body = e.evidence.substringAfter(':', "")
                when (kind) {
                    "sym" -> if (body !in merged.symptoms) err("${f.id} : symptôme inconnu $body")
                    "ans" -> {
                        val (q, a) = body.split('=').let { it[0] to it.getOrElse(1) { "" } }
                        if (merged.questions[q]?.answers?.none { it.id == a } != false) err("${f.id} : réponse inconnue $body")
                    }
                    "dtc" -> if (!Regex("^[PCBU][0-9A-F?*]{0,4}\\*?$").matches(body.uppercase())) err("${f.id} : motif DTC invalide $body")
                    "obd" -> if (body !in merged.liveRules) err("${f.id} : règle inconnue $body")
                    "test" -> if (body.substringBefore('=') !in merged.tests) err("${f.id} : test inconnu ${body.substringBefore('=')}")
                    "meas" -> Unit
                    else -> err("${f.id} : type d'indice inconnu '${e.evidence}'")
                }
            }
        }
        for (t in pack.tests) {
            if (t.steps.isEmpty()) err("${t.id} : aucune étape")
            t.referenceValues.filter { it !in merged.referenceValues }.forEach { err("${t.id} : valeur de référence inconnue $it") }
            if (t.cost !in 1..3) warn("${t.id} : coût hors 1..3")
        }
        for (r in pack.referenceValues) {
            if (r.unit.isBlank()) err("${r.id} : unité obligatoire")
            if (r.conditions.fr.isBlank() && r.conditions.en.isBlank()) err("${r.id} : conditions de mesure obligatoires")
            if (r.source.fr.isBlank() && r.source.en.isBlank()) err("${r.id} : source obligatoire")
            val mn = r.min; val mx = r.max
            if (mn != null && mx != null && mn > mx) err("${r.id} : min > max")
        }
        for (d in pack.dtcs) {
            if (DtcCode.parseOrNull(d.code) == null) err("code invalide : ${d.code}")
            if (d.description.fr.isBlank() && d.description.en.isBlank()) err("${d.code} : description manquante")
            val parsed = DtcCode.parseOrNull(d.code)
            if (parsed != null && parsed.scope == com.autoexpert.dtc.DtcScope.MANUFACTURER && d.makes.isEmpty())
                warn("${d.code} : code constructeur sans marque associée (makes)")
        }
        for (q in pack.questions) {
            if (q.answers.size < 2) err("${q.id} : au moins deux réponses")
            dup("réponse de ${q.id}", q.answers.map { it.id })
        }
        for (rule in pack.liveRules) if (rule.conditions.isEmpty()) err("${rule.id} : aucune condition")
        return issues
    }
}
