package com.aigaming.agent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

class GlyphView(c: Context, private val kind: String, private val tint: Int = Color.WHITE) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat(); val cx = width / 2f; val cy = height / 2f
        p.color = tint; p.style = Paint.Style.FILL; p.strokeWidth = s * 0.09f; p.strokeCap = Paint.Cap.ROUND
        when (kind) {
            "play" -> canvas.drawPath(Path().apply {
                moveTo(cx - s * 0.12f, cy - s * 0.22f); lineTo(cx + s * 0.24f, cy); lineTo(cx - s * 0.12f, cy + s * 0.22f); close() }, p)
            "pause" -> {
                canvas.drawRoundRect(cx - s * 0.2f, cy - s * 0.22f, cx - s * 0.05f, cy + s * 0.22f, 4f, 4f, p)
                canvas.drawRoundRect(cx + s * 0.05f, cy - s * 0.22f, cx + s * 0.2f, cy + s * 0.22f, 4f, 4f, p)
            }
            "stop" -> canvas.drawRoundRect(cx - s * 0.2f, cy - s * 0.2f, cx + s * 0.2f, cy + s * 0.2f, s * 0.05f, s * 0.05f, p)
            "send" -> canvas.drawPath(Path().apply {
                moveTo(cx - s * 0.24f, cy - s * 0.22f); lineTo(cx + s * 0.28f, cy); lineTo(cx - s * 0.24f, cy + s * 0.22f)
                lineTo(cx - s * 0.12f, cy); close() }, p)
            "min" -> { p.style = Paint.Style.STROKE; canvas.drawLine(cx - s * 0.2f, cy, cx + s * 0.2f, cy, p) }
            "mic" -> {
                canvas.drawRoundRect(cx - s * 0.09f, cy - s * 0.26f, cx + s * 0.09f, cy + s * 0.05f, s * 0.09f, s * 0.09f, p)
                p.style = Paint.Style.STROKE
                canvas.drawArc(RectF(cx - s * 0.17f, cy - s * 0.12f, cx + s * 0.17f, cy + s * 0.2f), 0f, 180f, false, p)
                canvas.drawLine(cx, cy + s * 0.2f, cx, cy + s * 0.27f, p)
            }
            "spark" -> {
                val r = s * 0.3f
                canvas.drawPath(Path().apply {
                    moveTo(cx, cy - r); quadTo(cx, cy, cx + r, cy); quadTo(cx, cy, cx, cy + r)
                    quadTo(cx, cy, cx - r, cy); quadTo(cx, cy, cx, cy - r); close() }, p)
            }
        }
    }
}
