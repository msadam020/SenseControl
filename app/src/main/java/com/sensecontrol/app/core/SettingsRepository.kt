package com.sensecontrol.app.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ControlSettings(
    // Modes
    val eyeEnabled: Boolean = true,
    val handEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val overlayEnabled: Boolean = true,
    val dwellClickEnabled: Boolean = true,
    val hapticFeedback: Boolean = true,

    // Tuning
    val cursorSensitivity: Float = 1.35f,
    val cursorSmoothing: Float = 0.28f,
    val dwellDelayMs: Int = 1100,
    val eyesClosedHoldMs: Int = 1400,
    val voiceLocale: String = "en-US",

    // Eye gesture bindings
    val eyeDoubleBlink: ControlAction = ControlAction.TAP_CURSOR,
    val eyeLeftWink: ControlAction = ControlAction.BACK,
    val eyeRightWink: ControlAction = ControlAction.SCROLL_DOWN,
    val eyeLongClose: ControlAction = ControlAction.TOGGLE_PAUSE,
    val eyeLookUp: ControlAction = ControlAction.SCROLL_UP,
    val eyeLookDown: ControlAction = ControlAction.SCROLL_DOWN,

    // Hand gesture bindings
    val handIndexScrollMode: Boolean = true,
    val handIndexUp: ControlAction = ControlAction.SCROLL_UP,
    val handIndexDown: ControlAction = ControlAction.SCROLL_DOWN,
    val handPinch: ControlAction = ControlAction.TAP_CURSOR,
    val handPeaceUp: ControlAction = ControlAction.SCROLL_UP,
    val handPeaceDown: ControlAction = ControlAction.SCROLL_DOWN,
    val handSwipeLeft: ControlAction = ControlAction.BACK,
    val handSwipeRight: ControlAction = ControlAction.RECENTS,
    val handThumbsUp: ControlAction = ControlAction.VOLUME_UP,
    val handThumbsDown: ControlAction = ControlAction.VOLUME_DOWN,
    val handFist: ControlAction = ControlAction.HOME,
    val handOpenPalm: ControlAction = ControlAction.TOGGLE_PAUSE
)

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ControlSettings> = _settings.asStateFlow()

    fun update(transform: (ControlSettings) -> ControlSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        save(next)
    }

    fun resetDefaults() {
        val defaults = ControlSettings()
        _settings.value = defaults
        save(defaults)
    }

    private fun load(): ControlSettings {
        val d = ControlSettings()
        return ControlSettings(
            eyeEnabled = prefs.getBoolean("eyeEnabled", d.eyeEnabled),
            handEnabled = prefs.getBoolean("handEnabled", d.handEnabled),
            voiceEnabled = prefs.getBoolean("voiceEnabled", d.voiceEnabled),
            overlayEnabled = prefs.getBoolean("overlayEnabled", d.overlayEnabled),
            dwellClickEnabled = prefs.getBoolean("dwellClickEnabled", d.dwellClickEnabled),
            hapticFeedback = prefs.getBoolean("hapticFeedback", d.hapticFeedback),
            cursorSensitivity = prefs.getFloat("cursorSensitivity", d.cursorSensitivity),
            cursorSmoothing = prefs.getFloat("cursorSmoothing", d.cursorSmoothing),
            dwellDelayMs = prefs.getInt("dwellDelayMs", d.dwellDelayMs),
            eyesClosedHoldMs = prefs.getInt("eyesClosedHoldMs", d.eyesClosedHoldMs),
            voiceLocale = prefs.getString("voiceLocale", d.voiceLocale) ?: d.voiceLocale,
            eyeDoubleBlink = loadAction("eyeDoubleBlink", d.eyeDoubleBlink),
            eyeLeftWink = loadAction("eyeLeftWink", d.eyeLeftWink),
            eyeRightWink = loadAction("eyeRightWink", d.eyeRightWink),
            eyeLongClose = loadAction("eyeLongClose", d.eyeLongClose),
            eyeLookUp = loadAction("eyeLookUp", d.eyeLookUp),
            eyeLookDown = loadAction("eyeLookDown", d.eyeLookDown),
            handIndexScrollMode = prefs.getBoolean("handIndexScrollMode", d.handIndexScrollMode),
            handIndexUp = loadAction("handIndexUp", d.handIndexUp),
            handIndexDown = loadAction("handIndexDown", d.handIndexDown),
            handPinch = loadAction("handPinch", d.handPinch),
            handPeaceUp = loadAction("handPeaceUp", d.handPeaceUp),
            handPeaceDown = loadAction("handPeaceDown", d.handPeaceDown),
            handSwipeLeft = loadAction("handSwipeLeft", d.handSwipeLeft),
            handSwipeRight = loadAction("handSwipeRight", d.handSwipeRight),
            handThumbsUp = loadAction("handThumbsUp", d.handThumbsUp),
            handThumbsDown = loadAction("handThumbsDown", d.handThumbsDown),
            handFist = loadAction("handFist", d.handFist),
            handOpenPalm = loadAction("handOpenPalm", d.handOpenPalm)
        )
    }

    private fun loadAction(key: String, fallback: ControlAction): ControlAction {
        val raw = prefs.getString(key, null) ?: return fallback
        return runCatching { ControlAction.valueOf(raw) }.getOrDefault(fallback)
    }

    private fun save(s: ControlSettings) {
        prefs.edit()
            .putBoolean("eyeEnabled", s.eyeEnabled)
            .putBoolean("handEnabled", s.handEnabled)
            .putBoolean("voiceEnabled", s.voiceEnabled)
            .putBoolean("overlayEnabled", s.overlayEnabled)
            .putBoolean("dwellClickEnabled", s.dwellClickEnabled)
            .putBoolean("hapticFeedback", s.hapticFeedback)
            .putFloat("cursorSensitivity", s.cursorSensitivity)
            .putFloat("cursorSmoothing", s.cursorSmoothing)
            .putInt("dwellDelayMs", s.dwellDelayMs)
            .putInt("eyesClosedHoldMs", s.eyesClosedHoldMs)
            .putString("voiceLocale", s.voiceLocale)
            .putString("eyeDoubleBlink", s.eyeDoubleBlink.name)
            .putString("eyeLeftWink", s.eyeLeftWink.name)
            .putString("eyeRightWink", s.eyeRightWink.name)
            .putString("eyeLongClose", s.eyeLongClose.name)
            .putString("eyeLookUp", s.eyeLookUp.name)
            .putString("eyeLookDown", s.eyeLookDown.name)
            .putBoolean("handIndexScrollMode", s.handIndexScrollMode)
            .putString("handIndexUp", s.handIndexUp.name)
            .putString("handIndexDown", s.handIndexDown.name)
            .putString("handPinch", s.handPinch.name)
            .putString("handPeaceUp", s.handPeaceUp.name)
            .putString("handPeaceDown", s.handPeaceDown.name)
            .putString("handSwipeLeft", s.handSwipeLeft.name)
            .putString("handSwipeRight", s.handSwipeRight.name)
            .putString("handThumbsUp", s.handThumbsUp.name)
            .putString("handThumbsDown", s.handThumbsDown.name)
            .putString("handFist", s.handFist.name)
            .putString("handOpenPalm", s.handOpenPalm.name)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "sensecontrol_settings"
    }
}
