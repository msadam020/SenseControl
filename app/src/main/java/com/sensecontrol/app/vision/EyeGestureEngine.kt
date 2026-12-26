package com.sensecontrol.app.vision

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.sensecontrol.app.core.ControlAction
import com.sensecontrol.app.core.ControlSettings

data class EyeGestureResult(
    val faceDetected: Boolean,
    val cursorX: Float? = null,
    val cursorY: Float? = null,
    val gestureName: String? = null,
    val action: ControlAction? = null
)

/**
 * Tracks eye gaze, head orientation, blinks, winks, and prolonged eye closure
 * using MediaPipe FaceLandmarker with blendshapes.
 */
class EyeGestureEngine(context: Context) {

    private val landmarker: FaceLandmarker? = runCatching {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("face_landmarker.task")
            .build()
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(1)
            .setOutputFaceBlendshapes(true)
            .setMinFaceDetectionConfidence(0.5f)
            .setMinFacePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()
        FaceLandmarker.createFromOptions(context, options)
    }.getOrNull()

    val isReady: Boolean get() = landmarker != null

    // Smoothing & neutral baseline
    private var smoothX = 0.5f
    private var smoothY = 0.5f
    private var neutralX = 0.5f
    private var neutralY = 0.5f
    private var calibrated = false

    // Blink / wink state machine
    private var bothClosedStartMs = 0L
    private var bothClosedLongFired = false
    private var lastBlinkEndMs = 0L
    private var blinkCount = 0

    private var leftWinkStartMs = 0L
    private var rightWinkStartMs = 0L
    private var lookUpStartMs = 0L
    private var lookDownStartMs = 0L

    private var lastGestureMs = 0L
    private var lastTimestampMs = 0L

