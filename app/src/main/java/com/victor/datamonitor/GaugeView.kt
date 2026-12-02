package com.victor.datamonitor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

class GaugeView(ctx: Context) : View(ctx) {
    var percent = 0
    var arcColor = Color.parseColor("#1E88E5")
    var big = ""
    var small = ""
    var trackColor = Color.parseColor("#E8EDF3")
    var subColor = Color.parseColor("#6B7280")

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#E8EDF3")
        strokeCap = Paint.Cap.ROUND
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.parseColor("#6B7280")
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val s = minOf(w, height.toFloat())
        val stroke = s * 0.085f
        track.strokeWidth = stroke
        track.color = trackColor
        smallPaint.color = subColor
        arc.strokeWidth = stroke
        arc.color = arcColor
        val pad = stroke
        val left = (w - s) / 2f
        val rect = RectF(left + pad, pad, left + s - pad, s - pad)
        c.drawArc(rect, 135f, 270f, false, track)
        val sweep = 270f * percent.coerceIn(0, 100) / 100f
        if (sweep > 0f) c.drawArc(rect, 135f, sweep, false, arc)

        bigPaint.color = arcColor
        bigPaint.textSize = s * 0.22f
        smallPaint.textSize = s * 0.075f
        val cy = s / 2f
        c.drawText(big, w / 2f, cy + s * 0.05f, bigPaint)
        c.drawText(small, w / 2f, cy + s * 0.05f + s * 0.12f, smallPaint)
    }
}
