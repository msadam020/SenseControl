package com.sensecontrol.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.sensecontrol.app.core.ControlHub
import com.sensecontrol.app.core.InputSource
import kotlin.math.abs

/**
 * Renders the system-wide floating pointer cursor (with dwell progress ring)
 * and a compact draggable Pause/Resume status pill inside the AccessibilityService.
 */
class FloatingOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cursorView: CursorDotView? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private var statusPill: TextView? = null
    private var pillParams: WindowManager.LayoutParams? = null

    private var isShowing = false
    private var screenW = 1080
    private var screenH = 2400

    fun show() {
        mainHandler.post {
            updateScreenSize()
            if (isShowing) return@post
            isShowing = true
            addCursorView()
            addStatusPill()
        }
    }

    fun hide() {
        mainHandler.post {
            if (!isShowing) return@post
            isShowing = false
            cursorView?.let { runCatching { windowManager.removeView(it) } }
            statusPill?.let { runCatching { windowManager.removeView(it) } }
            cursorView = null
            statusPill = null
        }
    }

    fun updateCursor(
        normX: Float,
        normY: Float,
        dwellProgress: Float,
        source: InputSource,
        paused: Boolean,
        visible: Boolean
    ) {
        mainHandler.post {
            val view = cursorView ?: return@post
            val params = cursorParams ?: return@post
            view.visibility = if (visible) View.VISIBLE else View.GONE
            if (!visible) return@post

            updateScreenSize()
            val half = view.sizePx / 2
            params.x = (normX.coerceIn(0f, 1f) * screenW).toInt() - half
            params.y = (normY.coerceIn(0f, 1f) * screenH).toInt() - half
            view.updateState(dwellProgress, source, paused)
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    fun flashTap() {
        mainHandler.post {
            cursorView?.triggerTapRipple()
        }
    }

    fun updatePill(text: String, paused: Boolean) {
        mainHandler.post {
            val pill = statusPill ?: return@post
            pill.text = text
            val bg = pill.background as? GradientDrawable ?: return@post
            if (paused) {
                bg.setColor(Color.parseColor("#E678350F"))
                bg.setStroke(dp(1.5f), Color.parseColor("#FBBF24"))
            } else {
                bg.setColor(Color.parseColor("#E00F172A"))
                bg.setStroke(dp(1.5f), Color.parseColor("#38BDF8"))
            }
        }
    }

    private fun updateScreenSize() {
        val metrics = context.resources.displayMetrics
        screenW = metrics.widthPixels.coerceAtLeast(1)
        screenH = metrics.heightPixels.coerceAtLeast(1)
    }

    private fun addCursorView() {
        val size = dp(48f)
        val view = CursorDotView(context, size)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW / 2 - size / 2
            y = screenH / 2 - size / 2
        }
        runCatching {
            windowManager.addView(view, params)
            cursorView = view
            cursorParams = params
        }
    }

    private fun addStatusPill() {
        val pill = TextView(context).apply {
            text = "SenseControl Active"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20f).toFloat()
                setColor(Color.parseColor("#E00F172A"))
                setStroke(dp(1.5f), Color.parseColor("#38BDF8"))
            }
            elevation = dp(6f).toFloat()
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(42f)
        }

        // Draggable pill with quick tap to toggle Pause/Resume
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = startX + dx
                    params.y = (startY + dy).coerceAtLeast(dp(16f))
                    runCatching { windowManager.updateViewLayout(pill, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val nextPaused = !ControlHub.status.value.isPaused
                        ControlHub.setPaused(nextPaused, InputSource.NONE)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(pill, params)
            statusPill = pill
            pillParams = params
        }
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()
    }

    private class CursorDotView(context: Context, val sizePx: Int) : View(context) {
        private var dwell = 0f
        private var source = InputSource.NONE
        private var paused = false
        private var tapFlash = false

        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.parseColor("#6638BDF8")
        }
        private val dwellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#22D3EE")
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#38BDF8")
        }
        private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val arcBounds = RectF()

        fun updateState(dwellProgress: Float, activeSource: InputSource, isPaused: Boolean) {
            dwell = dwellProgress
            source = activeSource
            paused = isPaused
            invalidate()
        }

        fun triggerTapRipple() {
            tapFlash = true
            invalidate()
            postDelayed({
                tapFlash = false
                invalidate()
            }, 180L)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val accent = when {
                paused -> Color.parseColor("#FBBF24")
                tapFlash -> Color.parseColor("#34D399")
                source == InputSource.HAND -> Color.parseColor("#A78BFA")
                else -> Color.parseColor("#38BDF8")
            }

            outerRingPaint.color = Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent))
            dotPaint.color = accent
            dwellPaint.color = accent

            val ringRadius = (sizePx / 2f) - 8f
            canvas.drawCircle(cx, cy, if (tapFlash) ringRadius + 2f else ringRadius * 0.72f, outerRingPaint)

            if (dwell > 0.02f && !paused) {
                arcBounds.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
                canvas.drawArc(arcBounds, -90f, dwell * 360f, false, dwellPaint)
            }

            canvas.drawCircle(cx, cy, if (tapFlash) 14f else 11f, dotPaint)
            canvas.drawCircle(cx, cy, 4.5f, centerPaint)
        }
    }
}
