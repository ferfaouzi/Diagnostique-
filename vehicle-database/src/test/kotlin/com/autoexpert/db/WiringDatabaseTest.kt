package com.autoexpert.db

import androidx.test.core.app.ApplicationProvider
import com.autoexpert.db.wiring.WiringDatabase
import com.autoexpert.db.wiring.WiringRepository
import com.autoexpert.engine.Txt
import com.autoexpert.wiring.Connector
import com.autoexpert.wiring.ConnectorPin
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.PinRole
import com.autoexpert.wiring.VehicleScope
import com.autoexpert.wiring.WiringPackCodec
import com.autoexpert.wiring.WiringUserData
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WiringDatabaseTest {
    private lateinit var db: WiringDatabase
    private lateinit var repo: WiringRepository
    private val generic: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/wiring/generic_wiring.json") }.first { it.exists() }.readText()

    @Before fun setUp() {
        db = WiringDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repo = WiringRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun `generic pack fills the wiring tables without touching anything else`() = runTest {
        repo.initialize { generic }
        val counts = repo.tableCounts()
        assertEquals(18, counts.size)
        listOf("Components", "Connectors", "ConnectorPins", "WiringDiagrams", "Gearboxes", "GearboxSensors", "WireColors", "WireSections", "PinFunctions", "CircuitPaths")
            .forEach { assertTrue("$it vide", counts.getValue(it) > 0) }
        assertTrue(repo.library.value.components.isNotEmpty())
        // Second start: nothing is duplicated.
        repo.initialize { generic }
        assertEquals(counts, repo.tableCounts())
    }

    @Test fun `invalid or reserved packs are refused and manual sheets stay unverified`() = runTest {
        repo.initialize { generic }
        val reserved = WiringPackCodec.encode(WiringPackCodec.decode(generic).copy(version = 99))
        assertTrue(repo.importPack(reserved).issues.any { it.error })
        assertTrue(repo.importPack("{ pas du json").issues.any { it.error })

        val c = Connector("my_c", Txt("Connecteur relevé"), pinCount = 2, scope = VehicleScope(makes = setOf("TestMake"), models = setOf("T1")))
        val pins = listOf(ConnectorPin("my_c", "1", PinRole.GROUND, Txt("Masse"), color = "BN"))
        val issues = repo.updateUserPack { WiringUserData.upsertConnector(it, c, pins).getOrThrow() }
        assertFalse(issues.any { it.error })
        assertEquals(DataStatus.UNVERIFIED, repo.library.value.connectors.getValue("my_c").provenance.status)
        assertEquals(1, repo.tableCounts().getValue("ConnectorPins") - WiringPackCodec.decode(generic).pins.size)
        repo.removePack(WiringPackCodec.GENERIC_PACK_ID) // built-in: ignored
        assertTrue(repo.library.value.components.isNotEmpty())
    }
}
