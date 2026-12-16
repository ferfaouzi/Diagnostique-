package com.autoexpert.wiring

import com.autoexpert.engine.FuelType
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses a test-only pack (fictitious vehicle "TestMake") – no real vehicle data is asserted here. */
class WiringLibraryTest {
    private val scope = VehicleScope(makes = setOf("TestMake"), models = setOf("T1"), yearFrom = 2000, yearTo = 2004, engineCodes = setOf("XYZ"), fuels = setOf(FuelType.DIESEL))
    private val confirmed = Provenance(DataStatus.CONFIRMED, "src1", "2026-12-01", 5)

    private val pack = WiringPack(
        packId = "test", version = 1, title = Txt("Test"),
        sources = listOf(TechnicalSource("src1", "Test manual")),
        components = listOf(
            Component("maf", Txt("Débitmètre"), ComponentCategory.ENGINE, setOf("maf")),
            Component("ecu", Txt("Calculateur"), ComponentCategory.ENGINE, setOf("ecu"), noResistanceMeasurement = true),
        ),
        references = listOf(ComponentReference("r1", "maf", "0 281 999 001", "Supplier", scope, "maf_c", confirmed)),
        connectors = listOf(
            Connector("maf_c", Txt("Connecteur débitmètre"), ConnectorKind.COMPONENT, "maf", "T5", 5, scope = scope, provenance = confirmed),
            Connector("inline", Txt("Connecteur intermédiaire"), ConnectorKind.INLINE, null, "T10", 10, scope = scope, provenance = confirmed),
            Connector("ecu_c", Txt("Connecteur ECU"), ConnectorKind.ECU, "ecu", "T80", 80, scope = scope, provenance = confirmed),
        ),
        pins = listOf(ConnectorPin("maf_c", "3", PinRole.GROUND, Txt("Masse"), "BN", 0.5, provenance = confirmed)),
        splices = listOf(Splice("sp1", "Épissure masse")),
        grounds = listOf(GroundPoint("g1", "Masse moteur")),
        wires = listOf(
            Wire("w1", Endpoint.pin("maf_c", "5"), Endpoint.pin("inline", "4"), "GN/YE", 0.35, "signal", provenance = confirmed),
            Wire("w2", Endpoint.pin("inline", "4"), Endpoint.pin("ecu_c", "12"), "GN/YE", 0.35, "signal", provenance = confirmed),
            Wire("w3", Endpoint.pin("maf_c", "3"), Endpoint(EndpointKind.SPLICE, "sp1"), "BN", 0.5, provenance = confirmed),
            Wire("w4", Endpoint(EndpointKind.SPLICE, "sp1"), Endpoint(EndpointKind.GROUND, "g1"), "BN", 1.0, provenance = confirmed),
            Wire("w5", Endpoint(EndpointKind.SPLICE, "sp1"), Endpoint.pin("ecu_c", "1"), "BN", 0.5, provenance = confirmed),
        ),
    )
    private val lib = WiringLibrary(listOf(pack))

    @Test fun `wire colours parse with stripes and aliases`() {
        val c = WireColors.parse("rd/bk")!!
        assertEquals("RD/BK", c.code)
        assertEquals("Rouge/Noir", c.name("fr"))
        assertEquals("BK", WireColors.parse("SW")!!.code)
        assertNull(WireColors.parse("XX"))
        assertNull(WireColors.parse(""))
    }

    @Test fun `vehicle scope matches only known exact attributes`() {
        val ok = VehicleProfile(make = "testmake", model = "T1", year = 2002, fuel = FuelType.DIESEL, engineCode = "XYZ")
        assertTrue(scope.matchesExactly(ok))
        assertFalse(scope.matchesExactly(ok.copy(year = 2006)))
        assertFalse("unknown engine code must not match", scope.matchesExactly(ok.copy(engineCode = "")))
        assertFalse(scope.matchesExactly(ok.copy(fuel = FuelType.PETROL)))
        assertTrue(lib.forVehicle(ok).hasVehicleData)
        assertFalse(lib.forVehicle(ok.copy(make = "Other")).hasVehicleData)
    }

