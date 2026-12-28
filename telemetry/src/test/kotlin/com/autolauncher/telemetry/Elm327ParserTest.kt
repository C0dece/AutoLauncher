package com.autolauncher.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Elm327ParserTest {

    @Test
    fun parseRpm_validResponse() {
        assertEquals(800, Elm327Parser.parseRpm("41 0C 0C 80\r>"))
        assertEquals(3000, Elm327Parser.parseRpm("41 0C 2E E0 >"))
    }

    @Test
    fun parseRpm_noDataOrErrorReturnsNull() {
        assertNull(Elm327Parser.parseRpm("NO DATA\r>"))
        assertNull(Elm327Parser.parseRpm("UNABLE TO CONNECT"))
        assertNull(Elm327Parser.parseRpm("ERROR"))
    }

    @Test
    fun parseCoolantTempC_validResponse() {
        // 0x82 = 130 -> 130 - 40 = 90 C
        assertEquals(90, Elm327Parser.parseCoolantTempC("41 05 82\r>"))
        // 0x28 = 40 -> 0 C
        assertEquals(0, Elm327Parser.parseCoolantTempC("41 05 28>"))
    }

    @Test
    fun parseSpeedKmh_validResponse() {
        // 0x3C = 60 km/h
        assertEquals(60, Elm327Parser.parseSpeedKmh("41 0D 3C\r>"))
    }

    @Test
    fun parseVoltageV_validResponse() {
        assertEquals(14.1f, Elm327Parser.parseVoltageV("14.1V\r>"))
        assertEquals(12.64f, Elm327Parser.parseVoltageV("12.64V>"))
        assertNull(Elm327Parser.parseVoltageV("?"))
    }

    @Test
    fun parseMafAndFuelRate_hr15deEstimate() {
        // 0x01 0xF4 = 500 -> 5.00 g/s
        val maf = Elm327Parser.parseMafGps("41 10 01 F4\r>")
        assertNotNull(maf)
        assertEquals(5.0f, maf!!, 0.01f)

        val lph = Elm327Parser.estimateFuelRateLph(maf)
        assertNotNull(lph)
        assertEquals(1.64f, lph!!, 0.05f)
    }

    @Test
    fun parseThrottlePercent_validResponse() {
        // 0xFF -> 100%
        assertEquals(100f, Elm327Parser.parseThrottlePercent("41 11 FF>")!!, 0.1f)
    }
}
