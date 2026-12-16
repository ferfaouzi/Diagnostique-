package com.autoexpert.obd

import com.autoexpert.dtc.DtcStatus
import com.autoexpert.obd.elm.Elm327Client
import com.autoexpert.obd.elm.ElmError
import com.autoexpert.obd.elm.ObdProtocol
import com.autoexpert.obd.elm.ResponseParser
import com.autoexpert.obd.pid.PidRegistry
import com.autoexpert.obd.service.ObdService
import com.autoexpert.obd.sim.SimulatedElm327
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponseParserTest {

    @Test fun `parses CAN 11 bit single frames from two ECUs`() {
        val raw = "7E8 06 41 00 BE 3F A8 13 00\r7E9 06 41 00 98 18 80 11 00\r\r"
        val msgs = ResponseParser.parse(raw, ObdProtocol.ISO_15765_4_CAN_11_500)
        assertEquals(2, msgs.size)
        assertEquals("7E8", msgs[0].ecu)
        assertEquals(listOf(0x41, 0x00, 0xBE, 0x3F, 0xA8, 0x13), msgs[0].data.toList())
        assertEquals("7E9", msgs[1].ecu)
    }

    @Test fun `reassembles ISO-TP multi frame VIN`() {
        val raw = """
            7E8 10 14 49 02 01 57 56 57
            7E8 21 5A 5A 5A 31 4B 5A 38
            7E8 22 57 31 32 33 34 35 36
        """.trimIndent()
        val msgs = ResponseParser.parse(raw, ObdProtocol.ISO_15765_4_CAN_11_500)
        assertEquals(1, msgs.size)
        assertEquals(0x14, msgs[0].data.size)
        assertEquals("WVWZZZ1KZ8W123456", ObdService.decodeVin(msgs))
    }

    @Test fun `parses CAN 29 bit and K-line with checksum`() {
        val can29 = ResponseParser.parse("18 DA F1 10 03 41 0D 32 00 00 00 00", ObdProtocol.ISO_15765_4_CAN_29_500)
        assertEquals("10", can29.single().ecu)
        assertEquals(listOf(0x41, 0x0D, 0x32), can29.single().data.toList())
        val kline = ResponseParser.parse("48 6B 10 41 0C 0D 20 E5", ObdProtocol.ISO_9141_2)
        assertEquals("10", kline.single().ecu)
        assertEquals(listOf(0x41, 0x0C, 0x0D, 0x20), kline.single().data.toList())
    }

    @Test fun `ignores searching noise and detects errors`() {
        assertTrue(ResponseParser.dataLines("SEARCHING...\r7E8 03 41 0D 00\r").size == 1)
        assertEquals(ElmError.NO_DATA, ElmError.detect("SEARCHING...\rNO DATA"))
        assertEquals(ElmError.UNABLE_TO_CONNECT, ElmError.detect("UNABLE TO CONNECT"))
        assertEquals(ElmError.BUS_INIT_ERROR, ElmError.detect("BUS INIT: ...ERROR"))
        assertEquals(ElmError.UNKNOWN_COMMAND, ElmError.detect("?"))
        assertNull(ElmError.detect("41 0D 00"))
    }

    @Test fun `falls back when adapter ignores headers`() {
        val raw = "014\r0: 49 02 01 57 56 57\r1: 5A 5A 5A 31 4B 5A 38\r2: 57 31 32 33 34 35 36"
        val msgs = ResponseParser.parse(raw, ObdProtocol.ISO_15765_4_CAN_11_500)
        assertEquals("WVWZZZ1KZ8W123456", ObdService.decodeVin(msgs))
    }
}

class PidRegistryTest {
    private fun v(pid: Int, vararg bytes: Int) = PidRegistry.get(pid)!!.decode(bytes)

    @Test fun `applies SAE J1979 scaling`() {
        assertEquals(1726.0, v(0x0C, 0x1A, 0xF8)[0].value, 0.01)   // (256*26+248)/4
        assertEquals(50.0, v(0x05, 90)[0].value, 0.0)
        assertEquals(-100.0, v(0x06, 0)[0].value, 0.01)
        assertEquals(0.0, v(0x06, 128)[0].value, 0.01)
        assertEquals(99.22, v(0x07, 255)[0].value, 0.01)
        assertEquals(12.34, v(0x10, 0x04, 0xD2)[0].value, 0.001)
        assertEquals(100.0, v(0x11, 255)[0].value, 0.01)
        assertEquals(14.2, v(0x42, 0x37, 0x78)[0].value, 0.001)
        assertEquals(35000.0, v(0x23, 0x0D, 0xAC)[0].value, 0.1)
        val o2 = v(0x14, 0x5A, 0xFF)
        assertEquals(1, o2.size) // trim 0xFF = unused, not reported
        assertEquals(0.45, o2[0].value, 0.001)
    }

