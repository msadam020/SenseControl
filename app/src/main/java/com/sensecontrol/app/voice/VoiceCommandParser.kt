package com.sensecontrol.app.voice

import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ParsedVoiceCommand
import java.util.Locale

/**
 * Parses spoken commands in English, Roman Urdu, and common Urdu script phrases
 * into device control actions or app-launch requests.
 */
object VoiceCommandParser {

    private val openPrefixes = listOf(
        "open ", "launch ", "start app ", "kholo ", "khol do ", "chala do "
    )

    private val openSuffixes = listOf(
        " kholo", " khol do", " open karo", " chalao", " کھولو"
    )

    fun parse(rawInput: String): ParsedVoiceCommand {
        val text = rawInput.trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return ParsedVoiceCommand.Unknown(rawInput)

        // Pause / Resume always checked first for safety
        if (matchesAny(text, listOf("pause", "ruko", "rok do", "stop tracking", "ruk jao", "رکو"))) {
            return ParsedVoiceCommand.SetPaused(true, rawInput)
        }
        if (matchesAny(text, listOf("resume", "chalu", "start tracking", "continue", "dobara", "چلو"))) {
            return ParsedVoiceCommand.SetPaused(false, rawInput)
        }

        // Open app commands ("open youtube", "whatsapp kholo", "kholo chrome")
        for (prefix in openPrefixes) {
            if (text.startsWith(prefix)) {
                val app = text.removePrefix(prefix).trim()
                if (app.isNotBlank()) return ParsedVoiceCommand.OpenApp(app, rawInput)
            }
        }
        for (suffix in openSuffixes) {
            if (text.endsWith(suffix)) {
                val app = text.removeSuffix(suffix).trim()
                if (app.isNotBlank()) return ParsedVoiceCommand.OpenApp(app, rawInput)
            }
        }

        // Navigation & gestures
        return when {
            matchesAny(text, listOf("scroll down", "swipe up", "move down", "neeche", "niche", "نیچے")) ->
                ParsedVoiceCommand.Action(ControlAction.SCROLL_DOWN, rawInput)

            matchesAny(text, listOf("scroll up", "swipe down", "move up", "upar", "oopar", "اوپر")) ->
                ParsedVoiceCommand.Action(ControlAction.SCROLL_UP, rawInput)

            matchesAny(text, listOf("scroll left", "swipe right", "previous", "bayein", "بائیں")) ->
                ParsedVoiceCommand.Action(ControlAction.SCROLL_LEFT, rawInput)

            matchesAny(text, listOf("scroll right", "swipe left", "next", "dayein", "دائیں")) ->
                ParsedVoiceCommand.Action(ControlAction.SCROLL_RIGHT, rawInput)

            matchesAny(text, listOf("go back", "back", "peeche", "piche", "wapis", "waapis", "واپس")) ->
                ParsedVoiceCommand.Action(ControlAction.BACK, rawInput)

            matchesAny(text, listOf("go home", "home", "home screen", "ghar", "ہوم")) ->
                ParsedVoiceCommand.Action(ControlAction.HOME, rawInput)

            matchesAny(text, listOf("recent", "recents", "recent apps", "switcher")) ->
                ParsedVoiceCommand.Action(ControlAction.RECENTS, rawInput)

            matchesAny(text, listOf("notification", "notifications", "panel")) ->
                ParsedVoiceCommand.Action(ControlAction.NOTIFICATIONS, rawInput)

            matchesAny(text, listOf("screenshot", "screen shot", "capture screen", "take photo of screen")) ->
                ParsedVoiceCommand.Action(ControlAction.SCREENSHOT, rawInput)

            matchesAny(text, listOf("lock screen", "lock phone", "screen off", "lock")) ->
                ParsedVoiceCommand.Action(ControlAction.LOCK_SCREEN, rawInput)

            matchesAny(text, listOf("volume up", "louder", "increase volume", "awaz barhao", "awaaz barhao", "آواز بڑھاؤ")) ->
                ParsedVoiceCommand.Action(ControlAction.VOLUME_UP, rawInput)

            matchesAny(text, listOf("volume down", "quieter", "decrease volume", "awaz kam", "awaaz kam", "آواز کم")) ->
                ParsedVoiceCommand.Action(ControlAction.VOLUME_DOWN, rawInput)

            matchesAny(text, listOf("tap", "click", "press", "select", "enter", "daba", "dabao", "کلک")) ->
                ParsedVoiceCommand.Action(ControlAction.TAP_CURSOR, rawInput)

            else -> ParsedVoiceCommand.Unknown(rawInput)
        }
    }

    private fun matchesAny(text: String, phrases: List<String>): Boolean {
        return phrases.any { phrase ->
            text == phrase || text.contains(phrase)
        }
    }
}
