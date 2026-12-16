package com.autoexpert.db

import androidx.test.core.app.ApplicationProvider
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.VehicleProfile
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: KnowledgeRepository
    private val base: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/knowledge/base_pack.json") }.first { it.exists() }.readText()

    @Before fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = KnowledgeRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun `bundled pack is indexed into SQLite tables`() = runTest {
        repo.initialize { base }
        val k = db.knowledge()
        assertTrue(k.dtcCount() > 250)
        assertTrue(k.electricalCount() > 5)
        assertTrue(k.mechanicalCount() > 20)
        assertEquals("P0299", k.searchDtc("P0299").first().code)
        assertTrue(k.searchDtc("suralimentation").isNotEmpty())
        assertTrue(repo.knowledgeBase.value.faults.size > 50)
        assertTrue(db.vehicles().manufacturers().any { it.name == "Peugeot" })
    }

    @Test fun `invalid pack is refused and valid pack is installed then removed`() = runTest {
        repo.initialize { base }
        assertFalse(repo.importPack("{\"packId\":\"x\"}").ok)
        val ok = repo.importPack("""{"packId":"atelier","version":1,"title":{"fr":"Atelier"},"dtcs":[{"code":"P0A80","description":{"fr":"Batterie hybride à remplacer"}}]}""")
        assertTrue(ok.issues.joinToString { it.message }, ok.ok)
        assertNotNull(repo.knowledgeBase.value.dtcs["P0A80"])
        repo.deletePack("atelier")
        assertEquals(null, repo.knowledgeBase.value.dtcs["P0A80"])
        assertFalse(repo.importPack("""{"packId":"base-generic","version":9,"title":{"fr":"x"}}""").ok)
    }

    @Test fun `vehicles and history persist`() = runTest {
        val id = db.vehicles().upsert(VehicleProfile(make = "Dacia", model = "Logan", fuel = FuelType.DIESEL).toEntity(label = "Logan", createdAt = 1))
        val v = db.vehicles().get(id)!!
        assertEquals(FuelType.DIESEL, v.toProfile().fuel)
        val s = db.sessions().insertDiagnostic(DiagnosticSessionEntity(vehicleId = id, createdAt = 2, mileageKm = 100, caseJson = "{}", causesJson = "[]", provisional = true, origin = "MANUAL"))
        db.sessions().upsertRepair(RepairEntity(vehicleId = id, date = 3, mileageKm = 101, description = "x", partsJson = "[]", result = "OK", beforeSessionId = s, afterSessionId = null))
        assertEquals(1, db.sessions().allRepairs().size)
        val obd = db.sessions().insertObd(ObdSessionEntity(vehicleId = id, startedAt = 4, protocol = "CAN", adapter = "sim", simulated = true, dtcsJson = "[]"))
        db.sessions().insertSamples(listOf(ObdSampleEntity(sessionId = obd, key = "RPM", value = 800.0, t = 5)))
        assertEquals(1, db.sessions().samples(obd).size)
        db.vehicles().delete(v)
        assertTrue(db.sessions().allRepairs().isEmpty()) // cascade
    }
}
