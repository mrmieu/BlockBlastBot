package com.blockbot.app.bot

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * Floating Start/Stop pill rendered via TYPE_ACCESSIBILITY_OVERLAY so zero extra overlay
 * permissions are needed. Draggable vertically/horizontally to stay out of the board.
 */
class FloatingOverlayController(
    private val service: AccessibilityService,
    private val onToggleRun: () -> Unit
) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rootView: LinearLayout? = null
    private var dotView: View? = null
    private var labelView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        mainHandler.post {
            if (rootView != null) return@post

            val dp = { v: Float ->
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, v, service.resources.displayMetrics
                ).toInt()
            }

            val container = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14f), dp(9f), dp(16f), dp(9f))
                elevation = dp(8f).toFloat()
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(999f).toFloat()
                    setColor(Color.parseColor("#E6111318"))
                    setStroke(dp(1f), Color.parseColor("#33FFFFFF"))
                }
            }

            val dot = View(service).apply {
                layoutParams = LinearLayout.LayoutParams(dp(9f), dp(9f)).apply {
                    marginEnd = dp(8f)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#3B82F6"))
                }
            }

            val label = TextView(service).apply {
                text = "Bắt đầu"
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }

            container.addView(dot)
            container.addView(label)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = dp(16f)
                y = dp(92f)
            }

            var downX = 0f
            var downY = 0f
            var startParamX = 0
            var startParamY = 0
            var dragged = false

            container.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startParamX = params.x
                        startParamY = params.y
                        dragged = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        if (abs(dx) > 10 || abs(dy) > 10) dragged = true
                        if (dragged) {
                            params.x = (startParamX - dx).toInt().coerceAtLeast(0)
                            params.y = (startParamY + dy).toInt().coerceAtLeast(0)
                            runCatching { wm.updateViewLayout(container, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!dragged) onToggleRun()
                        true
                    }
                    else -> false
                }
            }

            runCatching {
                wm.addView(container, params)
                rootView = container
                dotView = dot
                labelView = label
                layoutParams = params
            }
        }
    }

    fun updateState(isRunning: Boolean, status: BotStatus) {
        mainHandler.post {
            val label = labelView ?: return@post
            val dotBg = dotView?.background as? GradientDrawable ?: return@post
            if (isRunning) {
                label.text = "Dừng • ${status.labelVi}"
                val color = when (status) {
                    BotStatus.THINKING -> Color.parseColor("#F59E0B")
                    BotStatus.PLACING -> Color.parseColor("#10B981")
                    BotStatus.VERIFYING -> Color.parseColor("#38BDF8")
                    else -> Color.parseColor("#EF4444")
                }
                dotBg.setColor(color)
            } else {
                label.text = when (status) {
                    BotStatus.STOPPED_MISMATCH -> "Lệch • Chạy lại"
                    BotStatus.STOPPED_GAME_OVER -> "Hết nước • Chạy lại"
                    else -> "Bắt đầu"
                }
                dotBg.setColor(
                    if (status == BotStatus.STOPPED_MISMATCH) Color.parseColor("#EF4444")
                    else Color.parseColor("#3B82F6")
                )
            }
        }
    }

    fun remove() {
        mainHandler.post {
            rootView?.let { v ->
                runCatching { wm.removeView(v) }
            }
            rootView = null
            dotView = null
            labelView = null
            layoutParams = null
        }
    }
}
