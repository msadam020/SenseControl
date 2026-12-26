package com.sensecontrol.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.accessibility.AccessibilityEvent
import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ControlHub
import com.sensecontrol.app.core.InputSource
import com.sensecontrol.app.overlay.FloatingOverlayManager
import java.util.Locale

class SenseAccessibilityService : AccessibilityService() {

    private var overlayManager: FloatingOverlayManager? = null
    private lateinit var audioManager: AudioManager

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        overlayManager = FloatingOverlayManager(this)
        ControlHub.setAccessibilityConnected(true)
        if (ControlHub.status.value.isServiceRunning) {
            overlayManager?.show()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        overlayManager?.hide()
        overlayManager = null
        if (instance === this) instance = null
        ControlHub.setAccessibilityConnected(false)
        super.onDestroy()
    }

    fun showOverlay() {
        overlayManager?.show()
    }

    fun hideOverlay() {
        overlayManager?.hide()
    }

    fun updateCursor(
        normX: Float,
        normY: Float,
        dwellProgress: Float,
        source: InputSource,
        paused: Boolean,
        visible: Boolean
    ) {
        overlayManager?.updateCursor(normX, normY, dwellProgress, source, paused, visible)
    }

    fun updateStatusPill(text: String, paused: Boolean) {
        overlayManager?.updatePill(text, paused)
    }

    fun executeAction(
        action: ControlAction,
        source: InputSource,
        gestureLabel: String,
        haptic: Boolean
    ): Boolean {
        if (action == ControlAction.NONE) return false

        val status = ControlHub.status.value
        if (action == ControlAction.TOGGLE_PAUSE) {
            val nextPaused = !status.isPaused
            ControlHub.setPaused(nextPaused, source)
            ControlHub.recordGesture(
                source,
                gestureLabel,
                if (nextPaused) "Paused" else "Resumed"
            )
            if (haptic) pulseHaptic(45L)
            return true
        }

        // Ignore all other actions while paused
        if (status.isPaused) return false

        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()

        val performed = when (action) {
            ControlAction.TAP_CURSOR -> {
                val tx = (status.cursorX * w).coerceIn(10f, w - 10f)
                val ty = (status.cursorY * h).coerceIn(10f, h - 10f)
                overlayManager?.flashTap()
                dispatchTap(tx, ty)
            }
            ControlAction.SCROLL_DOWN ->
                dispatchSwipe(w * 0.5f, h * 0.78f, w * 0.5f, h * 0.22f, 210L)
            ControlAction.SCROLL_UP ->
                dispatchSwipe(w * 0.5f, h * 0.22f, w * 0.5f, h * 0.78f, 210L)
            ControlAction.SCROLL_LEFT ->
                dispatchSwipe(w * 0.22f, h * 0.5f, w * 0.80f, h * 0.5f, 260L)
            ControlAction.SCROLL_RIGHT ->
                dispatchSwipe(w * 0.80f, h * 0.5f, w * 0.22f, h * 0.5f, 260L)
            ControlAction.BACK ->
                performGlobalAction(GLOBAL_ACTION_BACK)
            ControlAction.HOME ->
                performGlobalAction(GLOBAL_ACTION_HOME)
            ControlAction.RECENTS ->
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            ControlAction.NOTIFICATIONS ->
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            ControlAction.VOLUME_UP -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                true
            }
            ControlAction.VOLUME_DOWN -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                true
            }
            ControlAction.SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                } else {
                    false
                }
            }
            ControlAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                    false
                }
            }
            ControlAction.NONE, ControlAction.TOGGLE_PAUSE -> false
        }

        if (performed) {
            ControlHub.recordGesture(source, gestureLabel, action.displayName)
            if (haptic) pulseHaptic(28L)
        }
        return performed
    }

    fun openAppByQuery(query: String, source: InputSource): Boolean {
        val cleaned = query.trim().lowercase(Locale.ROOT)
        if (cleaned.isBlank()) return false

        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(intent, 0)

        // Exact match first, then substring match on app label or package name
        val match = apps.firstOrNull { info ->
            info.loadLabel(pm).toString().lowercase(Locale.ROOT) == cleaned
        } ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            val pkg = info.activityInfo.packageName.lowercase(Locale.ROOT)
            label.contains(cleaned) || pkg.contains(cleaned)
        } ?: return false

        val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return false

        startActivity(launchIntent)
        val label = match.loadLabel(pm).toString()
        ControlHub.recordGesture(source, "open $query", "Opened $label")
        return true
    }

    private fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun pulseHaptic(durationMs: Long) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    companion object {
        @Volatile
        var instance: SenseAccessibilityService? = null
            private set
    }
}
