package com.autoexpert.engine

/** Merged, indexed view over one or more knowledge packs. Later packs override earlier ids. */
class KnowledgeBase(val packs: List<KnowledgePack>) {
    val sections: Map<String, SystemSection> = merge { it.sections.associateBy(SystemSection::id) }
    val symptoms: Map<String, Symptom> = merge { it.symptoms.associateBy(Symptom::id) }
    val questions: Map<String, Question> = merge { it.questions.associateBy(Question::id) }
    val faults: Map<String, Fault> = merge { it.faults.associateBy(Fault::id) }
    val tests: Map<String, DiagnosticTest> = merge { it.tests.associateBy(DiagnosticTest::id) }
    val referenceValues: Map<String, ReferenceValue> = merge { it.referenceValues.associateBy(ReferenceValue::id) }
    val repairs: Map<String, RepairProcedure> = merge { it.repairs.associateBy(RepairProcedure::id) }
    val parts: Map<String, Part> = merge { it.parts.associateBy(Part::id) }
    val dtcs: Map<String, DtcDefinition> = merge { it.dtcs.associateBy { d -> d.code.uppercase() } }
    val liveRules: Map<String, LiveDataRule> = merge { it.liveRules.associateBy(LiveDataRule::id) }

    private fun <T> merge(selector: (KnowledgePack) -> Map<String, T>): Map<String, T> {
        val out = LinkedHashMap<String, T>()
        packs.forEach { out.putAll(selector(it)) }
        return out
    }

    /** Faults linked to a DTC through their evidence patterns. */
    fun faultsForDtc(code: String): List<Fault> =
        faults.values.filter { f -> f.evidence.any { it.strength.lr > 1.0 && it.evidence.startsWith("dtc:") && Evidence.dtcMatches(it.evidence.removePrefix("dtc:"), code) } }

    fun faultsInSystem(prefix: String): List<Fault> = faults.values.filter { it.system == prefix || it.system.startsWith("$prefix.") }

    fun testsInSystem(prefix: String): List<DiagnosticTest> = tests.values.filter { it.system == prefix || it.system.startsWith("$prefix.") }

    companion object { val EMPTY = KnowledgeBase(emptyList()) }
}

object Evidence {
    fun sym(id: String) = "sym:$id"
    fun ans(q: String, a: String) = "ans:$q=$a"
    fun dtc(code: String) = "dtc:${code.uppercase()}"
    fun obd(id: String) = "obd:$id"
    fun test(id: String, passed: Boolean) = "test:$id=${if (passed) "PASS" else "FAIL"}"
    fun meas(id: String) = "meas:$id"

    /** Matches a DTC pattern: `?` any single character, `*` any suffix. */
    fun dtcMatches(pattern: String, code: String): Boolean {
        val p = pattern.uppercase()
        val c = code.uppercase()
        if (p.endsWith("*")) return c.startsWith(p.dropLast(1))
        if (p.length != c.length) return false
        return p.indices.all { p[it] == '?' || p[it] == c[it] }
    }

    /** Whether a link's evidence key is matched by the set of observations. */
    fun matches(linkKey: String, observations: Set<String>, dtcs: Collection<String>): Boolean =
        if (linkKey.startsWith("dtc:")) dtcs.any { dtcMatches(linkKey.removePrefix("dtc:"), it) }
        else linkKey in observations
}
