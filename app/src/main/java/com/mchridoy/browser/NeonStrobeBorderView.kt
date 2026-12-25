package com.mchridoy.browser

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class NeonStrobeBorderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f * resources.displayMetrics.density
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 18f * resources.displayMetrics.density
        maskFilter = BlurMaskFilter(12f * resources.displayMetrics.density, BlurMaskFilter.Blur.NORMAL)
    }

    private val rect = RectF()
    private var angle = 0f
    private var isRunning = false

    private val colors = intArrayOf(
        Color.parseColor("#FF0040"), // Police Red
        Color.parseColor("#00E5FF"), // Cyan
        Color.parseColor("#2979FF"), // Police Blue
        Color.parseColor("#D500F9"), // Disco Purple
        Color.parseColor("#FF0040")  // Loop Red
    )

    private val animator = object : Runnable {
        override fun run() {
            if (!isRunning) return
            angle = (angle + 4f) % 360f
            invalidate()
            postDelayed(this, 30L)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 4f * resources.displayMetrics.density
        rect.set(pad, pad, width - pad, height - pad)
        val radius = 16f * resources.displayMetrics.density

        val shader = SweepGradient(width / 2f, height / 2f, colors, null)
        val matrix = Matrix()
        matrix.setRotate(angle, width / 2f, height / 2f)
        shader.setLocalMatrix(matrix)

        glowPaint.shader = shader
        borderPaint.shader = shader

        canvas.drawRoundRect(rect, radius, radius, glowPaint)
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }

    fun startAnimation() {
        if (isRunning) return
        isRunning = true
        post(animator)
    }

    fun stopAnimation() {
        isRunning = false
        removeCallbacks(animator)
    }
}

class StarSparkleOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Star(var x: Float, var y: Float, var phase: Float, var speed: Float, var size: Float)

    private val stars = List(18) {
        Star(
            x = Random.nextFloat(),
            y = Random.nextFloat(),
            phase = Random.nextFloat() * 6.28f,
            speed = 0.08f + Random.nextFloat() * 0.12f,
            size = 4f + Random.nextFloat() * 5f
        )
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private var isRunning = false
    private val animator = object : Runnable {
        override fun run() {
            if (!isRunning) return
            stars.forEach { it.phase += it.speed }
            invalidate()
            postDelayed(this, 40L)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        stars.forEach { s ->
            val alpha = ((sin(s.phase.toDouble()) + 1.0) / 2.0 * 220).toInt().coerceIn(0, 255)
            paint.alpha = alpha
            val cx = s.x * width
            val cy = s.y * height
            val r = s.size * density

            // Draw tiny 4-point diamond star
            val path = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r * 0.28f, cy - r * 0.28f)
                lineTo(cx + r, cy)
                lineTo(cx + r * 0.28f, cy + r * 0.28f)
                lineTo(cx, cy + r)
                lineTo(cx - r * 0.28f, cy + r * 0.28f)
                lineTo(cx - r, cy)
                lineTo(cx - r * 0.28f, cy - r * 0.28f)
                close()
            }
            canvas.drawPath(path, paint)
        }
    }

    fun startAnimation() {
        if (isRunning) return
        isRunning = true
        post(animator)
    }

    fun stopAnimation() {
        isRunning = false
        removeCallbacks(animator)
    }
}
