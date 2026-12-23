package com.clickwise.backupsecretary.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.PathParser
import com.clickwise.backupsecretary.R

/** Bit, la mascota: flota y pestañea solo; cada toque alterna guiño, giro y salto. */
class BitView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    // Mismo dibujo que drawable/ic_logo, en partes para poder animarlas (lienzo de 256)
    private val body = path("M204.20 107.33A97 10 -22 0 1 62.05 165.65A78 78 0 1 1 204.20 107.33ZM203.83 142.25A131 44 -22 0 1 87.47 190.64A78 78 0 0 0 203.83 142.25Z", 0xFF8B7BFF)
    private val ring = path("M241.51 87.46A122 35 -22 1 1 42.25 138.70A87 87 0 0 0 45.86 152.66A106 19 -22 1 0 226.47 92.93A8 8 0 0 1 241.51 87.46ZM196.14 82.55A15 15 0 1 1 226.14 82.55A15 15 0 1 1 196.14 82.55Z", 0xFF4DE3FF)
    private val leftEye = path("M92 82.0A10.0 10.0 0 0 1 112 82.0V104.0A10.0 10.0 0 0 1 92 104.0Z", 0xFFF1F6FF)
    private val rightEye = path("M134 82.0A10.0 10.0 0 0 1 154 82.0V104.0A10.0 10.0 0 0 1 134 104.0Z", 0xFFF1F6FF)

    private var leftOpen = 1f
    private var rightOpen = 1f
    private var drift = 0f
    private var next = 0

    private val floating = ValueAnimator.ofFloat(-1f, 1f).apply {
        duration = 1800
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener { drift = it.animatedValue as Float; invalidate() }
    }
    private val blinking = object : Runnable {
        override fun run() {
            closeEyes(200) { leftOpen = it; rightOpen = it }
            postDelayed(this, 4000)
        }
    }

    init {
        contentDescription = context.getString(R.string.bit_description)
        setOnClickListener { play() }
    }

    private fun play() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        animate().cancel()
        rotation = 0f
        translationY = 0f
        when (next++ % 3) {
            0 -> {
                closeEyes(700) { rightOpen = it }
                animate().rotation(10f).setDuration(250).withEndAction { animate().rotation(0f).setDuration(350) }
            }
            1 -> animate().rotation(360f).setDuration(800).withEndAction { rotation = 0f }
            else -> animate().translationY(-height * 0.16f).setDuration(180)
                .withEndAction { animate().translationY(0f).setDuration(260) }
        }
    }

    private fun closeEyes(ms: Long, set: (Float) -> Unit) = ValueAnimator.ofFloat(1f, 0.12f, 0.12f, 1f).apply {
        duration = ms
        addUpdateListener { set(it.animatedValue as Float); invalidate() }
    }.start()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled()) return
        floating.start()
        postDelayed(blinking, 2500)
    }

    override fun onDetachedFromWindow() {
        floating.cancel()
        removeCallbacks(blinking)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.scale(width / 256f, height / 256f)
        canvas.translate(0f, drift * 6f)
        body.draw(canvas)
        leftEye.draw(canvas, leftOpen)
        rightEye.draw(canvas, rightOpen)
        ring.draw(canvas)
    }

    private class Part(val path: Path, val paint: Paint) {
        fun draw(canvas: Canvas, open: Float = 1f) {
            canvas.save()
            canvas.scale(1f, open, 128f, 93f) // 93: centro de los ojos
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }

    private fun path(data: String, argb: Long) = Part(
        PathParser.createPathFromPathData(data)!!, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb.toInt() }
    )
}
