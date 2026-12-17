package com.autoexpert.wiring

import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WiringDataTest {
    private fun genericPack(): WiringPack {
        val f = listOf("../app/src/main/assets/wiring/generic_wiring.json", "app/src/main/assets/wiring/generic_wiring.json").map(::File).first { it.exists() }
        return WiringPackCodec.decode(f.readText())
    }

    @Test
    fun shippedGenericPackIsValidAndCarriesNoVehicleData() {
        val p = genericPack()
        val issues = WiringPackCodec.validate(p)
        assertTrue(issues.filter { it.error }.joinToString { it.message }, issues.none { it.error })
        // Nothing in the shipped pack may look like manufacturer data.
        assertTrue(p.components.all { it.provenance.status == DataStatus.GENERIC && it.scope.isUnrestricted })
        assertTrue(p.connectors.all { it.provenance.status == DataStatus.GENERIC && it.scope.isUnrestricted })
        assertTrue(p.pins.all { it.color == null && it.provenance.status == DataStatus.GENERIC })
        assertTrue(p.wires.all { it.color == null })
        assertTrue(p.gearboxes.all { it.connectorIds.isEmpty() && it.warning != null })
        // Every submenu of the tab has content.
        val menus = p.components.flatMap { it.menus }.toSet() + p.diagrams.flatMap { it.menus }
        listOf("engine", "sensors", "injectors", "maf", "turbo_egr", "ecu", "fuses", "abs", "cabin", "connectors").forEach {
            assertTrue("menu $it vide", it in menus)
        }
        // The MAF is not forced to a single pin count.
        val maf = p.components.first { "maf" in it.menus && it.typicalConnectors.size > 1 }
        assertTrue(maf.typicalConnectors.map { id -> p.connectors.first { it.id == id }.pinCount }.toSet().size > 1)
    }

    @Test
    fun everyComponentHasAnIllustration() {
        val dir = listOf("../app/src/main/assets/wiring/illustrations", "app/src/main/assets/wiring/illustrations").map(::File).first { it.isDirectory }
        val missing = genericPack().components.map { it.id }.filter { !File(dir, "$it.png").isFile }
        assertTrue("illustrations manquantes : $missing", missing.isEmpty())
    }

    @Test
    fun genericPackGivesNoVehicleSpecificMatch() {
        val lib = WiringLibrary(listOf(genericPack()))
        val golf = VehicleProfile(make = "Volkswagen", model = "Golf IV", year = 2001, engineCode = "ALH", displacementCc = 1896, powerKw = 66)
        assertFalse(lib.forVehicle(golf).hasVehicleData)
        val (specific, generic) = lib.connectorsForComponent(lib.components.values.first { "maf" in it.menus }.id, golf)
        assertTrue(specific.isEmpty())
        assertTrue(generic.isNotEmpty())
    }

    @Test
    fun projectionCoversAllTablesWithTraceability() {
        val p = genericPack()
        val rows = WiringProjection.project(p) + WiringProjection.reference()
        val expected = setOf("WiringDiagrams", "WireColors", "WireSections", "Connectors", "ConnectorPins", "PinFunctions", "ElectricalSpecifications",
            "Components", "ComponentReferences", "Gearboxes", "GearboxSensors", "ECUConnections", "Fuses", "Relays", "GroundPoints",
            "CircuitPaths", "VehicleImages", "TechnicalSources")
        assertEquals(expected, rows.keys)
        assertEquals(p.components.size, rows.getValue("Components").size)
        assertEquals(p.pins.size, rows.getValue("ConnectorPins").size)
        assertTrue(rows.getValue("Components").all { it.status == DataStatus.GENERIC && it.vehicleRef.isEmpty() })
        assertTrue(rows.getValue("GearboxSensors").isNotEmpty())
        assertTrue(rows.getValue("CircuitPaths").isNotEmpty())
        // Payloads decode back to the model.
        val c = WiringPackCodec.json.decodeFromString(Component.serializer(), rows.getValue("Components").first().payload)
        assertEquals(p.components.first().id, c.id)
    }

    @Test
    fun manualEntriesAreAlwaysUnverifiedAndTiedToAVehicle() {
        val conf = Provenance(DataStatus.CONFIRMED, "x", "2026-01-01", 5)
        val noVehicle = Connector("u1", Txt("Mon connecteur"), pinCount = 3, provenance = conf)
        assertTrue(WiringUserData.upsertConnector(WiringUserData.empty(), noVehicle, emptyList()).isFailure)

        val scoped = noVehicle.copy(scope = VehicleScope(makes = setOf("TestMake"), models = setOf("T1")))
        val badColor = listOf(ConnectorPin("u1", "1", PinRole.GROUND, Txt("Masse"), color = "ZZ"))
        assertTrue(WiringUserData.upsertConnector(WiringUserData.empty(), scoped, badColor).isFailure)

        val pins = listOf(ConnectorPin("u1", "1", PinRole.GROUND, Txt("Masse"), color = " bn ", provenance = conf))
        val base = WiringUserData.upsertSource(WiringUserData.empty(), TechnicalSource("x", "Documentation importée"))
        val pack = WiringUserData.upsertConnector(base, scoped, pins).getOrThrow()
        assertEquals(DataStatus.UNVERIFIED, pack.connectors.single().provenance.status)
        assertEquals(DataStatus.UNVERIFIED, pack.pins.single().provenance.status)
        assertEquals("BN", pack.pins.single().color)
        assertTrue(WiringPackCodec.validate(pack).filter { it.error }.joinToString { it.message }, WiringPackCodec.validate(pack).none { it.error })

        val img = VehicleImage("d1", "doc.pdf", "application/pdf", ImageKind.SCHEMATIC_DOCUMENT, provenance = conf)
        val withDoc = WiringUserData.addImage(pack, img)
        assertEquals(DataStatus.UNVERIFIED, withDoc.images.single().provenance.status)
        assertNotNull(WiringUserData.removeImage(withDoc, "d1").images.isEmpty().takeIf { it })
    }
}
