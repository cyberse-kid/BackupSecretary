package com.clickwise.backupsecretary.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.clickwise.backupsecretary.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Cielo estrellado: degradado azul + estrellas fijas (semilla fija) con titileo suave. */
class StarfieldView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

    private val density = resources.displayMetrics.density
    private val stars = Random(42).let { rnd ->
        List(110) {
            // Pocas estrellas grandes, muchas pequeñas
            val big = rnd.nextFloat() < 0.12f
            Star(rnd.nextFloat(), rnd.nextFloat(),
                (if (big) 1.4f + rnd.nextFloat() * 0.9f else 0.5f + rnd.nextFloat() * 0.7f) * density,
                rnd.nextFloat())
        }
    }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.star) }
    private val skyPaint = Paint()
    private var t = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 5000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            context.getColor(R.color.sky_top), context.getColor(R.color.sky_bottom),
            Shader.TileMode.CLAMP
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Con ANIMATOR_DURATION_SCALE=0 no se anima: las estrellas quedan estáticas
        if (ValueAnimator.areAnimatorsEnabled()) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)
        for (s in stars) {
            val twinkle = 0.5f + 0.5f * sin(2.0 * PI * (t + s.phase)).toFloat()
            starPaint.alpha = (255 * (0.35f + 0.65f * twinkle)).toInt()
            canvas.drawCircle(s.x * width, s.y * height, s.r, starPaint)
        }
    }
}
