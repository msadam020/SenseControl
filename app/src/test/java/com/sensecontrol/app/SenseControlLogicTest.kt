package com.sensecontrol.app

import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ParsedVoiceCommand
import com.sensecontrol.app.vision.DwellClickTracker
import com.sensecontrol.app.voice.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenseControlLogicTest {

    @Test
    fun voiceParser_handlesEnglishAndRomanUrduActions() {
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.SCROLL_DOWN, "scroll down"),
            VoiceCommandParser.parse("scroll down")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.SCROLL_DOWN, "neeche"),
            VoiceCommandParser.parse("neeche")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.SCROLL_UP, "Upar"),
            VoiceCommandParser.parse("Upar")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.BACK, "wapis"),
            VoiceCommandParser.parse("wapis")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.VOLUME_UP, "awaz barhao"),
            VoiceCommandParser.parse("awaz barhao")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.TAP_CURSOR, "dabao"),
            VoiceCommandParser.parse("dabao")
        )
        assertEquals(
            ParsedVoiceCommand.Action(ControlAction.SCREENSHOT, "take screenshot"),
            VoiceCommandParser.parse("take screenshot")
        )
    }

    @Test
    fun voiceParser_handlesPauseResumeAndOpenApp() {
        assertEquals(
            ParsedVoiceCommand.SetPaused(true, "ruko"),
            VoiceCommandParser.parse("ruko")
        )
        assertEquals(
            ParsedVoiceCommand.SetPaused(false, "resume"),
            VoiceCommandParser.parse("resume")
        )
        assertEquals(
            ParsedVoiceCommand.OpenApp("youtube", "open youtube"),
            VoiceCommandParser.parse("open youtube")
        )
        assertEquals(
            ParsedVoiceCommand.OpenApp("whatsapp", "whatsapp kholo"),
            VoiceCommandParser.parse("whatsapp kholo")
        )
    }

    @Test
    fun dwellTracker_triggersAfterHoldAndResetsOnMove() {
        val tracker = DwellClickTracker(radiusThreshold = 0.05f, cooldownMs = 1000L)
        val u1 = tracker.update(0.5f, 0.5f, nowMs = 1000L, delayMs = 1000, enabled = true)
        assertFalse(u1.triggered)
        assertEquals(0f, u1.progress, 0.01f)

        val u2 = tracker.update(0.51f, 0.5f, nowMs = 1500L, delayMs = 1000, enabled = true)
        assertFalse(u2.triggered)
        assertEquals(0.5f, u2.progress, 0.02f)

        // Move outside threshold resets dwell
        val u3 = tracker.update(0.75f, 0.5f, nowMs = 1800L, delayMs = 1000, enabled = true)
        assertFalse(u3.triggered)
        assertEquals(0f, u3.progress, 0.01f)

        // Hold for full delay triggers click
        val u4 = tracker.update(0.75f, 0.5f, nowMs = 2850L, delayMs = 1000, enabled = true)
        assertTrue(u4.triggered)
    }
}
