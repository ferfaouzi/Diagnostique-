package com.autoexpert.reports

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.DiagnosticEngine
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.VehicleProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** Runs on a device/emulator: Robolectric has no native PdfDocument. */
@RunWith(AndroidJUnit4::class)
class PdfReportWriterTest {
    @Test fun multiPagePdfIsProduced() {
        val kb = KnowledgeBase(emptyList())
        val vehicle = VehicleProfile(make = "Test", fuel = FuelType.DIESEL)
        val case = DiagnosticCase(vehicle, dtcs = (1..80).map { "P%04d".format(it) })
        val result = DiagnosticEngine(kb).evaluate(case)
        for (lang in listOf("fr", "ar")) {
            val doc = ReportBuilder(kb, lang).build(vehicle, "", case, result, emptyList(), "test", 0L)
            val out = ByteArrayOutputStream()
            PdfReportWriter.write(doc, out)
            val bytes = out.toByteArray()
            assertTrue(bytes.size > 1000)
            assertTrue(String(bytes, 0, 5) == "%PDF-")
        }
    }
}
