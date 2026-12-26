package com.sensecontrol.app.vision

import kotlin.math.hypot

/**
 * Tracks how long the cursor stays inside a small radius to trigger a hands-free
 * dwell click when enabled.
 */
class DwellClickTracker(
    private val radiusThreshold: Float = 0.045f,
    private val cooldownMs: Long = 1400L
) {
    private var anchorX = 0.5f
    private var anchorY = 0.5f
    private var anchorStartMs = 0L
    private var lastTriggerMs = 0L

    data class DwellUpdate(val progress: Float, val triggered: Boolean)

    fun update(
        x: Float,
        y: Float,
        nowMs: Long,
        delayMs: Int,
        enabled: Boolean
    ): DwellUpdate {
        if (!enabled) {
            anchorStartMs = nowMs
            return DwellUpdate(0f, false)
        }
        if (nowMs - lastTriggerMs < cooldownMs) {
            return DwellUpdate(0f, false)
        }
        val dist = hypot(x - anchorX, y - anchorY)
        if (dist > radiusThreshold || anchorStartMs == 0L) {
            anchorX = x
            anchorY = y
            anchorStartMs = nowMs
            return DwellUpdate(0f, false)
        }
        val elapsed = (nowMs - anchorStartMs).coerceAtLeast(0L)
        val required = delayMs.coerceAtLeast(400).toFloat()
        val progress = (elapsed / required).coerceIn(0f, 1f)
        if (progress >= 1f) {
            lastTriggerMs = nowMs
            anchorStartMs = nowMs
            return DwellUpdate(0f, true)
        }
        return DwellUpdate(progress, false)
    }

    fun reset() {
        anchorStartMs = 0L
    }
}
