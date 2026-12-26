package com.sensecontrol.app.vision

/**
 * Pure Kotlin detector that converts vertical index-finger movement (MediaPipe
 * normalized Y where 0 = top, 1 = bottom) into immediate UP / DOWN scroll triggers.
 */
class IndexFingerScrollDetector(
    private val threshold: Float = 0.06f,
    private val cooldownMs: Long = 380L
) {
    enum class ScrollDirection {
        UP,
        DOWN
    }

    private var active = false
    private var anchorY = 0f
    private var smoothY = 0f
    private var lastTriggerMs = 0L

    fun update(
        rawFingerY: Float,
        isIndexGestureActive: Boolean,
        nowMs: Long
    ): ScrollDirection? {
        if (!isIndexGestureActive) {
            active = false
            return null
        }

        if (!active) {
            active = true
            smoothY = rawFingerY
            anchorY = rawFingerY
            return null
        }

        // Light smoothing suppresses camera landmark jitter without adding lag
        smoothY += (rawFingerY - smoothY) * 0.55f
        val dy = smoothY - anchorY

        if (nowMs - lastTriggerMs < cooldownMs) {
            return null
        }

        return when {
            dy <= -threshold -> {
                anchorY = smoothY
                lastTriggerMs = nowMs
                ScrollDirection.UP
            }
            dy >= threshold -> {
                anchorY = smoothY
                lastTriggerMs = nowMs
                ScrollDirection.DOWN
            }
            else -> null
        }
    }

    fun reset() {
        active = false
    }
}
