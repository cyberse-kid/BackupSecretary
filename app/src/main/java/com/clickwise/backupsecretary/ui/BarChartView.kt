package com.clickwise.backupsecretary.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.clickwise.backupsecretary.R
import com.clickwise.backupsecretary.model.DailyPoint

/** Barras agrupadas por día: mensajes (acento) y leads (verde), con etiquetas de fecha espaciadas. */
class BarChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val dp = resources.displayMetrics.density
    private var data = emptyList<DailyPoint>()
    private val rect = RectF()

    private val msgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.accent) }
    private val leadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.status_ok) }
    private val gridPaint = Paint().apply {
        color = context.getColor(R.color.surface_stroke)
        strokeWidth = dp
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 10 * dp
        textAlign = Paint.Align.CENTER
    }

    fun setData(points: List<DailyPoint>) {
        data = points
        contentDescription = chartSummary(points)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return
        val labelH = 18 * dp
        val top = 4 * dp
        val bottom = height - labelH
        val chartH = bottom - top
        val max = chartMax(data)
        canvas.drawLine(0f, bottom, width.toFloat(), bottom, gridPaint)

        val slot = width.toFloat() / data.size
        val gap = (slot * 0.2f).coerceAtMost(6 * dp)
        val barW = (slot - gap) / 2f
        val radius = minOf(barW / 2f, 4 * dp)
        val step = labelStep(data.size, (width / (40 * dp)).toInt())

        data.forEachIndexed { i, p ->
            val x0 = i * slot + gap / 2f
            bar(canvas, x0, barW, bottom, chartH * p.messages / max, radius, msgPaint)
            bar(canvas, x0 + barW, barW, bottom, chartH * p.leads / max, radius, leadPaint)
            if (i % step == 0) {
                val label = dateLabel(p.date)
                val half = textPaint.measureText(label) / 2 // que la primera y la última fecha no salgan cortadas
                canvas.drawText(label, (i * slot + slot / 2f).coerceIn(half, maxOf(half, width - half)), height - 4 * dp, textPaint)
            }
        }
    }

    private fun bar(c: Canvas, x: Float, w: Float, bottom: Float, h: Float, r: Float, paint: Paint) {
        if (h <= 0f) return
        rect.set(x, bottom - h, x + w, bottom)
        c.drawRoundRect(rect, r, r, paint)
    }
}
