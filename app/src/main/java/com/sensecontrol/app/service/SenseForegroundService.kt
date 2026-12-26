package com.sensecontrol.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.sensecontrol.app.MainActivity
import com.sensecontrol.app.R
import com.sensecontrol.app.SenseControlApp
import com.sensecontrol.app.accessibility.SenseAccessibilityService
import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ControlHub
import com.sensecontrol.app.core.ControlSettings
import com.sensecontrol.app.core.InputSource
import com.sensecontrol.app.core.ParsedVoiceCommand
import com.sensecontrol.app.vision.DwellClickTracker
import com.sensecontrol.app.vision.EyeGestureEngine
import com.sensecontrol.app.vision.HandGestureEngine
import com.sensecontrol.app.vision.ImageProxyUtils
import com.sensecontrol.app.voice.VoiceCommandEngine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class SenseForegroundService : LifecycleService() {

    private val settingsRepo by lazy { SenseControlApp.instance.settingsRepository }
    private lateinit var visionExecutor: ExecutorService

    private var cameraProvider: ProcessCameraProvider? = null
    private var eyeEngine: EyeGestureEngine? = null
    private var handEngine: HandGestureEngine? = null
    private var voiceEngine: VoiceCommandEngine? = null
    private val dwellTracker = DwellClickTracker()

    private var lastFrameMs = 0L
    private var fpsCount = 0
    private var fpsWindowStartMs = 0L
    private var cameraRunning = false

    override fun onCreate() {
        super.onCreate()
        visionExecutor = Executors.newSingleThreadExecutor()
        createNotificationChannel()

        lifecycleScope.launch {
            settingsRepo.settings.collectLatest { settings ->
                syncEnginesWithSettings(settings)
                updateOverlayPill(settings)
            }
        }

        lifecycleScope.launch {
            ControlHub.status.collectLatest {
                updateOverlayPill(settingsRepo.settings.value)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                val next = !ControlHub.status.value.isPaused
                ControlHub.setPaused(next, InputSource.NONE)
                return START_STICKY
            }
            ACTION_RECALIBRATE -> {
                eyeEngine?.recalibrate()
                ControlHub.recordGesture(InputSource.EYE, "Recalibrate", "Center Reset")
                return START_STICKY
            }
        }

        promoteToForeground()
        ControlHub.setServiceRunning(true)
        SenseAccessibilityService.instance?.showOverlay()
        syncEnginesWithSettings(settingsRepo.settings.value)
        return START_STICKY
    }

    override fun onDestroy() {
        stopCamera()
        voiceEngine?.stop()
        voiceEngine = null
        visionExecutor.execute {
            eyeEngine?.close()
            handEngine?.close()
            eyeEngine = null
            handEngine = null
        }
        visionExecutor.shutdown()
        SenseAccessibilityService.instance?.hideOverlay()
        ControlHub.setServiceRunning(false)
        super.onDestroy()
    }

    private fun promoteToForeground() {
        val notification = buildNotification("Eye, hand & voice tracking active")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var type = 0
            if (hasPermission(Manifest.permission.CAMERA)) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (type != 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, type)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun syncEnginesWithSettings(settings: ControlSettings) {
        if (!ControlHub.status.value.isServiceRunning) return

        val needsCamera = (settings.eyeEnabled || settings.handEnabled) &&
            hasPermission(Manifest.permission.CAMERA)
        if (needsCamera && !cameraRunning) {
            startCamera()
        } else if (!needsCamera && cameraRunning) {
            stopCamera()
        }

        val needsVoice = settings.voiceEnabled && hasPermission(Manifest.permission.RECORD_AUDIO)
        if (needsVoice) {
            if (voiceEngine == null) {
                voiceEngine = VoiceCommandEngine(
                    context = this,
                    localeProvider = { settingsRepo.settings.value.voiceLocale },
                    onCommand = ::handleVoiceCommand
                )
            }
            voiceEngine?.start()
        } else {
            voiceEngine?.stop()
        }

        val a11y = SenseAccessibilityService.instance
        if (settings.overlayEnabled) {
            a11y?.showOverlay()
        } else {
            a11y?.updateCursor(0.5f, 0.5f, 0f, InputSource.NONE, false, visible = false)
        }
    }

    private fun startCamera() {
        cameraRunning = true
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(480, 360),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                analysis.setAnalyzer(visionExecutor) { imageProxy ->
                    analyzeFrame(imageProxy)
                }

                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    analysis
                )
            }.onFailure { err ->
                cameraRunning = false
                ControlHub.setError("Camera failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun stopCamera() {
        cameraRunning = false
        runCatching { cameraProvider?.unbindAll() }
        ControlHub.updateDetection(eyeFaceDetected = false, handDetected = false, cameraFps = 0)
    }

    private fun analyzeFrame(imageProxy: ImageProxy) {
        val nowMs = System.currentTimeMillis()
        // Throttle to ~20 FPS for snappy hand/index scroll response
        if (nowMs - lastFrameMs < 50L) {
            imageProxy.close()
            return
        }
        lastFrameMs = nowMs

        // FPS counter
        if (fpsWindowStartMs == 0L) fpsWindowStartMs = nowMs
        fpsCount++
        if (nowMs - fpsWindowStartMs >= 1000L) {
            ControlHub.updateDetection(cameraFps = fpsCount)
            fpsCount = 0
            fpsWindowStartMs = nowMs
        }

        val settings = settingsRepo.settings.value
        val bitmap = try {
            ImageProxyUtils.toMirroredBitmap(imageProxy)
        } catch (_: Throwable) {
            imageProxy.close()
            return
        } finally {
            imageProxy.close()
        }

        try {
            var handCursorX: Float? = null
            var handCursorY: Float? = null
            var handDetected = false

            if (settings.handEnabled) {
                if (handEngine == null) {
                    handEngine = HandGestureEngine(this)
                    if (handEngine?.isReady == false) {
                        ControlHub.setError("Hand tracking model failed to load")
                    }
                }
                val hRes = handEngine?.process(bitmap, nowMs, settings)
                if (hRes != null) {
                    handDetected = hRes.handDetected
                    handCursorX = hRes.cursorX
                    handCursorY = hRes.cursorY
                    if (hRes.action != null && hRes.gestureName != null) {
                        executeAction(hRes.action, InputSource.HAND, hRes.gestureName, settings)
                    }
                }
            }

            var eyeCursorX: Float? = null
            var eyeCursorY: Float? = null
            var faceDetected = false

            if (settings.eyeEnabled) {
                if (eyeEngine == null) {
                    eyeEngine = EyeGestureEngine(this)
                    if (eyeEngine?.isReady == false) {
                        ControlHub.setError("Eye tracking model failed to load")
                    }
                }
                val eRes = eyeEngine?.process(bitmap, nowMs, settings)
                if (eRes != null) {
                    faceDetected = eRes.faceDetected
                    eyeCursorX = eRes.cursorX
                    eyeCursorY = eRes.cursorY
                    if (eRes.action != null && eRes.gestureName != null) {
                        executeAction(eRes.action, InputSource.EYE, eRes.gestureName, settings)
                    }
                }
            }

            ControlHub.updateDetection(
                eyeFaceDetected = faceDetected,
                handDetected = handDetected
            )

            // Prefer hand pointer when actively pointing; otherwise use eye/head pointer
            val cursorSource: InputSource
            val nextX: Float?
            val nextY: Float?
            if (handCursorX != null && handCursorY != null) {
                cursorSource = InputSource.HAND
                nextX = handCursorX
                nextY = handCursorY
            } else if (eyeCursorX != null && eyeCursorY != null) {
                cursorSource = InputSource.EYE
                nextX = eyeCursorX
                nextY = eyeCursorY
            } else {
                cursorSource = InputSource.NONE
                nextX = null
                nextY = null
            }

            val paused = ControlHub.status.value.isPaused
            if (nextX != null && nextY != null) {
                ControlHub.updateCursor(nextX, nextY, cursorSource)
                val dwell = dwellTracker.update(
                    x = nextX,
                    y = nextY,
                    nowMs = nowMs,
                    delayMs = settings.dwellDelayMs,
                    enabled = settings.dwellClickEnabled && !paused
                )
                ControlHub.updateDwellProgress(dwell.progress)
                SenseAccessibilityService.instance?.updateCursor(
                    normX = nextX,
                    normY = nextY,
                    dwellProgress = dwell.progress,
                    source = cursorSource,
                    paused = paused,
                    visible = settings.overlayEnabled
                )
                if (dwell.triggered) {
                    executeAction(ControlAction.TAP_CURSOR, cursorSource, "Dwell Hold", settings)
                }
            } else {
                dwellTracker.reset()
                ControlHub.updateDwellProgress(0f)
            }
        } catch (t: Throwable) {
            ControlHub.setError("Vision error: ${t.localizedMessage ?: "frame failed"}")
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun handleVoiceCommand(command: ParsedVoiceCommand) {
        val settings = settingsRepo.settings.value
        val a11y = SenseAccessibilityService.instance
        when (command) {
            is ParsedVoiceCommand.Action -> {
                if (a11y != null) {
                    a11y.executeAction(
                        action = command.action,
                        source = InputSource.VOICE,
                        gestureLabel = "\"${command.rawText}\"",
                        haptic = settings.hapticFeedback
                    )
                } else {
                    ControlHub.recordGesture(
                        InputSource.VOICE,
                        "\"${command.rawText}\"",
                        "Enable Accessibility"
                    )
                }
            }
            is ParsedVoiceCommand.SetPaused -> {
                ControlHub.setPaused(command.paused, InputSource.VOICE)
                ControlHub.recordGesture(
                    InputSource.VOICE,
                    "\"${command.rawText}\"",
                    if (command.paused) "Paused" else "Resumed"
                )
            }
            is ParsedVoiceCommand.OpenApp -> {
                if (ControlHub.status.value.isPaused) return
                val opened = a11y?.openAppByQuery(command.appQuery, InputSource.VOICE) ?: false
                if (!opened) {
                    ControlHub.recordGesture(
                        InputSource.VOICE,
                        "\"${command.rawText}\"",
                        "App not found"
                    )
                }
            }
            is ParsedVoiceCommand.Unknown -> {
                ControlHub.recordGesture(
                    InputSource.VOICE,
                    "\"${command.rawText}\"",
                    "No command match"
                )
            }
        }
    }

    private fun executeAction(
        action: ControlAction,
        source: InputSource,
        gestureLabel: String,
        settings: ControlSettings
    ) {
        val a11y = SenseAccessibilityService.instance
        if (a11y != null) {
            a11y.executeAction(action, source, gestureLabel, settings.hapticFeedback)
        } else if (action == ControlAction.TOGGLE_PAUSE) {
            ControlHub.setPaused(!ControlHub.status.value.isPaused, source)
        } else {
            ControlHub.recordGesture(source, gestureLabel, "Enable Accessibility")
        }
    }

    private fun updateOverlayPill(settings: ControlSettings) {
        val st = ControlHub.status.value
        val modes = buildList {
            if (settings.eyeEnabled) add("EYE")
            if (settings.handEnabled) {
                add(if (settings.handIndexScrollMode) "SCROLL" else "HAND")
            }
            if (settings.voiceEnabled) add("MIC")
        }.joinToString(" · ").ifEmpty { "OFF" }

        val text = if (st.isPaused) {
            "PAUSED · Tap to resume"
        } else {
            "$modes · ${st.lastAction.take(18)}"
        }
        SenseAccessibilityService.instance?.updateStatusPill(text, st.isPaused)
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this, 1,
            Intent(this, SenseForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, SenseForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("SenseControl is active")
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Pause/Resume", pauseIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "sensecontrol_tracking"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.sensecontrol.app.action.START"
        const val ACTION_STOP = "com.sensecontrol.app.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.sensecontrol.app.action.TOGGLE_PAUSE"
        const val ACTION_RECALIBRATE = "com.sensecontrol.app.action.RECALIBRATE"

        fun start(context: Context) {
            val intent = Intent(context, SenseForegroundService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SenseForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun togglePause(context: Context) {
            val intent = Intent(context, SenseForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE)
            context.startService(intent)
        }

        fun recalibrate(context: Context) {
            val intent = Intent(context, SenseForegroundService::class.java).setAction(ACTION_RECALIBRATE)
            context.startService(intent)
        }
    }
}
