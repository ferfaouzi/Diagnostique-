package com.autoexpert.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Text in the three application languages. French is the reference language. */
@Serializable
data class Txt(val fr: String, val en: String = "", val ar: String = "") {
    fun get(lang: String): String = when (lang) {
        "ar" -> ar.ifBlank { fr.ifBlank { en } }
        "en" -> en.ifBlank { fr }
        else -> fr.ifBlank { en }
    }

    companion object { val EMPTY = Txt("") }
}

@Serializable enum class FuelType { PETROL, DIESEL, HYBRID, ELECTRIC, LPG }
@Serializable enum class Aspiration { NATURAL, TURBO }
@Serializable enum class InjectionType { INDIRECT, DIRECT, COMMON_RAIL, UNIT_INJECTOR, DISTRIBUTOR_PUMP, CARBURETOR, UNKNOWN }

@Serializable
data class VehicleProfile(
    val make: String = "",
    val model: String = "",
    val year: Int? = null,
    val fuel: FuelType? = null,
    val aspiration: Aspiration? = null,
    val injection: InjectionType = InjectionType.UNKNOWN,
    val engineCode: String = "",
    val displacementCc: Int? = null,
    val powerKw: Int? = null,
    val vin: String = "",
    val mileageKm: Int? = null,
)

/**
 * Which vehicles a knowledge item applies to. Empty sets mean "any". Unknown vehicle
 * attributes are treated as compatible: the engine never excludes a cause because the
 * user did not fill a field.
 */
@Serializable
data class Applicability(
    val fuels: Set<FuelType> = emptySet(),
    val aspirations: Set<Aspiration> = emptySet(),
    val injections: Set<InjectionType> = emptySet(),
    val makes: Set<String> = emptySet(),
    val engineCodes: Set<String> = emptySet(),
) {
    fun matches(v: VehicleProfile): Boolean {
        if (fuels.isNotEmpty() && v.fuel != null && v.fuel !in fuels) {
            // Hybrids share the internal combustion engine faults of petrol engines
            if (!(v.fuel == FuelType.HYBRID && FuelType.PETROL in fuels)) return false
        }
        if (aspirations.isNotEmpty() && v.aspiration != null && v.aspiration !in aspirations) return false
        if (injections.isNotEmpty() && v.injection != InjectionType.UNKNOWN && v.injection !in injections) return false
        if (makes.isNotEmpty() && v.make.isNotBlank() && makes.none { it.equals(v.make, ignoreCase = true) }) return false
        if (engineCodes.isNotEmpty() && v.engineCode.isNotBlank() && engineCodes.none { it.equals(v.engineCode, ignoreCase = true) }) return false
        return true
    }

    companion object { val ANY = Applicability() }
}

/** How often a cause is seen in workshop practice, used as a coarse prior. */
@Serializable enum class Frequency(val prior: Double) { COMMON(3.0), OCCASIONAL(1.5), RARE(0.5) }

@Serializable enum class SafetyLevel { NONE, CAUTION, DO_NOT_DRIVE, HIGH_VOLTAGE, AIRBAG }

/**
 * Strength of an observation for or against a cause, expressed as a likelihood ratio.
 * These are expert-assigned weights, not statistics measured on a fleet: the UI
 * presents the resulting percentages as estimates only.
 */
@Serializable
enum class Strength(val lr: Double) {
    EXCLUDES(0.02),
    STRONG_AGAINST(0.2),
    MODERATE_AGAINST(0.45),
    WEAK_AGAINST(0.75),
    WEAK_FOR(1.5),
    MODERATE_FOR(2.5),
    STRONG_FOR(5.0),
    CONFIRMS(15.0),
}

/**
 * Link between an observation and a cause. Observation keys:
 * - `sym:<symptomId>` symptom reported
 * - `ans:<questionId>=<answerId>` answer to a question
 * - `dtc:<pattern>` code read or entered, `?` = any one char, `*` = any suffix (e.g. `dtc:P030?`)
 * - `obd:<findingId>` finding produced by a live data rule
 * - `test:<testId>=PASS|FAIL` result of a confirmation test
 * - `meas:<findingId>` conclusion of the electrical measurement assistant
 */
@Serializable
data class EvidenceLink(val evidence: String, val strength: Strength)

@Serializable enum class DataScope { GENERIC, ENGINE_SPECIFIC, MANUFACTURER }

@Serializable
data class Symptom(
    val id: String,
    val name: Txt,
    val category: String,
    val primary: Boolean = true,
    val applicability: Applicability = Applicability.ANY,
    val safety: SafetyLevel = SafetyLevel.NONE,
    val safetyNote: Txt? = null,
)

