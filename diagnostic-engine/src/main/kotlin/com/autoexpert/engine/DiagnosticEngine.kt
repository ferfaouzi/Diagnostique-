package com.autoexpert.engine

import kotlin.math.ln

@kotlinx.serialization.Serializable
data class DiagnosticCase(
    val vehicle: VehicleProfile = VehicleProfile(),
    /** Reported symptoms; the first one is the main complaint. */
    val symptoms: List<String> = emptyList(),
    val answers: Map<String, String> = emptyMap(),
    val dtcs: List<String> = emptyList(),
    /** Snapshot of live OBD2 values actually received (channel key -> value). */
    val liveData: Map<String, Double> = emptyMap(),
    /** Findings of the electrical measurement assistant (`meas:` keys without prefix). */
    val measurements: Set<String> = emptySet(),
    /** Confirmation test results: test id -> passed. */
    val testResults: Map<String, Boolean> = emptyMap(),
)

enum class Confidence { LOW, MEDIUM, HIGH }

data class EvidenceItem(val key: String, val strength: Strength, val label: Txt)

data class TestRecommendation(
    val test: DiagnosticTest,
    val result: Boolean?,
    val conclusion: Txt?,
    val expectedGain: Double,
)

data class CauseAssessment(
    val fault: Fault,
    /** Estimated relative probability (0..1) among the listed causes and the residual. */
    val probability: Double,
    val confidence: Confidence,
    val supporting: List<EvidenceItem>,
    val contradicting: List<EvidenceItem>,
    val tests: List<TestRecommendation>,
    val confirmed: Boolean,
)

data class SafetyAlert(val level: SafetyLevel, val message: Txt, val source: String)

data class DiagnosticResult(
    val causes: List<CauseAssessment>,
    val excluded: List<CauseAssessment>,
    /** Share of probability left to causes the knowledge base does not cover. */
    val residualProbability: Double,
    val provisional: Boolean,
    val confidence: Confidence,
    val safetyAlerts: List<SafetyAlert>,
    val nextQuestions: List<Question>,
    val suggestedTest: TestRecommendation?,
    val liveFindings: List<LiveFinding>,
    val unknownDtcs: List<String>,
    val observationCount: Int,
) {
    val hasCandidates: Boolean get() = causes.isNotEmpty()
}

/**
 * Multi-step diagnostic engine: rule-based evidence combination with likelihood ratios
 * (naive Bayes), adaptive questioning by expected information gain, and test selection.
 * Works entirely offline and does not depend on any AI model.
 */
class DiagnosticEngine(val kb: KnowledgeBase, private val extraLabels: Map<String, Txt> = emptyMap()) {

    private val analyzer = LiveDataAnalyzer(kb)

    fun observations(case: DiagnosticCase, findings: List<LiveFinding>): Set<String> = buildSet {
        case.symptoms.forEach { add(Evidence.sym(it)) }
        case.answers.forEach { (q, a) ->
            add(Evidence.ans(q, a))
            kb.questions[q]?.answers?.firstOrNull { it.id == a }?.implies?.let { addAll(it) }
        }
        case.dtcs.forEach { add(Evidence.dtc(it)) }
        findings.forEach { add(it.key) }
        case.measurements.forEach { add(Evidence.meas(it)) }
        case.testResults.forEach { (t, p) -> add(Evidence.test(t, p)) }
    }

    private fun isObjective(key: String) = key.startsWith("dtc:") || key.startsWith("obd:") || key.startsWith("test:") || key.startsWith("meas:")

    private class Scored(val fault: Fault, val score: Double, val matched: List<EvidenceLink>, val confirmed: Boolean, val excluded: Boolean)

