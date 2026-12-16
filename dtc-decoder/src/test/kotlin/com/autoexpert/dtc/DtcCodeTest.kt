package com.autoexpert.dtc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcCodeTest {

    @Test fun `decodes raw bytes per SAE J1979`() {
        // 0x0133 -> P0133, 0x4123 -> C0123, 0x8456 -> B0456, 0xC100 -> U0100
        assertEquals("P0133", DtcCode.fromBytes(0x01, 0x33)!!.code)
        assertEquals("C0123", DtcCode.fromBytes(0x41, 0x23)!!.code)
        assertEquals("B0456", DtcCode.fromBytes(0x84, 0x56)!!.code)
        assertEquals("U0100", DtcCode.fromBytes(0xC1, 0x00)!!.code)
        assertEquals("P2463", DtcCode.fromBytes(0x24, 0x63)!!.code)
        assertEquals("P1A2F", DtcCode.fromBytes(0x1A, 0x2F)!!.code)
        assertNull(DtcCode.fromBytes(0, 0))
    }

    @Test fun `round trips bytes`() {
        for (c in listOf("P0301", "P242F", "U3000", "C0035", "B1234", "P3400")) {
            val b = DtcCode.parse(c).toBytes()
            assertEquals(c, DtcCode.fromBytes(b[0].toInt(), b[1].toInt())!!.code)
        }
    }

    @Test fun `parses tolerant input and rejects garbage`() {
        assertEquals("P0301", DtcCode.parse(" p 0301 ").code)
        assertNull(DtcCode.parseOrNull("P4301"))
        assertNull(DtcCode.parseOrNull("X0301"))
        assertNull(DtcCode.parseOrNull("P030"))
    }

    @Test fun `classifies scope and subsystem`() {
        assertEquals(DtcScope.GENERIC, DtcCode.parse("P0420").scope)
        assertEquals(DtcScope.GENERIC, DtcCode.parse("P2002").scope)
        assertEquals(DtcScope.MANUFACTURER, DtcCode.parse("P1101").scope)
        assertEquals(DtcScope.MANUFACTURER, DtcCode.parse("P3000").scope)
        assertEquals(DtcScope.GENERIC, DtcCode.parse("P3400").scope)
        assertEquals(DtcScope.MANUFACTURER, DtcCode.parse("B1001").scope)
        assertEquals(DtcScope.GENERIC, DtcCode.parse("U0100").scope)
        assertEquals(PowertrainSubsystem.IGNITION_MISFIRE, DtcCode.parse("P0302").powertrainSubsystem)
        assertEquals(PowertrainSubsystem.TRANSMISSION, DtcCode.parse("P0700").powertrainSubsystem)
        assertNull(DtcCode.parse("U0100").powertrainSubsystem)
    }

    @Test fun `extracts codes from OCR text`() {
        val found = DtcCode.findAll("Codes: P0301  PO171\nU0100 random P99999 text p0420")
        assertEquals(listOf("P0301", "P0171", "U0100", "P0420"), found.map { it.code })
    }
}

class VinDecoderTest {
    @Test fun `validates check digit of a known sample VIN`() {
        // Classic check-digit example from the US standard (49 CFR 565)
        assertTrue(VinDecoder.checkDigitValid("1M8GDM9AXKP042788"))
        assertFalse(VinDecoder.checkDigitValid("1M8GDM9A1KP042788"))
    }

    @Test fun `decodes manufacturer and flags invalid VIN`() {
        val r = VinDecoder.decode("wvwzzz1kz8w123456")
        assertTrue(r.valid)
        assertEquals("Volkswagen", r.manufacturer)
        assertEquals("Europe", r.region)
        assertEquals(listOf(2008), r.modelYearCandidates)
        assertEquals(listOf(1980, 2010), VinDecoder.modelYearCandidates('A', currentYear = 2026))
        val bad = VinDecoder.decode("VF1ABC")
        assertFalse(bad.valid)
        assertNotNull(bad.errors.firstOrNull())
        assertTrue(VinDecoder.decode("VF1OOOOOOOOOOOOOO").errors.contains("forbidden_letters_IOQ"))
    }
}
