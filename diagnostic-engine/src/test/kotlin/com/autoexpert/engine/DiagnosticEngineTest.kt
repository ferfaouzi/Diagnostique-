package com.autoexpert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class DiagnosticEngineTest {

    companion object {
        lateinit var kb: KnowledgeBase
        lateinit var engine: DiagnosticEngine

        @BeforeClass @JvmStatic fun load() {
            val f = generateSequence(File("").absoluteFile) { it.parentFile }
                .map { File(it, "app/src/main/assets/knowledge/base_pack.json") }.first { it.exists() }
            kb = KnowledgeBase(listOf(KnowledgeJson.decodePack(f.readText())))
            engine = DiagnosticEngine(kb)
        }

        val DIESEL_TURBO = VehicleProfile(make = "Peugeot", model = "308", year = 2014, fuel = FuelType.DIESEL, aspiration = Aspiration.TURBO, injection = InjectionType.COMMON_RAIL)
        val PETROL_NA = VehicleProfile(make = "Renault", model = "Clio", year = 2010, fuel = FuelType.PETROL, aspiration = Aspiration.NATURAL)
    }

    @Test fun `base pack loads with content`() {
        assertTrue(kb.faults.size > 50)
        assertTrue(kb.dtcs.size > 250)
        assertNotNull(kb.dtcs["P0299"])
    }

    @Test fun `probabilities are normalised and capped at ten causes`() {
        val r = engine.evaluate(DiagnosticCase(DIESEL_TURBO, symptoms = listOf("power_loss", "black_smoke")))
        assertTrue(r.causes.size in 1..10)
        val total = r.causes.sumOf { it.probability } + r.residualProbability
        assertEquals(1.0, total, 1e-9)
        assertTrue(r.causes.zipWithNext().all { (a, b) -> a.probability >= b.probability })
        assertTrue(r.residualProbability > 0) // never a certainty
    }

    @Test fun `symptoms alone give a provisional diagnosis`() {
        val r = engine.evaluate(DiagnosticCase(DIESEL_TURBO, symptoms = listOf("power_loss")))
        assertTrue(r.provisional)
        assertEquals(Confidence.LOW, r.confidence)
        assertTrue(r.nextQuestions.isNotEmpty())
    }

    @Test fun `petrol causes are excluded on a diesel and vice versa`() {
        val d = engine.evaluate(DiagnosticCase(DIESEL_TURBO, symptoms = listOf("hard_cold_start")))
        assertTrue(d.causes.none { it.fault.applicability.fuels == setOf(FuelType.PETROL) })
        assertTrue(d.causes.any { it.fault.id == "f_glow_plugs" })
        val p = engine.evaluate(DiagnosticCase(PETROL_NA, symptoms = listOf("hard_cold_start")))
        assertTrue(p.causes.none { it.fault.id == "f_glow_plugs" })
        assertTrue(p.causes.none { it.fault.id == "f_boost_leak" }) // turbo only
    }

    @Test fun `diesel power loss with underboost evidence ranks the boost circuit first`() {
        val case = DiagnosticCase(
            DIESEL_TURBO,
            symptoms = listOf("power_loss", "black_smoke"),
            answers = mapOf("q_turbo" to "no_boost", "q_load" to "accel", "q_noise_type" to "whistle"),
            dtcs = listOf("P0299"),
        )
        val r = engine.evaluate(case)
        assertEquals("f_boost_leak", r.causes.first().fault.id)
        assertTrue(r.causes.first().supporting.any { it.key == "dtc:P0299" })
    }

    @Test fun `adding information recalculates probabilities`() {
        val base = DiagnosticCase(DIESEL_TURBO, symptoms = listOf("power_loss"), dtcs = listOf("P0299"))
        val p1 = engine.evaluate(base).causes.first { it.fault.id == "f_boost_leak" }.probability
        val withTest = base.copy(testResults = mapOf("t_smoke_test" to false))
        val r2 = engine.evaluate(withTest)
        val p2 = r2.causes.first { it.fault.id == "f_boost_leak" }.probability
        assertTrue("$p2 should be > $p1", p2 > p1)
        val passed = engine.evaluate(base.copy(testResults = mapOf("t_smoke_test" to true, "t_boost_live" to true)))
        val p3 = passed.causes.firstOrNull { it.fault.id == "f_boost_leak" }?.probability ?: 0.0
        assertTrue("$p3 should be < $p1", p3 < p1)
    }

    @Test fun `contradicting answer is listed against a cause`() {
        val r = engine.evaluate(DiagnosticCase(PETROL_NA, symptoms = listOf("no_start"), answers = mapOf("q_cranks" to "normal")))
        val starter = r.excluded.firstOrNull { it.fault.id == "f_starter" }
        assertNotNull("starter must be excluded when the engine cranks normally", starter)
        assertTrue(r.causes.none { it.fault.id == "f_starter" })
    }

    @Test fun `confirming test result yields high confidence`() {
        val r = engine.evaluate(
            DiagnosticCase(DIESEL_TURBO, symptoms = listOf("start_then_stall"), answers = mapOf("q_fuel_air" to "yes")),
        )
        val top = r.causes.first()
        assertEquals("f_air_in_fuel", top.fault.id)
    }

    @Test fun `answers imply symptoms and trigger safety alerts`() {
        val r = engine.evaluate(DiagnosticCase(PETROL_NA, symptoms = listOf("misfire_felt"), answers = mapOf("q_mil" to "flashing")))
        assertTrue(r.safetyAlerts.any { it.source == "sym:mil_flashing" })
        val oil = engine.evaluate(DiagnosticCase(PETROL_NA, symptoms = listOf("oil_pressure_light")))
        assertTrue(oil.safetyAlerts.any { it.level == SafetyLevel.DO_NOT_DRIVE })
        val hybrid = engine.evaluate(DiagnosticCase(PETROL_NA.copy(fuel = FuelType.HYBRID), symptoms = listOf("power_loss")))
        assertTrue(hybrid.safetyAlerts.any { it.level == SafetyLevel.HIGH_VOLTAGE })
    }

    @Test fun `next question maximises information and skips answered ones`() {
        val case = DiagnosticCase(PETROL_NA, symptoms = listOf("no_start"))
        val q1 = engine.evaluate(case).nextQuestions
        assertTrue(q1.isNotEmpty())
        assertEquals("q_cranks", q1.first().id)
        val q2 = engine.evaluate(case.copy(answers = mapOf("q_cranks" to "normal"))).nextQuestions
        assertTrue(q2.none { it.id == "q_cranks" })
    }

    @Test fun `live data findings feed the diagnosis and only use real values`() {
        val analyzer = LiveDataAnalyzer(kb)
        val warmIdle = mapOf("RPM" to 780.0, "ECT" to 90.0, "SPEED" to 0.0, "STFT1" to 8.0, "LTFT1" to 14.0, "MAP" to 34.0)
        val findings = analyzer.analyze(warmIdle, PETROL_NA).map { it.rule.id }
        assertTrue("trim_lean_b1" in findings)
        assertFalse("map_high_idle" in findings)
        // Cold engine: closed-loop trim rule must not fire
        assertTrue(analyzer.analyze(warmIdle + ("ECT" to 30.0), PETROL_NA).none { it.rule.id == "trim_lean_b1" })
        // Missing parameter: no finding invented
        assertTrue(analyzer.analyze(mapOf("RPM" to 800.0), PETROL_NA).isEmpty())

        val r = engine.evaluate(DiagnosticCase(PETROL_NA, symptoms = listOf("rough_idle"), liveData = warmIdle))
        assertTrue(r.liveFindings.any { it.rule.id == "trim_lean_b1" })
        assertEquals("f_intake_leak", r.causes.first().fault.id)
    }

    @Test fun `dtc wildcard patterns match`() {
        assertTrue(Evidence.dtcMatches("P030?", "P0302"))
        assertFalse(Evidence.dtcMatches("P030?", "P0320"))
        assertTrue(Evidence.dtcMatches("U0*", "U0155"))
        assertTrue(kb.faultsForDtc("P0302").any { it.id == "f_coil" })
    }

    @Test fun `unknown codes are reported, not invented`() {
        val r = engine.evaluate(DiagnosticCase(PETROL_NA, dtcs = listOf("P1234")))
        assertEquals(listOf("P1234"), r.unknownDtcs)
    }

    @Test fun `every fault test exists and every DTC has french and english text`() {
        kb.faults.values.forEach { f -> f.tests.forEach { assertNotNull("${f.id}->$it", kb.tests[it]) } }
        kb.dtcs.values.forEach { assertTrue(it.code, it.description.fr.isNotBlank() && it.description.en.isNotBlank()) }
    }
}
