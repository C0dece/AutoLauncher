package com.autolauncher.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun `parses yandex navigation command`() {
        val cmd = VoiceCommandParser.parse("Поехали до Ленина 15 через яндекс")
        assertTrue(cmd is VoiceCommand.Navigate)
        cmd as VoiceCommand.Navigate
        assertEquals(NavApp.YANDEX, cmd.navApp)
        assertEquals("ленина 15", cmd.query)
    }

    @Test
    fun `parses 2gis navigation command`() {
        val cmd = VoiceCommandParser.parse("Маршрут до торгового центра через тугис")
        assertTrue(cmd is VoiceCommand.Navigate)
        cmd as VoiceCommand.Navigate
        assertEquals(NavApp.TWO_GIS, cmd.navApp)
        assertEquals("торгового центра", cmd.query)
    }

    @Test
    fun `parses google maps navigation command`() {
        val cmd = VoiceCommandParser.parse("Поехали на вокзал через гугл")
        assertTrue(cmd is VoiceCommand.Navigate)
        cmd as VoiceCommand.Navigate
        assertEquals(NavApp.GOOGLE, cmd.navApp)
        assertEquals("вокзал", cmd.query)
    }

    @Test
    fun `parses default navigation without explicit app`() {
        val cmd = VoiceCommandParser.parse("Поехали до аэропорта")
        assertTrue(cmd is VoiceCommand.Navigate)
        cmd as VoiceCommand.Navigate
        assertEquals(NavApp.DEFAULT, cmd.navApp)
        assertEquals("аэропорта", cmd.query)
    }

    @Test
    fun `parses call commands`() {
        val byName = VoiceCommandParser.parse("Позвони маме")
        assertTrue(byName is VoiceCommand.Call)
        assertEquals("маме", (byName as VoiceCommand.Call).target)

        val byNumber = VoiceCommandParser.parse("набери 89001234567")
        assertTrue(byNumber is VoiceCommand.Call)
        assertEquals("89001234567", (byNumber as VoiceCommand.Call).target)
    }

    @Test
    fun `parses media and volume commands`() {
        assertEquals(VoiceCommand.MediaNext, VoiceCommandParser.parse("следующий трек"))
        assertEquals(VoiceCommand.MediaPrev, VoiceCommandParser.parse("предыдущий трек"))
        assertEquals(VoiceCommand.VolumeUp, VoiceCommandParser.parse("сделай громче"))
        assertEquals(VoiceCommand.VolumeDown, VoiceCommandParser.parse("сделай тише"))
        assertEquals(VoiceCommand.MuteToggle, VoiceCommandParser.parse("выключи звук"))
        assertEquals(VoiceCommand.GoHome, VoiceCommandParser.parse("домой"))
    }
}
