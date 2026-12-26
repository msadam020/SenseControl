package com.sensecontrol.app

import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ParsedVoiceCommand
import com.sensecontrol.app.vision.DwellClickTracker
import com.sensecontrol.app.vision.IndexFingerScrollDetector
import com.sensecontrol.app.voice.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun indexScrollDetector_scrollsUpAndDownWithCooldown() {
        val detector = IndexFingerScrollDetector(threshold = 0.06f, cooldownMs = 350L)
        // Initial frame sets anchor
        assertNull(detector.update(0.50f, true, nowMs = 1000L))
        // Move finger UP (Y decreases toward top) -> SCROLL UP
        assertEquals(
            IndexFingerScrollDetector.ScrollDirection.UP,
            detector.update(0.35f, true, nowMs = 1100L)
        )
        // Within cooldown -> ignored
        assertNull(detector.update(0.10f, true, nowMs = 1200L))
        // After cooldown, move finger DOWN (Y increases toward bottom) -> SCROLL DOWN
        assertEquals(
            IndexFingerScrollDetector.ScrollDirection.DOWN,
            detector.update(0.70f, true, nowMs = 1550L)
        )
        // Inactive resets cleanly
        assertNull(detector.update(0.70f, false, nowMs = 1600L))
        assertNull(detector.update(0.20f, true, nowMs = 1950L))
    }
}
