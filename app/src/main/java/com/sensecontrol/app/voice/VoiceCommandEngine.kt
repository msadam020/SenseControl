package com.sensecontrol.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.sensecontrol.app.core.ControlHub
import com.sensecontrol.app.core.ParsedVoiceCommand

/**
 * Wraps Android SpeechRecognizer with safe main-thread restarts so hands-free
 * voice commands work continuously while the foreground service is active.
 */
class VoiceCommandEngine(
    private val context: Context,
    private val localeProvider: () -> String,
    private val onCommand: (ParsedVoiceCommand) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isActive = false
    private var restartDelayMs = 450L

    private val restartRunnable = Runnable {
        if (isActive) {
            startListeningInternal()
        }
    }

    fun start() {
        mainHandler.post {
            if (isActive) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                ControlHub.setError("Speech recognition service not available on this device")
                return@post
            }
            isActive = true
            restartDelayMs = 450L
            ensureRecognizer()
            startListeningInternal()
        }
    }

    fun stop() {
        mainHandler.post {
            isActive = false
            mainHandler.removeCallbacks(restartRunnable)
            ControlHub.updateDetection(isVoiceListening = false)
            runCatching {
                recognizer?.stopListening()
                recognizer?.cancel()
                recognizer?.destroy()
            }
            recognizer = null
        }
    }

    private fun ensureRecognizer() {
        if (recognizer != null) return
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
        }
    }

    private fun startListeningInternal() {
        if (!isActive) return
        ensureRecognizer()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeProvider())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching {
            recognizer?.startListening(intent)
        }.onFailure {
            scheduleRestart(1200L)
        }
    }

    private fun scheduleRestart(delayMs: Long = restartDelayMs) {
        if (!isActive) return
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            ControlHub.updateDetection(isVoiceListening = true)
            restartDelayMs = 450L
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            ControlHub.updateDetection(isVoiceListening = false)
        }

        override fun onError(error: Int) {
            ControlHub.updateDetection(isVoiceListening = false)
            val delay = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    // Recreate cleanly if stuck busy
                    runCatching { recognizer?.destroy() }
                    recognizer = null
                    1000L
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    ControlHub.setError("Microphone permission is required for voice control")
                    isActive = false
                    return
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 2000L
                else -> 1200L
            }
            scheduleRestart(delay)
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            var handled: ParsedVoiceCommand? = null
            for (candidate in matches) {
                val parsed = VoiceCommandParser.parse(candidate)
                if (parsed !is ParsedVoiceCommand.Unknown) {
                    handled = parsed
                    break
                }
            }
            val finalCmd = handled ?: matches.firstOrNull()?.let { ParsedVoiceCommand.Unknown(it) }
            if (finalCmd != null) {
                onCommand(finalCmd)
            }
            scheduleRestart(350L)
        }

        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
