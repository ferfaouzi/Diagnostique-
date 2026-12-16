package com.autoexpert.io

import com.autoexpert.engine.DiagnosticCase
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.KnowledgeBase
import com.autoexpert.engine.KnowledgeJson
import com.autoexpert.engine.VehicleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImportExportTest {

    private val baseText: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/knowledge/base_pack.json") }.first { it.exists() }.readText()

    @Test fun `bundled base pack validates without errors`() {
        val r = PackValidator.parse(baseText)
        assertTrue(r.issues.filter { it.severity == PackIssue.Level.ERROR }.joinToString("\n") { it.message }, r.ok)
    }

    @Test fun `extension pack can reference the base pack`() {
        val base = KnowledgeBase(listOf(KnowledgeJson.decodePack(baseText)))
        val ext = """
        {"packId":"garage-notes","version":1,"title":{"fr":"Notes atelier"},
         "faults":[{"id":"f_custom_hose","name":{"fr":"Durite fendue (cas atelier)"},"description":{"fr":"Cas vu à l'atelier"},
           "system":"diesel.intake","evidence":[{"evidence":"sym:power_loss","strength":"MODERATE_FOR"},{"evidence":"dtc:P0299","strength":"STRONG_FOR"}],
           "tests":["t_smoke_test"]}],
         "dtcs":[{"code":"P1234","description":{"fr":"Code constructeur exemple"},"scope":"MANUFACTURER","makes":["Exemple"]}]}
        """.trimIndent()
        val r = PackValidator.parse(ext, base)
        assertTrue(r.issues.joinToString { it.message }, r.ok)
    }

    @Test fun `broken references are rejected`() {
        val bad = """{"packId":"bad pack","version":0,"title":{"fr":""},
          "faults":[{"id":"x","name":{"fr":"X"},"description":{"fr":""},"system":"nowhere","evidence":[{"evidence":"sym:unknown","strength":"WEAK_FOR"}],"tests":["t_missing"]}],
          "dtcs":[{"code":"Z9999","description":{"fr":"?"}}]}"""
        val r = PackValidator.parse(bad)
        assertFalse(r.ok)
        val msgs = r.issues.joinToString("\n") { it.message }
        listOf("packId", "version", "titre", "symptôme inconnu", "test inconnu", "code invalide").forEach { assertTrue("missing '$it' in\n$msgs", msgs.contains(it)) }
        assertFalse(PackValidator.parse("{not json").ok)
    }

    @Test fun `backup round trips`() {
        val b = Backup(
            exportedAt = 1L, appVersion = "test",
            vehicles = listOf(BackupVehicle(1, "Clio", VehicleProfile(make = "Renault", fuel = FuelType.PETROL), 1L)),
            diagnostics = listOf(BackupDiagnosticSession(1, 1, 2L, 120000, DiagnosticCase(symptoms = listOf("no_start"), dtcs = listOf("P0335")),
                listOf(BackupCause("f_ckp", "Capteur PMH", 0.6, "MEDIUM")), provisional = true)),
            obdSessions = listOf(BackupObdSession(1, 1, 3L, "ISO 15765-4", "Wi-Fi", false, listOf("P0335"), listOf(BackupSample("RPM", 800.0, 3L)))),
            repairs = listOf(BackupRepair(1, 1, 4L, 120100, "Remplacement capteur PMH", listOf("ckp_sensor"), "OK", 1, null)),
        )
        val back = BackupCodec.decode(BackupCodec.encode(b))
        assertEquals(b, back)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `foreign files are refused as backups`() {
        BackupCodec.decode("""{"format":"other","exportedAt":1,"appVersion":"x"}""")
    }
}