    private fun score(fault: Fault, obs: Set<String>, dtcs: List<String>): Scored? {
        val matched = fault.evidence.filter { Evidence.matches(it.evidence, obs, dtcs) }
        // A cause becomes a candidate only if something other than an answer points to it.
        val anchored = matched.any { it.strength.lr > 1.0 && !it.evidence.startsWith("ans:") }
        if (!anchored) return null
        var s = fault.frequency.prior
        // The same DTC pattern family matched several times counts once (strongest).
        matched.groupBy { if (it.evidence.startsWith("dtc:")) "dtc" + it.strength.name else it.evidence }
            .values.forEach { group -> s *= group.maxOf { it.strength.lr } }
        val confirmed = matched.any { it.strength == Strength.CONFIRMS && it.evidence.startsWith("test:") }
        val excluded = matched.any { it.strength == Strength.EXCLUDES }
        return Scored(fault, s, matched, confirmed, excluded)
    }

    fun evaluate(case: DiagnosticCase): DiagnosticResult {
        val findings = analyzer.analyze(case.liveData, case.vehicle)
        val obs = observations(case, findings)
        val dtcs = case.dtcs.map { it.uppercase() }
        val labeler = EvidenceLabeler(kb, findings, extraLabels)

        val scored = kb.faults.values
            .filter { it.applicability.matches(case.vehicle) }
            .mapNotNull { score(it, obs, dtcs) }
        val active = scored.filter { !it.excluded }.sortedByDescending { it.score }.take(MAX_CAUSES)
        val excluded = scored.filter { it.excluded }
        val total = active.sumOf { it.score } + RESIDUAL_WEIGHT
        val probs = active.associate { it.fault.id to it.score / total }
        val residual = RESIDUAL_WEIGHT / total

        val causes = active.map { s ->
            val p = probs.getValue(s.fault.id)
            assess(s, p, labeler, case)
        }
        val excludedAssessments = excluded.map { assess(it, 0.0, labeler, case) }

        val objectiveCount = obs.count { isObjective(it) }
        val top = causes.firstOrNull()
        val anyConfirmed = causes.any { it.confirmed }
        val provisional = !anyConfirmed && (top == null || top.probability < 0.5 || objectiveCount == 0 || obs.size < 3)
        val global = when {
            anyConfirmed -> Confidence.HIGH
            top != null && !provisional && top.confidence != Confidence.LOW -> Confidence.MEDIUM
            else -> Confidence.LOW
        }

        val unknown = dtcs.filter { it !in kb.dtcs }
        return DiagnosticResult(
            causes = causes,
            excluded = excludedAssessments,
            residualProbability = residual,
            provisional = provisional,
            confidence = global,
            safetyAlerts = safetyAlerts(case, causes, dtcs),
            nextQuestions = nextQuestions(case, active, probs, residual, obs),
            suggestedTest = suggestTest(case, active, probs, residual),
            liveFindings = findings,
            unknownDtcs = unknown,
            observationCount = obs.size,
        )
    }

