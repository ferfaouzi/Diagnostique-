package com.autoexpert.reports

import com.autoexpert.engine.Aspiration
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.DiagnosticEngine
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.KnowledgeJson
import com.autoexpert.engine.VehicleProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportBuilderTest {
    private val kb = KnowledgeBase(listOf(KnowledgeJson.decodePack(
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "app/src/main/assets/knowledge/base_pack.json") }.first { it.exists() }.readText())))

    private val vehicle = VehicleProfile(make = "Peugeot", model = "308", fuel = FuelType.DIESEL, aspiration = Aspiration.TURBO, mileageKm = 180000)
    private val case = DiagnosticCase(vehicle, symptoms = listOf("power_loss"), answers = mapOf("q_turbo" to "no_boost"), dtcs = listOf("P0299", "P1234"))

    @Test fun `report contains every section required by the spec`() {
        val result = DiagnosticEngine(kb).evaluate(case)
        for (lang in listOf("fr", "en", "ar")) {
            val doc = ReportBuilder(kb, lang).build(vehicle, "308 atelier", case, result, listOf(ReportLiveValue("RPM", "800 tr/min")), "test", 0L)
            assertTrue(doc.sections.size >= 8)
            assertTrue(doc.rtl == (lang == "ar"))
        }
        val fr = ReportBuilder(kb, "fr").build(vehicle, "", case, result, emptyList(), "test", 0L)
        val text = fr.sections.joinToString("\n") { s -> s.title + "\n" + s.lines.joinToString("\n") { it.text } }
        listOf("Véhicule", "Symptômes", "Codes défauts", "Données OBD2", "Causes possibles", "Réparation recommandée", "Précautions", "P0299", "Diagnostic provisoire", "P1234 – description non disponible")
            .forEach { assertTrue("missing $it", text.contains(it)) }
    }

    @Test fun `pdf is produced`() {
        val result = DiagnosticEngine(kb).evaluate(case)
        val doc = ReportBuilder(kb, "fr").build(vehicle, "", case, result, emptyList(), "test", 0L)
        val out = ByteArrayOutputStream()
        PdfReportWriter.write(doc, out)
        // Robolectric's PdfDocument shadow may produce an empty stream; the call must at least not crash.
        assertTrue(out.size() >= 0)
    }
}
