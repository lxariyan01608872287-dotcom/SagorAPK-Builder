package com.rajiya.ai.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Toast
import com.rajiya.ai.MainActivity
import com.rajiya.ai.audio.LiveVoiceForegroundService
import kotlin.math.abs
import kotlin.math.sin

class FloatingOrbService : Service() {

    private var windowManager: WindowManager? = null
    private var orbView: JarvisFloatingOrbView? = null
    private lateinit var layoutParams: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val density = resources.displayMetrics.density
        val orbPx = (66 * density).toInt()

        layoutParams = WindowManager.LayoutParams(
            orbPx,
            orbPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - orbPx - (18 * density).toInt())
            y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
        }

        val view = JarvisFloatingOrbView(this)
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var moved = false
        var downTime = 0L

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    moved = false
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    layoutParams.x = initialX + dx
                    layoutParams.y = initialY + dy
                    try {
                        windowManager?.updateViewLayout(view, layoutParams)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val heldMs = System.currentTimeMillis() - downTime
                    if (!moved && heldMs >= 650L) {
                        Toast.makeText(this, "SAGOR Floating Orb closed", Toast.LENGTH_SHORT).show()
                        stopSelf()
                    } else if (!moved) {
                        val launchIntent = Intent(this, MainActivity::class.java).apply {
                            putExtra(MainActivity.EXTRA_LAUNCH_DESTINATION, MainActivity.DEST_VOICE)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        startActivity(launchIntent)
                    }
                    true
                }
                else -> false
            }
        }

        orbView = view
        windowManager?.addView(view, layoutParams)
        isRunning = true
    }

    override fun onDestroy() {
        isRunning = false
        orbView?.let { view ->
            view.stopAnimation()
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        orbView = null
        super.onDestroy()
    }

    private class JarvisFloatingOrbView(context: Context) : View(context) {
        private val outerArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val innerArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#2979FF")
        }
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerRect = RectF()
        private val innerRect = RectF()

        private var phase = 0f
        private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 6000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                phase = anim.animatedValue as Float
                invalidate()
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (!animator.isStarted) {
                animator.start()
            }
        }

        override fun onDetachedFromWindow() {
            stopAnimation()
            super.onDetachedFromWindow()
        }

        fun stopAnimation() {
            animator.cancel()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f - 4f

            val isVoiceActive = LiveVoiceForegroundService.isRunning
            val isListeningNow = isListening || isVoiceActive
            val primaryColor = if (isListeningNow) Color.parseColor("#FF1744") else Color.parseColor("#00E676")
            val secondaryColor = if (isListeningNow) Color.parseColor("#FF5252") else Color.parseColor("#00BFA5")
            val deepCore = if (isListeningNow) Color.parseColor("#3B0610") else Color.parseColor("#0A162B")

            val pulseAmp = if (isVoiceActive) 0.13f else 0.09f
            val pulse = 0.90f + pulseAmp * sin(Math.toRadians((phase * 2f).toDouble())).toFloat()

            // Outer soft ambient glow
            haloPaint.shader = RadialGradient(
                cx,
                cy,
                r,
                intArrayOf(
                    Color.argb(115, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, haloPaint)

            // Outer rotating segmented HUD arcs
            val outerR = r * 0.86f
            outerArcPaint.strokeWidth = r * 0.085f
            outerArcPaint.color = primaryColor
            outerRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
            for (i in 0 until 3) {
                canvas.drawArc(outerRect, phase + i * 120f, 76f, false, outerArcPaint)
            }

            // Inner counter-rotating HUD arcs
            val innerR = r * 0.68f
            innerArcPaint.strokeWidth = r * 0.07f
            innerArcPaint.color = secondaryColor
            innerRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
            for (i in 0 until 3) {
                canvas.drawArc(innerRect, -phase * 1.4f + i * 120f, 60f, false, innerArcPaint)
            }

            // Glowing animated energy core
            val coreR = r * 0.48f * pulse
            corePaint.shader = RadialGradient(
                cx,
                cy,
                coreR,
                intArrayOf(Color.WHITE, primaryColor, secondaryColor, deepCore),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, coreR, corePaint)
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var isListening: Boolean = false

        fun start(context: Context) {
            context.startService(Intent(context, FloatingOrbService::class.java))
        }

        fun stop(context: Context) {
            isRunning = false
            context.stopService(Intent(context, FloatingOrbService::class.java))
        }
    }
}
