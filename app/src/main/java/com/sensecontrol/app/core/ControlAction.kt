package com.sensecontrol.app.core

enum class ControlAction(
    val displayName: String,
    val description: String
) {
    NONE("Disabled", "Do nothing"),
    TAP_CURSOR("Tap at Cursor", "Click where the cursor points"),
    SCROLL_DOWN("Scroll Down", "Swipe up to read lower content"),
    SCROLL_UP("Scroll Up", "Swipe down to read upper content"),
    SCROLL_LEFT("Scroll Left", "Move to previous page"),
    SCROLL_RIGHT("Scroll Right", "Move to next page"),
    BACK("Go Back", "System back navigation"),
    HOME("Go Home", "Return to home screen"),
    RECENTS("Recent Apps", "Open app switcher"),
    NOTIFICATIONS("Notifications", "Pull down notification shade"),
    VOLUME_UP("Volume Up", "Increase media volume"),
    VOLUME_DOWN("Volume Down", "Decrease media volume"),
    SCREENSHOT("Screenshot", "Capture the current screen"),
    LOCK_SCREEN("Lock Screen", "Turn off and lock display"),
    TOGGLE_PAUSE("Pause / Resume", "Toggle gesture execution on or off")
}

sealed interface ParsedVoiceCommand {
    data class Action(val action: ControlAction, val rawText: String) : ParsedVoiceCommand
    data class SetPaused(val paused: Boolean, val rawText: String) : ParsedVoiceCommand
    data class OpenApp(val appQuery: String, val rawText: String) : ParsedVoiceCommand
    data class Unknown(val rawText: String) : ParsedVoiceCommand
}
