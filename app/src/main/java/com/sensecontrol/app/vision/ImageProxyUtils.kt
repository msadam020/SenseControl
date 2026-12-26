package com.sensecontrol.app.vision

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

/**
 * Converts CameraX RGBA_8888 ImageProxy frames into a mirrored upright Bitmap
 * suitable for front-camera MediaPipe landmarker inference.
 */
object ImageProxyUtils {

    fun toMirroredBitmap(imageProxy: ImageProxy): Bitmap {
        val raw = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()

        // Scale down slightly to keep CPU & battery usage low while preserving landmark accuracy
        val targetWidth = 320f
        val scale = if (raw.width > targetWidth) targetWidth / raw.width else 1f

        val matrix = Matrix().apply {
            if (rotation != 0f) {
                postRotate(rotation)
            }
            // Mirror horizontally for natural front-camera cursor direction
            postScale(-scale, scale)
        }

        val transformed = Bitmap.createBitmap(
            raw, 0, 0, raw.width, raw.height, matrix, true
        )
        if (transformed !== raw) {
            raw.recycle()
        }
        return transformed
    }
}
