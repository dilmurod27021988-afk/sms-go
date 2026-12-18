package uz.smsgo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

class DonutView(c: Context) : View(c) {
    var vals = floatArrayOf(0f, 0f, 0f, 0f)
    var center = "0%"
    var track = 0xFF1E293B.toInt()
    var textColor = 0xFFFFFFFF.toInt()
    private val colors = intArrayOf(0xFF10B981.toInt(), 0xFFEF4444.toInt(), 0xFF64748B.toInt(), 0xFFF59E0B.toInt())
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val s = minOf(w, height.toFloat())
        val sw = s * 0.13f
        p.strokeWidth = sw
        val left = (w - s) / 2 + sw / 2
        val rect = RectF(left, sw / 2, left + s - sw, s - sw / 2)
        p.color = track
        cv.drawArc(rect, 0f, 360f, false, p)
        val total = vals.sum()
        if (total > 0f) {
            var a = -90f
            for (i in vals.indices) {
                val sweep = vals[i] / total * 360f
                if (sweep > 0f) { p.color = colors[i]; cv.drawArc(rect, a, sweep, false, p) }
                a += sweep
            }
        }
        tp.color = textColor
        tp.textSize = s * 0.22f
        cv.drawText(center, w / 2, s / 2 + tp.textSize / 3, tp)
    }
}

class BarView(c: Context) : View(c) {
    var vals = IntArray(7)
    var labels = Array(7) { "" }
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val labelH = 20 * d
        val topH = 16 * d
        val max = maxOf(vals.maxOrNull() ?: 0, 1)
        val slot = w / vals.size
        val bw = slot * 0.5f
        tp.textSize = 11 * d
        for (i in vals.indices) {
            val today = i == vals.size - 1
            val cx = slot * i + slot / 2
            val avail = h - labelH - topH
            val bh = if (vals[i] == 0) 3 * d else maxOf(avail * vals[i] / max, 3 * d)
            val top = h - labelH - bh
            bp.color = if (vals[i] == 0) 0xFFE2E8F0.toInt() else if (today) 0xFF10B981.toInt() else 0xFFA7F3D0.toInt()
            cv.drawRoundRect(RectF(cx - bw / 2, top, cx + bw / 2, h - labelH), 4 * d, 4 * d, bp)
            tp.typeface = if (today) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            tp.color = if (today) 0xFF0F172A.toInt() else 0xFF64748B.toInt()
            cv.drawText(labels[i], cx, h - 5 * d, tp)
            if (vals[i] > 0) {
                tp.typeface = Typeface.DEFAULT
                tp.color = 0xFF0F172A.toInt()
                cv.drawText(vals[i].toString(), cx, top - 3 * d, tp)
            }
        }
    }
}
