package com.sensecontrol.app.vision

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ControlSettings
import kotlin.math.abs
import kotlin.math.hypot

data class HandGestureResult(
    val handDetected: Boolean,
    val cursorX: Float? = null,
    val cursorY: Float? = null,
    val gestureName: String? = null,
    val action: ControlAction? = null
)

/**
 * Tracks 21 MediaPipe hand landmarks to provide cursor pointing, pinch click,
 * peace-sign scroll, horizontal swipes, thumbs up/down volume, fist home, and
 * open-palm pause/resume.
 */
class HandGestureEngine(context: Context) {

    private val landmarker: HandLandmarker? = runCatching {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.55f)
            .setMinHandPresenceConfidence(0.55f)
            .setMinTrackingConfidence(0.5f)
            .build()
        HandLandmarker.createFromOptions(context, options)
    }.getOrNull()

    val isReady: Boolean get() = landmarker != null

    private var smoothX = 0.5f
    private var smoothY = 0.5f
    private var lastTimestampMs = 0L

    // Gesture state trackers
    private var isPinching = false
    private var lastGestureMs = 0L
    private var openPalmStartMs = 0L
    private var fistStartMs = 0L
    private var thumbsUpStartMs = 0L
    private var thumbsDownStartMs = 0L

    private var peaceAnchorY = 0f
    private var peaceActive = false
    private val indexScrollDetector = IndexFingerScrollDetector(threshold = 0.06f, cooldownMs = 380L)

    private var swipeAnchorX = 0f
    private var swipeAnchorTimeMs = 0L

    fun process(bitmap: Bitmap, timestampMs: Long, settings: ControlSettings): HandGestureResult {
        val engine = landmarker ?: return HandGestureResult(handDetected = false)
        val safeTs = if (timestampMs <= lastTimestampMs) lastTimestampMs + 1L else timestampMs
        lastTimestampMs = safeTs

        val mpImage = BitmapImageBuilder(bitmap).build()
        val result = engine.detectForVideo(mpImage, safeTs)
        val hand = result.landmarks().firstOrNull()

        if (hand == null || hand.size < 21) {
            resetHolds()
            return HandGestureResult(handDetected = false)
        }

        val wrist = hand[0]
        val indexTip = hand[8]
        val thumbTip = hand[4]
        val middleMcp = hand[9]

        val handScale = hypot(middleMcp.x() - wrist.x(), middleMcp.y() - wrist.y()).coerceAtLeast(0.05f)

        // Map central camera box (0.14..0.86) to full screen so corners are easy to reach
        val normX = ((indexTip.x() - 0.14f) / 0.72f).coerceIn(0f, 1f)
        val normY = ((indexTip.y() - 0.14f) / 0.72f).coerceIn(0f, 1f)
        val alpha = (1f - settings.cursorSmoothing).coerceIn(0.14f, 0.9f)
        smoothX += (normX - smoothX) * alpha
        smoothY += (normY - smoothY) * alpha

        val indexUp = isFingerExtended(hand, tip = 8, pip = 6)
        val middleUp = isFingerExtended(hand, tip = 12, pip = 10)
        val ringUp = isFingerExtended(hand, tip = 16, pip = 14)
        val pinkyUp = isFingerExtended(hand, tip = 20, pip = 18)
        val thumbExtendedOut = abs(thumbTip.x() - hand[2].x()) > handScale * 0.42f

        val allFourExtended = indexUp && middleUp && ringUp && pinkyUp
        val allFourCurled = !indexUp && !middleUp && !ringUp && !pinkyUp
        val isPeace = indexUp && middleUp && !ringUp && !pinkyUp
        val isPointing = indexUp && !middleUp && !ringUp && !pinkyUp

        var detectedGesture: String? = null
        var detectedAction: ControlAction? = null

        // 1. Open palm hold → Pause / Resume (works even when paused)
        if (allFourExtended && thumbExtendedOut) {
            if (openPalmStartMs == 0L) openPalmStartMs = safeTs
            if (safeTs - openPalmStartMs > 950L && safeTs - lastGestureMs > 1200L) {
                openPalmStartMs = 0L
                detectedGesture = "Open Palm"
                detectedAction = settings.handOpenPalm
                lastGestureMs = safeTs
            }
        } else {
            openPalmStartMs = 0L
        }

        // 2. Pinch (thumb + index tip close together) → Tap
        val pinchRatio = hypot(thumbTip.x() - indexTip.x(), thumbTip.y() - indexTip.y()) / handScale
        if (pinchRatio < 0.34f && !isPinching && safeTs - lastGestureMs > 550L) {
            isPinching = true
            detectedGesture = "Pinch"
            detectedAction = settings.handPinch
            lastGestureMs = safeTs
        } else if (pinchRatio > 0.48f) {
            isPinching = false
        }

        val isIndexScrollPose = indexUp && !ringUp && !pinkyUp
        // In scroll mode, moving index finger up/down scrolls directly (no cursor jump)
        if (settings.handIndexScrollMode) {
            val scrollDir = if (detectedAction == null) {
                indexScrollDetector.update(
                    rawFingerY = indexTip.y(),
                    isIndexGestureActive = isIndexScrollPose && !isPinching,
                    nowMs = safeTs
                )
            } else {
                indexScrollDetector.update(indexTip.y(), isIndexGestureActive = false, nowMs = safeTs)
            }
            if (scrollDir != null) {
                if (scrollDir == IndexFingerScrollDetector.ScrollDirection.UP) {
                    detectedGesture = "Index ↑"
                    detectedAction = settings.handIndexUp
                } else {
                    detectedGesture = "Index ↓"
                    detectedAction = settings.handIndexDown
                }
                lastGestureMs = safeTs
            }
        } else {
            indexScrollDetector.reset()
            // 3. Peace sign vertical move → Scroll Up / Down (Cursor Mode)
            if (detectedAction == null && isPeace) {
                if (!peaceActive) {
                    peaceActive = true
                    peaceAnchorY = wrist.y()
                } else {
                    val dy = wrist.y() - peaceAnchorY
                    if (abs(dy) > 0.085f && safeTs - lastGestureMs > 620L) {
                        peaceAnchorY = wrist.y()
                        if (dy < 0f) {
                            detectedGesture = "Peace Up"
                            detectedAction = settings.handPeaceUp
                        } else {
                            detectedGesture = "Peace Down"
                            detectedAction = settings.handPeaceDown
                        }
                        lastGestureMs = safeTs
                    }
                }
            } else {
                peaceActive = false
            }
        }

        // 4. Quick horizontal swipe (open hand, or pointing in cursor mode) → Back / Recents
        val allowSwipe = allFourExtended || (!settings.handIndexScrollMode && isPointing)
        if (detectedAction == null && allowSwipe) {
            if (swipeAnchorTimeMs == 0L || safeTs - swipeAnchorTimeMs > 420L) {
                swipeAnchorX = wrist.x()
                swipeAnchorTimeMs = safeTs
            } else {
                val dx = wrist.x() - swipeAnchorX
                if (abs(dx) > 0.22f && safeTs - lastGestureMs > 900L) {
                    swipeAnchorTimeMs = 0L
                    if (dx < 0f) {
                        detectedGesture = "Swipe Left"
                        detectedAction = settings.handSwipeLeft
                    } else {
                        detectedGesture = "Swipe Right"
                        detectedAction = settings.handSwipeRight
                    }
                    lastGestureMs = safeTs
                }
            }
        } else {
            swipeAnchorTimeMs = 0L
        }

        // 5. Thumbs Up / Down → Volume Up / Down
        if (detectedAction == null && allFourCurled) {
            val thumbVerticalDelta = thumbTip.y() - hand[2].y()
            val isThumbUp = thumbVerticalDelta < -handScale * 0.45f
            val isThumbDown = thumbVerticalDelta > handScale * 0.45f

            if (isThumbUp) {
                if (thumbsUpStartMs == 0L) thumbsUpStartMs = safeTs
                if (safeTs - thumbsUpStartMs > 420L && safeTs - lastGestureMs > 700L) {
                    thumbsUpStartMs = 0L
                    detectedGesture = "Thumbs Up"
                    detectedAction = settings.handThumbsUp
                    lastGestureMs = safeTs
                }
            } else {
                thumbsUpStartMs = 0L
            }

            if (isThumbDown) {
                if (thumbsDownStartMs == 0L) thumbsDownStartMs = safeTs
                if (safeTs - thumbsDownStartMs > 420L && safeTs - lastGestureMs > 700L) {
                    thumbsDownStartMs = 0L
                    detectedGesture = "Thumbs Down"
                    detectedAction = settings.handThumbsDown
                    lastGestureMs = safeTs
                }
            } else {
                thumbsDownStartMs = 0L
            }

            // 6. Closed Fist hold → Home
            if (!isThumbUp && !isThumbDown) {
                if (fistStartMs == 0L) fistStartMs = safeTs
                if (safeTs - fistStartMs > 750L && safeTs - lastGestureMs > 1200L) {
                    fistStartMs = 0L
                    detectedGesture = "Closed Fist"
                    detectedAction = settings.handFist
                    lastGestureMs = safeTs
                }
            } else {
                fistStartMs = 0L
            }
        } else {
            fistStartMs = 0L
            thumbsUpStartMs = 0L
            thumbsDownStartMs = 0L
        }

        val showHandCursor = !settings.handIndexScrollMode && (isPointing || isPinching)
        return HandGestureResult(
            handDetected = true,
            cursorX = if (showHandCursor) smoothX else null,
            cursorY = if (showHandCursor) smoothY else null,
            gestureName = detectedGesture,
            action = detectedAction
        )
    }

    private fun isFingerExtended(
        hand: List<NormalizedLandmark>,
        tip: Int,
        pip: Int
    ): Boolean {
        val wrist = hand[0]
        val tipDist = hypot(hand[tip].x() - wrist.x(), hand[tip].y() - wrist.y())
        val pipDist = hypot(hand[pip].x() - wrist.x(), hand[pip].y() - wrist.y())
        return tipDist > pipDist * 1.12f
    }

    private fun resetHolds() {
        openPalmStartMs = 0L
        fistStartMs = 0L
        thumbsUpStartMs = 0L
        thumbsDownStartMs = 0L
        peaceActive = false
        indexScrollDetector.reset()
        swipeAnchorTimeMs = 0L
        isPinching = false
    }

    fun close() {
        runCatching { landmarker?.close() }
    }
}
