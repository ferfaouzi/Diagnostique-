package com.autoexpert.electrical

import com.autoexpert.engine.Txt

/** Record of one answered step. */
data class StepRecord(val stepId: String, val input: String, val verdict: Txt?, val severity: Severity, val finding: String?)

/**
 * Walks a [Procedure]. Measurements are interpreted against the step's ranges, scaled ×2
 * for voltage steps on 24 V systems. The runner is immutable-friendly: each answer returns
 * a new state so the UI can go back.
 */
data class ProcedureRunner(
    val procedure: Procedure,
    val systemVoltage: Int = 12,
    val currentId: String? = procedure.start,
    val history: List<StepRecord> = emptyList(),
) {
    init { require(systemVoltage == 12 || systemVoltage == 24) }

    val current: Step? get() = currentId?.let { procedure.steps[it] }
    val finished: Boolean get() = current == null || current is Step.Conclusion
    val findings: Set<String> get() = history.mapNotNull { it.finding }.toSet()

    fun scaledRanges(step: Step.Measure): List<Range> {
        if (!step.scalesWithSystemVoltage || systemVoltage == 12) return step.ranges
        return step.ranges.map { it.copy(min = it.min?.times(2), max = it.max?.times(2)) }
    }

    /** Finds the range for a value; values falling in a rounding gap between ranges go to the nearest one. */
    fun interpret(step: Step.Measure, value: Double): Range {
        val ranges = scaledRanges(step)
        ranges.firstOrNull { it.contains(value) }?.let { return it }
        return ranges.minBy { r -> minOf(r.min?.let { kotlin.math.abs(it - value) } ?: Double.MAX_VALUE, r.max?.let { kotlin.math.abs(it - value) } ?: Double.MAX_VALUE) }
    }

    fun answerMeasure(value: Double): ProcedureRunner {
        val step = current as? Step.Measure ?: error("Current step is not a measurement")
        val r = interpret(step, value)
        val input = "%.2f %s".format(java.util.Locale.US, value, step.unit)
        return copy(currentId = r.next, history = history + StepRecord(step.id, input, r.verdict, r.severity, r.finding))
    }

    fun answerChoice(index: Int): ProcedureRunner {
        val step = current as? Step.Choice ?: error("Current step is not a choice")
        val o = step.options[index]
        return copy(currentId = o.next, history = history + StepRecord(step.id, o.label.fr, null, o.severity, o.finding))
    }

    fun back(): ProcedureRunner {
        if (history.isEmpty()) return this
        return copy(currentId = history.last().stepId, history = history.dropLast(1))
    }

    /** Labels for findings, used by the diagnostic engine to explain `meas:` evidence. */
    companion object {
        val FINDING_LABELS: Map<String, Txt> = mapOf(
            "battery_ok" to Txt("Mesure : batterie correcte", "Measurement: battery OK", "قياس: البطارية سليمة"),
            "battery_discharged" to Txt("Mesure : batterie déchargée", "Measurement: battery discharged", "قياس: البطارية فارغة"),
            "battery_weak_cranking" to Txt("Mesure : tension < 9,6 V au démarrage", "Measurement: < 9.6 V while cranking", "قياس: جهد منخفض عند التشغيل"),
            "charging_ok" to Txt("Mesure : tension de charge correcte", "Measurement: charging OK", "قياس: الشحن سليم"),
            "charging_low" to Txt("Mesure : tension de charge insuffisante", "Measurement: charging voltage low", "قياس: شحن ضعيف"),
            "charging_high" to Txt("Mesure : surcharge (> 15 V)", "Measurement: overcharging (> 15 V)", "قياس: شحن زائد"),
            "drain_ok" to Txt("Mesure : consommation au repos normale", "Measurement: normal rest current", "قياس: تسرب طبيعي"),
            "drain_high" to Txt("Mesure : consommation au repos excessive", "Measurement: excessive rest current", "قياس: تسرب مرتفع"),
            "vdrop_ok" to Txt("Mesure : chutes de tension démarrage correctes", "Measurement: starting voltage drops OK", "قياس: انخفاض الجهد سليم"),
            "vdrop_high" to Txt("Mesure : chute de tension excessive au démarrage", "Measurement: excessive voltage drop", "قياس: انخفاض جهد مرتفع"),
            "starter_ok" to Txt("Le démarreur entraîne normalement", "Starter cranks normally", "المارش يعمل طبيعياً"),
            "starter_signal_ok" to Txt("Mesure : commande démarreur présente", "Measurement: starter signal present", "قياس: إشارة المارش موجودة"),
            "starter_signal_missing" to Txt("Mesure : commande démarreur absente", "Measurement: starter signal missing", "قياس: إشارة المارش غائبة"),
            "vref_ok" to Txt("Mesure : référence 5 V correcte", "Measurement: 5 V reference OK", "قياس: مرجع 5 فولت سليم"),
            "vref_missing" to Txt("Mesure : référence 5 V absente/anormale", "Measurement: 5 V reference missing/abnormal", "قياس: مرجع 5 فولت غائب"),
        ).mapKeys { "meas:${it.key}" }
    }
}
