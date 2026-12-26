package com.sensecontrol.app.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class InputSource(val label: String) {
    NONE("Idle"),
    EYE("Eye"),
    HAND("Hand"),
    VOICE("Voice")
}

data class ControlEvent(
    val timestamp: String,
    val source: InputSource,
    val message: String
)

data class RuntimeStatus(
    val isServiceRunning: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val isPaused: Boolean = false,
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val dwellProgress: Float = 0f,
    val activeSource: InputSource = InputSource.NONE,
    val eyeFaceDetected: Boolean = false,
    val handDetected: Boolean = false,
    val isVoiceListening: Boolean = false,
    val cameraFps: Int = 0,
    val lastEyeGesture: String = "—",
    val lastHandGesture: String = "—",
    val lastVoiceCommand: String = "—",
    val lastAction: String = "—",
    val errorMessage: String? = null,
    val events: List<ControlEvent> = emptyList()
)

object ControlHub {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _status = MutableStateFlow(RuntimeStatus())
    val status: StateFlow<RuntimeStatus> = _status.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _status.update {
            it.copy(
                isServiceRunning = running,
                errorMessage = if (running) null else it.errorMessage,
                eyeFaceDetected = if (running) it.eyeFaceDetected else false,
                handDetected = if (running) it.handDetected else false,
                isVoiceListening = if (running) it.isVoiceListening else false,
                cameraFps = if (running) it.cameraFps else 0,
                dwellProgress = if (running) it.dwellProgress else 0f
            )
        }
        log(InputSource.NONE, if (running) "Control service started" else "Control service stopped")
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _status.update { it.copy(isAccessibilityConnected = connected) }
        log(
            InputSource.NONE,
            if (connected) "Accessibility service connected" else "Accessibility service disconnected"
        )
    }

    fun setPaused(paused: Boolean, source: InputSource = InputSource.NONE) {
        _status.update { it.copy(isPaused = paused, dwellProgress = 0f) }
        log(source, if (paused) "Tracking paused" else "Tracking resumed")
    }

    fun updateCursor(x: Float, y: Float, source: InputSource) {
        _status.update {
            it.copy(
                cursorX = x.coerceIn(0f, 1f),
                cursorY = y.coerceIn(0f, 1f),
                activeSource = source
            )
        }
    }

    fun updateDwellProgress(progress: Float) {
        _status.update { it.copy(dwellProgress = progress.coerceIn(0f, 1f)) }
    }

    fun updateDetection(
        eyeFaceDetected: Boolean? = null,
        handDetected: Boolean? = null,
        isVoiceListening: Boolean? = null,
        cameraFps: Int? = null
    ) {
        _status.update {
            it.copy(
                eyeFaceDetected = eyeFaceDetected ?: it.eyeFaceDetected,
                handDetected = handDetected ?: it.handDetected,
                isVoiceListening = isVoiceListening ?: it.isVoiceListening,
                cameraFps = cameraFps ?: it.cameraFps
            )
        }
    }

    fun recordGesture(source: InputSource, gestureLabel: String, actionLabel: String) {
        _status.update {
            it.copy(
                activeSource = source,
                lastEyeGesture = if (source == InputSource.EYE) gestureLabel else it.lastEyeGesture,
                lastHandGesture = if (source == InputSource.HAND) gestureLabel else it.lastHandGesture,
                lastVoiceCommand = if (source == InputSource.VOICE) gestureLabel else it.lastVoiceCommand,
                lastAction = actionLabel
            )
        }
        log(source, "$gestureLabel → $actionLabel")
    }

    fun setError(message: String?) {
        _status.update { it.copy(errorMessage = message) }
        if (message != null) {
            log(InputSource.NONE, "Error: $message")
        }
    }

    fun clearEvents() {
        _status.update { it.copy(events = emptyList()) }
    }

    private fun log(source: InputSource, message: String) {
        val entry = ControlEvent(
            timestamp = timeFormat.format(Date()),
            source = source,
            message = message
        )
        _status.update {
            it.copy(events = (listOf(entry) + it.events).take(25))
        }
    }
}
