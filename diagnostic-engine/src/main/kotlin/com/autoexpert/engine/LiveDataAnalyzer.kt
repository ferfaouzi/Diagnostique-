package com.autoexpert.engine

data class LiveFinding(val rule: LiveDataRule, val values: Map<String, Double>) {
    val key: String get() = Evidence.obd(rule.id)
}

/**
 * Evaluates live data rules against a snapshot of OBD2 values. A rule is only evaluated
 * when every parameter it needs was actually received from the vehicle, and only in the
 * engine state it requires; missing data never produces a finding.
 */
class LiveDataAnalyzer(private val kb: KnowledgeBase) {

    fun engineState(values: Map<String, Double>): Set<EngineState> {
        val rpm = values["RPM"] ?: return setOf(EngineState.ANY)
        val out = mutableSetOf(EngineState.ANY)
        if (rpm < 100) { out += EngineState.OFF; return out }
        if (rpm <= 400) out += EngineState.CRANKING
        if (rpm > 400) out += EngineState.RUNNING
        val ect = values["ECT"]
        if (rpm > 400 && ect != null && ect >= 75.0) {
            out += EngineState.RUNNING_WARM
            val speed = values["SPEED"]
            if (rpm < 1100 && (speed == null || speed < 1.0)) out += EngineState.IDLE_WARM
        }
        return out
    }

    /** Adds computed channels; each is only computed from values that exist. */
    fun withDerived(values: Map<String, Double>): Map<String, Double> {
        val out = values.toMutableMap()
        fun sum(a: String, b: String, k: String) { val x = values[a]; val y = values[b]; if (x != null && y != null) out[k] = x + y }
        sum("STFT1", "LTFT1", "TRIM1")
        sum("STFT2", "LTFT2", "TRIM2")
        val map = values["MAP"]; val baro = values["BARO"]
        if (map != null && baro != null) out["BOOST_REL"] = map - baro
        val bc = values["BOOST_CMD"]; val ba = values["BOOST_ACT"]
        if (bc != null && ba != null) out["BOOST_DEV"] = ba - bc
        values["FRP"]?.let { out["FRP_MPA"] = it / 1000.0 }
        return out
    }

    fun analyze(values: Map<String, Double>, vehicle: VehicleProfile): List<LiveFinding> {
        if (values.isEmpty()) return emptyList()
        val all = withDerived(values)
        val states = engineState(values)
        return kb.liveRules.values.filter { rule ->
            rule.applicability.matches(vehicle) && rule.state in states &&
                rule.conditions.all { c -> all[c.param]?.let { v -> holds(c, v) } ?: false }
        }.map { rule -> LiveFinding(rule, rule.conditions.associate { it.param to all.getValue(it.param) }) }
    }

    private fun holds(c: Condition, v: Double): Boolean = when (c.op) {
        Comparison.GT -> v > c.value
        Comparison.LT -> v < c.value
        Comparison.BETWEEN -> v >= c.value && v <= (c.value2 ?: c.value)
        Comparison.OUTSIDE -> v < c.value || v > (c.value2 ?: c.value)
    }
}