    @Test fun `trace follows wire through inline connector and splice`() {
        val signal = lib.trace(Endpoint.pin("maf_c", "5"))
        assertEquals(listOf("w1", "w2"), signal.wires.map { it.id })
        assertEquals(listOf("PIN:inline:4"), signal.passedThrough.map { it.key })
        assertEquals(listOf("PIN:ecu_c:12"), signal.ends.map { it.key })

        val ground = lib.trace(Endpoint.pin("maf_c", "3"))
        assertEquals(setOf("w3", "w4", "w5"), ground.wires.map { it.id }.toSet())
        assertEquals(setOf("GROUND:g1:", "PIN:ecu_c:1"), ground.ends.map { it.key }.toSet())
    }

    @Test fun `valid test pack passes validation`() {
        val errors = WiringPackCodec.validate(pack).filter { it.error }
        assertTrue(errors.joinToString { it.message }, errors.isEmpty())
        val round = WiringPackCodec.decode(WiringPackCodec.encode(pack))
        assertEquals(pack, round)
    }

    @Test fun `confirmed data without source or vehicle is rejected`() {
        val bad = pack.copy(connectors = pack.connectors + Connector("x", Txt("X"), pinCount = 2, provenance = Provenance(DataStatus.CONFIRMED)))
        val msgs = WiringPackCodec.validate(bad).filter { it.error }.map { it.message }
        assertTrue(msgs.any { it.contains("sans source") })
        assertTrue(msgs.any { it.contains("sans date") })
        assertTrue(msgs.any { it.contains("sans véhicule précis") })
    }

    @Test fun `colour on a generic connector and unknown colour are rejected`() {
        val generic = Connector("g", Txt("Générique"), pinCount = 3)
        val bad = pack.copy(connectors = pack.connectors + generic, pins = pack.pins + ConnectorPin("g", "1", PinRole.GROUND, Txt("Masse"), "BK") + ConnectorPin("maf_c", "4", PinRole.SIGNAL_ANALOG, Txt("S"), "ZZ"))
        val msgs = WiringPackCodec.validate(bad).filter { it.error }.map { it.message }
        assertTrue(msgs.any { it.contains("véhicule précis") && it.contains("g#1") })
        assertTrue(msgs.any { it.contains("couleur inconnue") })
    }

    @Test fun `resistance is refused on protected components and ECU pins`() {
        assertTrue(MeasurementAssistant.advise(MeasurementMode.RESISTANCE, MeasurementTarget(noResistance = true)) is MeasurementAdvice.Refused)
        assertTrue(MeasurementAssistant.advise(MeasurementMode.CONTINUITY, MeasurementTarget(isEcuConnector = true)) is MeasurementAdvice.Refused)
        val g = MeasurementAssistant.advise(MeasurementMode.RESISTANCE, MeasurementTarget(role = PinRole.OTHER)) as MeasurementAdvice.Guide
        assertTrue(g.guide.preconditions.first().fr.contains("Contact coupé"))
        val v = MeasurementAssistant.advise(MeasurementMode.DC_VOLTAGE, MeasurementTarget(role = PinRole.SENSOR_REFERENCE)) as MeasurementAdvice.Guide
        assertFalse(v.guide.expectedDocumented)
        assertTrue(v.guide.expected.fr.contains("5 V"))
        for (mode in MeasurementMode.entries) MeasurementAssistant.advise(mode, MeasurementTarget(role = PinRole.SIGNAL_ANALOG, systemVoltage = 24))
    }

    @Test fun `search finds references, connector pins and vehicles`() {
        assertEquals("r1", WiringSearch.search(lib, "0281999001").first().id)
        assertTrue(WiringSearch.search(lib, "T5/3").any { it.kind == WiringSearch.Kind.PIN && it.id == "maf_c#3" })
        assertTrue(WiringSearch.search(lib, "débitmètre pin 3").any { it.id == "maf_c#3" })
        assertTrue(WiringSearch.search(lib, "testmake t1").any { it.kind == WiringSearch.Kind.CONNECTOR })
        assertEquals(listOf("r1"), WiringSearch.findReferencesInText(lib, "BOSCH 0 281 999 001 MADE IN").map { it.id })
    }
}