    private fun assess(s: Scored, p: Double, labeler: EvidenceLabeler, case: DiagnosticCase): CauseAssessment {
        val supporting = s.matched.filter { it.strength.lr > 1.0 }.sortedByDescending { it.strength.lr }.map { EvidenceItem(it.evidence, it.strength, labeler.label(it.evidence, case)) }
        val contradicting = s.matched.filter { it.strength.lr < 1.0 }.sortedBy { it.strength.lr }.map { EvidenceItem(it.evidence, it.strength, labeler.label(it.evidence, case)) }
        val objectiveSupport = supporting.count { isObjective(it.key) }
        val confidence = when {
            s.confirmed -> Confidence.HIGH
            supporting.size >= 3 && objectiveSupport >= 1 && p >= 0.4 -> Confidence.HIGH
            supporting.size >= 2 && p >= 0.15 -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        val tests = s.fault.tests.mapNotNull { kb.tests[it] }.filter { it.applicability.matches(case.vehicle) }.map { t ->
            val r = case.testResults[t.id]
            TestRecommendation(t, r, r?.let { if (it) t.passConclusion else t.failConclusion }, 0.0)
        }
        return CauseAssessment(s.fault, p, confidence, supporting, contradicting, tests, s.confirmed)
    }

    private fun implied(case: DiagnosticCase): List<String> = case.answers.flatMap { (q, a) ->
        kb.questions[q]?.answers?.firstOrNull { it.id == a }?.implies.orEmpty()
    }.filter { it.startsWith("sym:") }.map { it.removePrefix("sym:") }

    private fun entropy(ps: Collection<Double>): Double = ps.filter { it > 0 }.sumOf { -it * ln(it) }

    /**
     * Expected entropy reduction over the candidate distribution if an observation with these
     * mutually exclusive outcomes is made. Each cause's likelihood ratios over the outcomes are
     * normalised into P(outcome | cause); unlinked outcomes get a neutral weight of 1.
     */
    private fun informationGain(
        active: List<Scored>, probs: Map<String, Double>, residual: Double, outcomes: List<String>,
    ): Double {
        val n = outcomes.size
        if (n < 2) return 0.0
        val h0 = entropy(probs.values + residual)
        // likelihood[cause][outcome]
        val likelihood = active.map { s ->
            val w = outcomes.map { key -> s.fault.evidence.firstOrNull { it.evidence == key }?.strength?.lr ?: 1.0 }
            val sum = w.sum()
            w.map { it / sum }
        }
        var expected = 0.0
        for (o in 0 until n) {
            val joint = active.mapIndexed { i, s -> probs.getValue(s.fault.id) * likelihood[i][o] }
            val jointResidual = residual / n
            val pa = joint.sum() + jointResidual
            if (pa <= 0) continue
            expected += pa * entropy(joint.map { it / pa } + (jointResidual / pa))
        }
        return h0 - expected
    }

    private fun nextQuestions(
        case: DiagnosticCase, active: List<Scored>, probs: Map<String, Double>, residual: Double, obs: Set<String>,
    ): List<Question> {
        if (active.isEmpty()) return emptyList()
        return kb.questions.values
            .filter { it.id !in case.answers && it.applicability.matches(case.vehicle) }
            .filter { q -> q.askIf.isEmpty() || q.askIf.any { Evidence.matches(it, obs, case.dtcs) } }
            .map { q -> q to informationGain(active, probs, residual, q.answers.map { Evidence.ans(q.id, it.id) }) }
            .filter { it.second > MIN_GAIN }
            .sortedWith(compareByDescending<Pair<Question, Double>> { it.second * (1.0 + it.first.priority * 0.05) })
            .take(MAX_QUESTIONS)
            .map { it.first }
    }

    private fun suggestTest(case: DiagnosticCase, active: List<Scored>, probs: Map<String, Double>, residual: Double): TestRecommendation? {
        if (active.isEmpty()) return null
        val candidates = active.flatMap { it.fault.tests }.distinct()
            .filter { it !in case.testResults }
            .mapNotNull { kb.tests[it] }
            .filter { it.applicability.matches(case.vehicle) }
        return candidates.map { t ->
            val gain = informationGain(active, probs, residual, listOf(Evidence.test(t.id, true), Evidence.test(t.id, false)))
            TestRecommendation(t, null, null, gain / t.cost.coerceAtLeast(1))
        }.filter { it.expectedGain > 0 }.maxByOrNull { it.expectedGain }
    }

    private fun safetyAlerts(case: DiagnosticCase, causes: List<CauseAssessment>, dtcs: List<String>): List<SafetyAlert> {
        val out = mutableListOf<SafetyAlert>()
        (case.symptoms + implied(case)).distinct().mapNotNull { kb.symptoms[it] }.filter { it.safety != SafetyLevel.NONE }.forEach {
            out += SafetyAlert(it.safety, it.safetyNote ?: it.name, "sym:${it.id}")
        }
        causes.filter { it.fault.safety != SafetyLevel.NONE && (it.probability >= 0.10 || it.confirmed) }.forEach {
            out += SafetyAlert(it.fault.safety, it.fault.safetyNote ?: it.fault.name, "fault:${it.fault.id}")
        }
        dtcs.mapNotNull { kb.dtcs[it] }.filter { it.safety != SafetyLevel.NONE }.forEach {
            out += SafetyAlert(it.safety, it.description, "dtc:${it.code}")
        }
        if (case.vehicle.fuel == FuelType.HYBRID || case.vehicle.fuel == FuelType.ELECTRIC) {
            out += SafetyAlert(SafetyLevel.HIGH_VOLTAGE, HV_WARNING, "vehicle")
        }
        return out.distinctBy { it.source }.sortedByDescending { it.level.ordinal }
    }

    companion object {
        const val MAX_CAUSES = 10
        const val MAX_QUESTIONS = 3
        const val RESIDUAL_WEIGHT = 1.0
        private const val MIN_GAIN = 0.005

        val HV_WARNING = Txt(
            fr = "Véhicule hybride/électrique : circuit haute tension (câbles orange). Intervention réservée à un technicien habilité, consignation obligatoire selon la procédure constructeur.",
            en = "Hybrid/electric vehicle: high-voltage system (orange cables). Work reserved to qualified technicians; follow the manufacturer's isolation procedure.",
            ar = "مركبة هجينة/كهربائية: نظام جهد عالٍ (كابلات برتقالية). العمل مخصص للفنيين المؤهلين مع اتباع إجراءات العزل الخاصة بالشركة المصنعة.",
        )
    }
}

/** Human readable labels for observation keys. */
class EvidenceLabeler(private val kb: KnowledgeBase, private val findings: List<LiveFinding>, private val extra: Map<String, Txt> = emptyMap()) {
    fun label(key: String, case: DiagnosticCase): Txt {
        extra[key]?.let { return it }
        val body = key.substringAfter(':')
        return when (key.substringBefore(':')) {
            "sym" -> kb.symptoms[body]?.name ?: Txt(body)
            "ans" -> {
                val (q, a) = body.split('=', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                val question = kb.questions[q]
                val answer = question?.answers?.firstOrNull { it.id == a }?.text
                if (question != null && answer != null) Txt(
                    fr = "${question.text.fr} → ${answer.fr}",
                    en = "${question.text.get("en")} → ${answer.get("en")}",
                    ar = "${question.text.get("ar")} ← ${answer.get("ar")}",
                ) else Txt(body)
            }
            "dtc" -> {
                val code = case.dtcs.firstOrNull { Evidence.dtcMatches(body, it) } ?: body
                val d = kb.dtcs[code.uppercase()]
                if (d != null) Txt("$code – ${d.description.fr}", "$code – ${d.description.get("en")}", "$code – ${d.description.get("ar")}") else Txt(code)
            }
            "obd" -> {
                val f = findings.firstOrNull { it.rule.id == body }
                val rule = f?.rule ?: kb.liveRules[body]
                val values = f?.values?.entries?.joinToString(", ") { "${it.key}=${"%.1f".format(java.util.Locale.US, it.value)}" }
                if (rule != null) Txt(
                    fr = rule.finding.fr + (values?.let { " ($it)" } ?: ""),
                    en = rule.finding.get("en") + (values?.let { " ($it)" } ?: ""),
                    ar = rule.finding.get("ar") + (values?.let { " ($it)" } ?: ""),
                ) else Txt(body)
            }
            "test" -> {
                val (t, r) = body.split('=', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                val test = kb.tests[t]
                val ok = r == "PASS"
                if (test != null) Txt(
                    fr = "${test.name.fr} : ${if (ok) "conforme" else "non conforme"}",
                    en = "${test.name.get("en")}: ${if (ok) "pass" else "fail"}",
                    ar = "${test.name.get("ar")}: ${if (ok) "مطابق" else "غير مطابق"}",
                ) else Txt(body)
            }
            else -> Txt(body)
        }
    }
}
