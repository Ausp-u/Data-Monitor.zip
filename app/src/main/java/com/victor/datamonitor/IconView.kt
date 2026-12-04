package com.victor.datamonitor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** type 0 = up/down arrows, 1 = gauge, 2 = clock, 3 = settings gear */
class IconView(ctx: Context, private val type: Int) : View(ctx) {
    var color: Int = Color.WHITE
        set(v) { field = v; invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.1f
        when (type) {
            0 -> {
                val x1 = s * 0.3f
                val x2 = s * 0.7f
                c.drawLine(x1, s * 0.85f, x1, s * 0.18f, p)
                path.reset()
                path.moveTo(x1 - s * 0.17f, s * 0.36f)
                path.lineTo(x1, s * 0.18f)
                path.lineTo(x1 + s * 0.17f, s * 0.36f)
                c.drawPath(path, p)
                c.drawLine(x2, s * 0.15f, x2, s * 0.82f, p)
                path.reset()
                path.moveTo(x2 - s * 0.17f, s * 0.64f)
                path.lineTo(x2, s * 0.82f)
                path.lineTo(x2 + s * 0.17f, s * 0.64f)
                c.drawPath(path, p)
            }
            1 -> {
                c.drawArc(RectF(s * 0.08f, s * 0.2f, s * 0.92f, s * 1.04f), 180f, 180f, false, p)
                c.drawLine(s * 0.5f, s * 0.62f, s * 0.72f, s * 0.36f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(s * 0.5f, s * 0.62f, s * 0.09f, p)
            }
            2 -> {
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.4f, p)
                c.drawLine(s * 0.5f, s * 0.5f, s * 0.5f, s * 0.26f, p)
                c.drawLine(s * 0.5f, s * 0.5f, s * 0.68f, s * 0.6f, p)
            }
            4 -> {
                c.drawArc(RectF(s * 0.25f, s * 0.12f, s * 0.75f, s * 0.62f), 180f, 180f, false, p)
                c.drawLine(s * 0.25f, s * 0.37f, s * 0.25f, s * 0.68f, p)
                c.drawLine(s * 0.75f, s * 0.37f, s * 0.75f, s * 0.68f, p)
                c.drawLine(s * 0.12f, s * 0.74f, s * 0.88f, s * 0.74f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(s * 0.5f, s * 0.88f, s * 0.07f, p)
            }
            5 -> {
                c.drawLine(s * 0.28f, s * 0.16f, s * 0.72f, s * 0.16f, p)
                c.drawLine(s * 0.28f, s * 0.84f, s * 0.72f, s * 0.84f, p)
                c.drawLine(s * 0.32f, s * 0.16f, s * 0.68f, s * 0.84f, p)
                c.drawLine(s * 0.68f, s * 0.16f, s * 0.32f, s * 0.84f, p)
            }
            else -> {
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.16f, p)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val dx = Math.cos(a).toFloat()
                    val dy = Math.sin(a).toFloat()
                    c.drawLine(
                        s * 0.5f + dx * s * 0.28f, s * 0.5f + dy * s * 0.28f,
                        s * 0.5f + dx * s * 0.43f, s * 0.5f + dy * s * 0.43f, p
                    )
                }
            }
        }
    }
}
