package com.victor.datamonitor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Curved wave edge that blends the header into the page background. */
class WaveView(
    ctx: Context,
    private val topColor: Int,
    private val bottomColor: Int,
    private val glowColor: Int
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    private fun wave(c: Canvas, w: Float, h: Float, base: Float, amp: Float, phase: Double, color: Int) {
        paint.color = color
        path.reset()
        path.moveTo(0f, h)
        val steps = 48
        for (i in 0..steps) {
            val x = w * i / steps
            val y = (h * base + h * amp * Math.sin(2.0 * Math.PI * i / steps + phase)).toFloat()
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        c.drawPath(path, paint)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = topColor
        c.drawRect(0f, 0f, w, h, paint)
        wave(c, w, h, 0.38f, 0.26f, 1.2, glowColor)
        wave(c, w, h, 0.62f, 0.22f, 0.0, bottomColor)
    }
}