    fun process(bitmap: Bitmap, timestampMs: Long, settings: ControlSettings): EyeGestureResult {
        val engine = landmarker ?: return EyeGestureResult(faceDetected = false)
        val safeTs = if (timestampMs <= lastTimestampMs) lastTimestampMs + 1L else timestampMs
        lastTimestampMs = safeTs

        val mpImage = BitmapImageBuilder(bitmap).build()
        val result = engine.detectForVideo(mpImage, safeTs)
        val landmarks = result.faceLandmarks().firstOrNull()
        val blendshapesList = result.faceBlendshapes().orElse(emptyList()).firstOrNull()

        if (landmarks == null || landmarks.size < 10) {
            bothClosedStartMs = 0L
            leftWinkStartMs = 0L
            rightWinkStartMs = 0L
            lookUpStartMs = 0L
            lookDownStartMs = 0L
            return EyeGestureResult(faceDetected = false)
        }

        val scores = buildMap {
            blendshapesList?.forEach { put(it.categoryName(), it.score()) }
        }

        val leftBlink = scores["eyeBlinkLeft"] ?: 0f
        val rightBlink = scores["eyeBlinkRight"] ?: 0f

        // Eye gaze blendshapes (mirrored frame already handled by ImageProxyUtils)
        val lookLeft = ((scores["eyeLookOutLeft"] ?: 0f) + (scores["eyeLookInRight"] ?: 0f)) * 0.5f
        val lookRight = ((scores["eyeLookInLeft"] ?: 0f) + (scores["eyeLookOutRight"] ?: 0f)) * 0.5f
        val lookUp = ((scores["eyeLookUpLeft"] ?: 0f) + (scores["eyeLookUpRight"] ?: 0f)) * 0.5f
        val lookDown = ((scores["eyeLookDownLeft"] ?: 0f) + (scores["eyeLookDownRight"] ?: 0f)) * 0.5f

        // Combine nose-tip position (gentle head pose) with eye gaze offset for stable cursor control
        val nose = landmarks[1]
        if (!calibrated) {
            neutralX = nose.x()
            neutralY = nose.y()
            calibrated = true
        } else {
            // Very slow drift adaptation so natural posture shifts stay centered
            neutralX += (nose.x() - neutralX) * 0.008f
            neutralY += (nose.y() - neutralY) * 0.008f
        }

        val headDeltaX = (nose.x() - neutralX) * 3.8f * settings.cursorSensitivity
        val headDeltaY = (nose.y() - neutralY) * 4.2f * settings.cursorSensitivity
        val gazeDeltaX = (lookRight - lookLeft) * 0.55f * settings.cursorSensitivity
        val gazeDeltaY = (lookDown - lookUp) * 0.55f * settings.cursorSensitivity

        val targetX = (0.5f + headDeltaX + gazeDeltaX).coerceIn(0.02f, 0.98f)
        val targetY = (0.5f + headDeltaY + gazeDeltaY).coerceIn(0.02f, 0.98f)

        val alpha = (1f - settings.cursorSmoothing).coerceIn(0.12f, 0.9f)
        smoothX += (targetX - smoothX) * alpha
        smoothY += (targetY - smoothY) * alpha

        var detectedGesture: String? = null
        var detectedAction: ControlAction? = null

        val bothClosed = leftBlink > 0.52f && rightBlink > 0.52f
        val leftOnly = leftBlink > 0.58f && rightBlink < 0.30f
        val rightOnly = rightBlink > 0.58f && leftBlink < 0.30f

        // 1. Long eyes closed → Pause / Resume (allowed even while paused)
        if (bothClosed) {
            if (bothClosedStartMs == 0L) {
                bothClosedStartMs = safeTs
                bothClosedLongFired = false
            } else if (!bothClosedLongFired && safeTs - bothClosedStartMs >= settings.eyesClosedHoldMs) {
                bothClosedLongFired = true
                blinkCount = 0
                detectedGesture = "Long Eyes Close"
                detectedAction = settings.eyeLongClose
                lastGestureMs = safeTs
            }
        } else {
            if (bothClosedStartMs != 0L) {
                val closedDuration = safeTs - bothClosedStartMs
                bothClosedStartMs = 0L
                if (!bothClosedLongFired && closedDuration in 60L..420L) {
                    if (safeTs - lastBlinkEndMs <= 680L) {
                        blinkCount += 1
                    } else {
                        blinkCount = 1
                    }
                    lastBlinkEndMs = safeTs

                    if (blinkCount >= 2 && safeTs - lastGestureMs > 650L) {
                        blinkCount = 0
                        detectedGesture = "Double Blink"
                        detectedAction = settings.eyeDoubleBlink
                        lastGestureMs = safeTs
                    }
                }
                bothClosedLongFired = false
            } else if (safeTs - lastBlinkEndMs > 700L) {
                blinkCount = 0
            }
        }

        // 2. Left / Right wink (with hold window so quick natural blinks don't misfire)
        if (detectedAction == null && safeTs - lastGestureMs > 850L) {
            if (leftOnly) {
                if (leftWinkStartMs == 0L) leftWinkStartMs = safeTs
                if (safeTs - leftWinkStartMs in 260L..900L) {
                    leftWinkStartMs = 0L
                    detectedGesture = "Left Wink"
                    detectedAction = settings.eyeLeftWink
                    lastGestureMs = safeTs
                }
            } else {
                leftWinkStartMs = 0L
            }

            if (detectedAction == null && rightOnly) {
                if (rightWinkStartMs == 0L) rightWinkStartMs = safeTs
                if (safeTs - rightWinkStartMs in 260L..900L) {
                    rightWinkStartMs = 0L
                    detectedGesture = "Right Wink"
                    detectedAction = settings.eyeRightWink
                    lastGestureMs = safeTs
                }
            } else {
                rightWinkStartMs = 0L
            }
        }

        // 3. Strong upward / downward eye look held briefly → scroll
        if (detectedAction == null && safeTs - lastGestureMs > 900L && !bothClosed) {
            if (lookUp > 0.56f && settings.eyeLookUp != ControlAction.NONE) {
                if (lookUpStartMs == 0L) lookUpStartMs = safeTs
                if (safeTs - lookUpStartMs > 520L) {
                    lookUpStartMs = 0L
                    detectedGesture = "Look Up"
                    detectedAction = settings.eyeLookUp
                    lastGestureMs = safeTs
                }
            } else {
                lookUpStartMs = 0L
            }

            if (detectedAction == null && lookDown > 0.58f && settings.eyeLookDown != ControlAction.NONE) {
                if (lookDownStartMs == 0L) lookDownStartMs = safeTs
                if (safeTs - lookDownStartMs > 520L) {
                    lookDownStartMs = 0L
                    detectedGesture = "Look Down"
                    detectedAction = settings.eyeLookDown
                    lastGestureMs = safeTs
                }
            } else {
                lookDownStartMs = 0L
            }
        }

        return EyeGestureResult(
            faceDetected = true,
            cursorX = smoothX,
            cursorY = smoothY,
            gestureName = detectedGesture,
            action = detectedAction
        )
    }

    fun recalibrate() {
        calibrated = false
    }

    fun close() {
        runCatching { landmarker?.close() }
    }
}
