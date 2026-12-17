package com.autoexpert.sim

import com.autoexpert.engine.Txt
import kotlin.random.Random

/** One "work order": a scenario with a hidden fault (or none), the measurements made and the answer. */
data class WorkOrder(
    val scenarioId: String,
    val faultId: String?,
    val seed: Long,
    val log: List<String> = emptyList(),
    val answer: String? = null,
) {
    val scenario: Scenario get() = Scenarios.byId(scenarioId)!!
    val complaint: Txt get() = faultId?.let { f -> scenario.faults.first { it.id == f }.complaint } ?: scenario.noFaultComplaint
    val finished: Boolean get() = answer != null
    /** Correct when the user names the hidden fault, or "no fault" when there is none. */
    val correct: Boolean get() = answer == (faultId ?: NO_FAULT)

    fun record(line: String) = copy(log = log + line)

    /** 100 for a right answer with few measurements, minus 4 per measurement beyond 8; 0 if wrong. */
    val score: Int get() = if (!correct) 0 else (100 - 4 * (log.size - 8).coerceAtLeast(0)).coerceIn(40, 100)

    companion object {
        const val NO_FAULT = "none"

        /** New order: random scenario and fault; about one order in eight has no fault. */
        fun random(seed: Long = System.currentTimeMillis(), scenarioId: String? = null): WorkOrder {
            val rnd = Random(seed)
            val s = scenarioId?.let { Scenarios.byId(it) } ?: Scenarios.all[rnd.nextInt(Scenarios.all.size)]
            val fault = if (rnd.nextInt(8) == 0) null else s.faults[rnd.nextInt(s.faults.size)].id
            return WorkOrder(s.id, fault, seed)
        }
    }
}
