package com.autoexpert.electrical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcedureRunnerTest {

    @Test fun `every procedure is a consistent graph`() {
        for (p in ElectricalProcedures.all) {
            assertTrue(p.id, p.start in p.steps)
            for (s in p.steps.values) {
                val nexts = when (s) {
                    is Step.Measure -> s.ranges.map { it.next }
                    is Step.Choice -> s.options.map { it.next }
                    is Step.Conclusion -> emptyList()
                }
                nexts.filterNotNull().forEach { assertTrue("${p.id}.${s.id} -> $it", it in p.steps) }
            }
        }
    }

    @Test fun `battery procedure reaches a conclusion and emits findings`() {
        var r = ProcedureRunner(ElectricalProcedures.battery)
        r = r.answerMeasure(12.65)
        assertEquals("crank", r.currentId)
        r = r.answerMeasure(8.9)
        assertTrue(r.finished)
        assertEquals(setOf("battery_ok", "battery_weak_cranking"), r.findings)
    }

    @Test fun `5V reference example follows the documented order`() {
        var r = ProcedureRunner(ElectricalProcedures.sensorReference)
        r = r.answerMeasure(0.0)           // reference absent
        assertEquals("fuse", r.currentId)  // 1-2: supply and fuse first
        r = r.answerChoice(0)
        assertEquals("unplug", r.currentId) // 4: unplug sensors sharing the reference
        r = r.answerChoice(1)
        assertEquals("at_ecu", r.currentId) // 6: harness and ECU
        r = r.answerMeasure(0.0)
        r = r.answerChoice(0)
        assertEquals("end_ecu", r.currentId)
        assertTrue("vref_missing" in r.findings)
        assertTrue(r.back().currentId == "harness")
    }

    @Test fun `24V systems scale voltage thresholds`() {
        val r24 = ProcedureRunner(ElectricalProcedures.battery, systemVoltage = 24)
        assertEquals("crank", r24.answerMeasure(25.2).currentId)
        assertEquals("end_dead", r24.answerMeasure(23.0).currentId)
        // non-voltage steps are not scaled
        val drain = ProcedureRunner(ElectricalProcedures.drain, systemVoltage = 24)
        assertEquals("end_ok", drain.answerMeasure(30.0).currentId)
    }

    @Test fun `values in rounding gaps go to the nearest range`() {
        val r = ProcedureRunner(ElectricalProcedures.battery).answerMeasure(12.495)
        assertEquals("crank", r.currentId)
    }
}