    @Test fun `boost PID only reports supported channels`() {
        val r = v(0x70, 0x02, 0, 0, 0x0F, 0xA0, 0, 0, 0, 0, 0)
        assertEquals(listOf("BOOST_ACT"), r.map { it.channel.key })
        assertEquals(125.0, r[0].value, 0.001)
    }

    @Test fun `decodes readiness monitors`() {
        val m = ObdService.decodeMonitors("7E8", 0x83, 0x07, 0x65, 0x21)
        assertTrue(m.milOn)
        assertEquals(3, m.dtcCount)
        assertFalse(m.compressionIgnition)
        val cat = m.monitors.first { it.id == "CATALYST" }
        assertTrue(cat.available); assertFalse(cat.complete)
        val evap = m.monitors.first { it.id == "EVAP" }
        assertTrue(evap.available); assertTrue(evap.complete)
        val diesel = ObdService.decodeMonitors("7E8", 0x00, 0x0F, 0xC8, 0x40)
        assertTrue(diesel.compressionIgnition)
        assertTrue(diesel.monitors.any { it.id == "PM_FILTER" && it.available && !it.complete })
    }
}

class ObdServiceSimulatorTest {

    private suspend fun connect(sim: SimulatedElm327): Pair<Elm327Client, ObdService> {
        sim.open()
        val elm = Elm327Client(sim)
        val info = elm.initialize()
        assertTrue(info.vehicleResponded)
        assertEquals(sim.vehicleProtocol, info.protocol)
        assertEquals("1.5", info.elmVersion)
        return elm to ObdService(elm)
    }

    @Test fun `full session on CAN`() = runTest {
        val sim = SimulatedElm327(ObdProtocol.ISO_15765_4_CAN_11_500)
        sim.state.stored += listOf("P0301", "P0171", "P0420", "U0100")
        sim.state.pending += "P0302"
        sim.state.freezeFrameDtc = "P0301"
        val (elm, obd) = connect(sim)

        val supported = obd.supportedPids()
        assertTrue(0x0C in supported["7E8"]!!)
        assertTrue(0x42 in supported["7E8"]!!)
        assertFalse(0x23 in supported["7E8"]!!)

        val rpm = obd.readPid(0x0C).single()
        assertEquals(820.0, rpm.values.single().value, 0.5)
        assertTrue(obd.readPid(0x23).isEmpty()) // unsupported -> nothing, never a fake value

        val stored = obd.readDtcs(DtcStatus.STORED)
        assertEquals(listOf("P0301", "P0171", "P0420", "U0100"), stored.map { it.code.code })
        assertEquals(listOf("P0302"), obd.readDtcs(DtcStatus.PENDING).map { it.code.code })
        assertTrue(obd.readDtcs(DtcStatus.PERMANENT).isEmpty())

        val ff = obd.readFreezeFrame().single()
        assertEquals("P0301", ff.triggerDtc!!.code)
        assertTrue(ff.values.any { it.channel.key == "RPM" })

        assertEquals("VF1SIMULATION0001", obd.readVehicleInfo().vin)
        assertEquals(14.1, elm.readAdapterVoltage()!!, 0.01)
        assertTrue(obd.readMonitorStatus().single().milOn)

        assertTrue(obd.clearDtcs())
        assertTrue(obd.readDtcs(DtcStatus.STORED).isEmpty())
    }

    @Test fun `full session on ISO 9141-2 K-line`() = runTest {
        val sim = SimulatedElm327(ObdProtocol.ISO_9141_2)
        sim.state.stored += listOf("P0101", "P0401", "P0234", "P2002") // 4 codes -> 2 K-line messages
        val (_, obd) = connect(sim)
        assertEquals(listOf("P0101", "P0401", "P0234", "P2002"), obd.readDtcs(DtcStatus.STORED).map { it.code.code })
        assertEquals("VF1SIMULATION0001", obd.readVehicleInfo().vin)
        assertEquals("10", obd.primaryEcu())
    }

    @Test fun `detects CAN 29 bit and diesel rail pressure`() = runTest {
        val sim = SimulatedElm327(ObdProtocol.ISO_15765_4_CAN_29_500)
        sim.state.diesel = true
        sim.state.railPressureKpa = 32000
        val (_, obd) = connect(sim)
        assertEquals(32000.0, obd.readPid(0x23).single().values.single().value, 10.0)
        assertTrue(obd.readMonitorStatus().single().compressionIgnition)
    }

    @Test fun `reports unreachable vehicle honestly`() = runTest {
        val sim = SimulatedElm327()
        sim.state.connected = false
        sim.open()
        val info = Elm327Client(sim).initialize()
        assertFalse(info.vehicleResponded)
        assertEquals(ElmError.UNABLE_TO_CONNECT, info.probeError)
    }
}
