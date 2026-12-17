package com.autoexpert.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorTest {
    private fun v(s: Scenario, st: SimState, f: String?, red: String, black: String) =
        VirtualMultimeter.measure(s, st, f, MeterMode.DC_VOLTS, red, black).value!!

    @Test fun solverOhmsLawAndDivider() {
        val net = Netlist(listOf("A", "B", GND), listOf(Element.Source("s", "A", GND, 12.0, 1e-6), Element.Resistor("r1", "A", "B", 1000.0), Element.Resistor("r2", "B", GND, 3000.0)))
        val sol = Solver.solve(net)
        assertEquals(9.0, sol.v("B"), 1e-3)
        assertEquals(0.003, sol.current("r1"), 1e-6)
        assertEquals(4000.0, Solver.resistance(net, "A", GND), 1.0)
    }

    @Test fun startingHealthyCranksAndShowsSmallDrops() {
        val s = StartingScenario
        val crank = SimState(Ignition.CRANK)
        val sol = s.solve(crank, null)
        assertTrue(sol.current("motor") > 100)
        assertTrue(v(s, crank, null, "BP", GND) > 9.6)
        assertTrue(v(s, crank, null, "BP", "S30") < 0.5)
        assertTrue(s.observations(sol, crank, null).all { it.ok })
    }

    @Test fun eachStartingFaultIsMeasurable() {
        val s = StartingScenario
        val crank = SimState(Ignition.CRANK)
        assertTrue(v(s, crank, "weak_battery", "BP", GND) < 9.6)
        assertTrue(v(s, crank, "corroded_cable", "BP", "S30") > 1.0)
        assertTrue(v(s, crank, "bad_ground", "ENG", GND) > 1.0)
        assertEquals(0.0, v(s, crank, "fuse_blown", "F", GND), 0.01)
        assertTrue(v(s, crank, "wire50_open", "K50", GND) > 11 && v(s, crank, "wire50_open", "S50", GND) < 0.1)
        assertTrue(s.solve(crank, "starter_open").current("motor") < 1)
        assertTrue(s.observations(s.solve(crank, "fuse_blown"), crank, "fuse_blown").any { !it.ok })
    }

    @Test fun resistanceIsRefusedOnPoweredCircuitAndWorksWhenDisconnected() {
        val s = LightingScenario
        val on = SimState(switchOn = true)
        val refused = VirtualMultimeter.measure(s, on, null, MeterMode.OHMS, "LG", "G")
        assertNull(refused.value); assertNotNull(refused.note)
        val off = on.copy(batteryConnected = false)
        // In circuit, the other lamp is in parallel (6.9 Ω // ≈ 7 Ω): a realistic trap for the learner.
        assertEquals(3.47, VirtualMultimeter.measure(s, off, null, MeterMode.OHMS, "LG", "G").value!!, 0.05)
        assertEquals(7.0, VirtualMultimeter.measure(s, off, "bulb_blown", MeterMode.OHMS, "LG", "G").value!!, 0.1)
        assertEquals("OL", VirtualMultimeter.measure(s, off, "fuse_blown", MeterMode.OHMS, "BP", "F").display)
        assertTrue(VirtualMultimeter.measure(s, off, null, MeterMode.CONTINUITY, "G", GND).beep)
    }

    @Test fun lightingGroundFaultDimsLampsAndShowsDrop() {
        val s = LightingScenario
        val on = SimState(switchOn = true)
        assertTrue(v(s, on, "bad_ground", "G", GND) > 2.0)
        assertTrue(v(s, on, null, "G", GND) < 0.1)
        assertTrue(s.observations(s.solve(on, "bad_ground"), on, "bad_ground").all { !it.ok })
    }

    @Test fun sensorSignalFollowsInputAndFaultsSetCodes() {
        val s = SensorScenario
        val on = SimState(Ignition.ON, sensorInput = 0.5)
        val sig = v(s, on, null, "SIG_E", "SG_E")
        assertEquals(2.5, sig, 0.1)
        assertEquals(5.0, v(s, on, null, "REF_S", "GND_S"), 0.2)
        assertTrue(v(s, on, "ref_open", "REF_S", "GND_S") < 0.1)
        assertTrue(v(s, on, "gnd_resistance", "SIG_E", "SG_E") > sig + 0.5)
        val obs = s.observations(s.solve(on, "sig_short"), on, "sig_short")
        assertTrue(obs.any { it.text.fr.contains("P0107") })
    }

    @Test fun injectorFaults() {
        val s = InjectorScenario
        val cmd = SimState(Ignition.RUN, switchOn = true)
        assertTrue(s.solve(cmd, null).current("coil") > 0.8)
        assertTrue(s.solve(cmd, "coil_open").current("coil") < 0.01)
        assertTrue(v(s, cmd, "supply_resistance", "R87", "INJ_A") > 5)
        val idle = SimState(Ignition.RUN, switchOn = false)
        assertTrue(s.solve(idle, "cmd_short").current("coil") > 0.8)
        assertTrue(s.solve(idle, null).current("coil") < 0.01)
    }

    @Test fun chargingFaults() {
        val s = ChargingScenario
        val run = SimState(Ignition.RUN, switchOn = true)
        assertTrue(v(s, run, null, "BP", GND) in 13.5..14.8)
        assertTrue(v(s, run, "no_charge", "BP", GND) < 13.0)
        assertTrue(v(s, run, "bplus_resistance", "BPLUS", "BP") > 0.5)
        assertTrue(v(s, run, "alt_ground", GND, "ENG") > 0.5) // return current flows from battery − to the engine
    }

    @Test fun scopeCapturesAreDeterministicAndFaultsChangeThem() {
        val a = VirtualScope.capture(ScopeSignal.CKP_INDUCTIVE, 800, null)
        val b = VirtualScope.capture(ScopeSignal.CKP_INDUCTIVE, 800, null)
        assertTrue(a.traces[0].samples.contentEquals(b.traces[0].samples))
        val gap = VirtualScope.capture(ScopeSignal.CKP_INDUCTIVE, 800, "air_gap")
        assertTrue(gap.vMax < a.vMax / 3)
        val inj = VirtualScope.capture(ScopeSignal.INJECTOR, 800, null, durationMs = 200.0)
        assertTrue(inj.vMax > 50)
        assertTrue(VirtualScope.capture(ScopeSignal.INJECTOR, 800, "open_coil", durationMs = 200.0).vMax < 15)
        val hall = VirtualScope.capture(ScopeSignal.CMP_HALL, 3000, null, durationMs = 200.0)
        assertNotNull(hall.frequencyHz)
        assertEquals(25.0, hall.frequencyHz!!, 2.0) // camshaft: one cycle per 2 crank revolutions at 3000 rpm
        assertEquals(2, VirtualScope.capture(ScopeSignal.CAN_BUS, 800, null, 0.1).traces.size)
        ScopeSignal.entries.forEach { sig -> VirtualScope.FAULTS[sig].orEmpty().forEach { f -> VirtualScope.capture(sig, 1500, f.id) } }
    }

    @Test fun workOrderScoring() {
        val w = WorkOrder.random(42)
        assertFalse(w.finished)
        val right = w.copy(answer = w.faultId ?: WorkOrder.NO_FAULT)
        assertTrue(right.correct); assertEquals(100, right.score)
        val wrong = w.copy(answer = "something_else")
        assertFalse(wrong.correct); assertEquals(0, wrong.score)
        // Every scenario/fault pair yields a complaint.
        Scenarios.all.forEach { s -> s.faults.forEach { f -> assertTrue(WorkOrder(s.id, f.id, 1).complaint.fr.isNotBlank()) } }
    }
}