@Serializable
data class AnswerOption(
    val id: String,
    val text: Txt,
    /** Observations implied by this answer, e.g. answering "black smoke" implies `sym:black_smoke`. */
    val implies: List<String> = emptyList(),
)

@Serializable
data class Question(
    val id: String,
    val text: Txt,
    val answers: List<AnswerOption>,
    /** Asked only if one of these observations is present (empty = when relevant to candidates). */
    val askIf: List<String> = emptyList(),
    val applicability: Applicability = Applicability.ANY,
    val priority: Int = 0,
)

@Serializable
data class Fault(
    val id: String,
    val name: Txt,
    val description: Txt,
    /** Dotted system path, e.g. `diesel.injection`, `petrol.ignition`, `electrical.charging`. */
    val system: String,
    val applicability: Applicability = Applicability.ANY,
    val frequency: Frequency = Frequency.OCCASIONAL,
    val safety: SafetyLevel = SafetyLevel.NONE,
    val safetyNote: Txt? = null,
    val evidence: List<EvidenceLink>,
    val tests: List<String> = emptyList(),
    val repair: String? = null,
    val parts: List<String> = emptyList(),
    val kind: FaultKind = FaultKind.MECHANICAL,
    val scope: DataScope = DataScope.GENERIC,
)

@Serializable enum class FaultKind { MECHANICAL, ELECTRICAL, HYDRAULIC, ELECTRONIC }

@Serializable
data class DiagnosticTest(
    val id: String,
    val name: Txt,
    val system: String,
    val tools: List<Txt> = emptyList(),
    val steps: List<Txt>,
    val expected: Txt,
    val passConclusion: Txt,
    val failConclusion: Txt,
    val referenceValues: List<String> = emptyList(),
    /** 1 = quick visual check, 2 = needs common tools, 3 = needs dismantling or special tools. */
    val cost: Int = 2,
    val safety: SafetyLevel = SafetyLevel.NONE,
    val safetyNote: Txt? = null,
    val applicability: Applicability = Applicability.ANY,
)

@Serializable
data class ReferenceValue(
    val id: String,
    val name: Txt,
    val min: Double? = null,
    val max: Double? = null,
    val unit: String,
    val conditions: Txt,
    val scope: DataScope = DataScope.GENERIC,
    val source: Txt,
    val applicability: Applicability = Applicability.ANY,
)

@Serializable
data class RepairProcedure(
    val id: String,
    val name: Txt,
    val steps: List<Txt>,
    val verification: List<Txt> = emptyList(),
    val safety: List<Txt> = emptyList(),
    val parts: List<String> = emptyList(),
    val difficulty: Int = 2,
)

@Serializable
data class Part(val id: String, val name: Txt, val system: String)

@Serializable
data class DtcDefinition(
    val code: String,
    val description: Txt,
    val system: String = "",
    val scope: DataScope = DataScope.GENERIC,
    val makes: Set<String> = emptySet(),
    val safety: SafetyLevel = SafetyLevel.NONE,
)

@Serializable enum class Comparison {
    @SerialName("gt") GT, @SerialName("lt") LT, @SerialName("between") BETWEEN, @SerialName("outside") OUTSIDE
}

@Serializable enum class EngineState { ANY, CRANKING, RUNNING, RUNNING_WARM, IDLE_WARM, OFF }

@Serializable
data class Condition(val param: String, val op: Comparison, val value: Double, val value2: Double? = null)

/** A live data rule: when all conditions hold, finding `obd:<id>` is produced. */
@Serializable
data class LiveDataRule(
    val id: String,
    val finding: Txt,
    val conditions: List<Condition>,
    val state: EngineState = EngineState.ANY,
    val applicability: Applicability = Applicability.ANY,
    val scope: DataScope = DataScope.GENERIC,
)

/** A section of the technical library (e.g. "Diesel > Common rail"). */
@Serializable
data class SystemSection(val id: String, val name: Txt, val groups: List<String>, val description: Txt = Txt.EMPTY)

@Serializable
data class KnowledgePack(
    val packId: String,
    val version: Int,
    val title: Txt,
    val description: Txt = Txt.EMPTY,
    val author: String = "",
    val sections: List<SystemSection> = emptyList(),
    val symptoms: List<Symptom> = emptyList(),
    val questions: List<Question> = emptyList(),
    val faults: List<Fault> = emptyList(),
    val tests: List<DiagnosticTest> = emptyList(),
    val referenceValues: List<ReferenceValue> = emptyList(),
    val repairs: List<RepairProcedure> = emptyList(),
    val parts: List<Part> = emptyList(),
    val dtcs: List<DtcDefinition> = emptyList(),
    val liveRules: List<LiveDataRule> = emptyList(),
)
