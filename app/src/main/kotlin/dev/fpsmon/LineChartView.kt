package dev.fpsmon

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.View

class LineChartView(c: Context) : View(c) {
    private var t = LongArray(0)
    private var v = FloatArray(0)
    private val d = resources.displayMetrics.density
    private val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    private val accent = TypedValue()
        .also { c.theme.resolveAttribute(android.R.attr.colorAccent, it, true) }.data
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent; style = Paint.Style.STROKE; strokeWidth = 2 * d; strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; alpha = 40 }
    private val grid = Paint().apply { color = if (dark) 0x33FFFFFF else 0x33000000; strokeWidth = 1f }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) Color.LTGRAY else Color.DKGRAY; textSize = 11 * d
    }

    fun set(t: LongArray, v: FloatArray) { this.t = t; this.v = v; invalidate() }

    override fun onDraw(cv: Canvas) {
        if (v.size < 2) return
        val l = 36 * d; val r = width - 8 * d; val top = 8 * d; val bot = height - 20 * d
        val max = Math.ceil(v.max() / 30.0).toInt().coerceAtLeast(2) * 30f
        for (i in 0..4) {
            val y = bot - (bot - top) * i / 4
            cv.drawLine(l, y, r, y, grid)
            cv.drawText("%.0f".format(max * i / 4), 0f, y + 4 * d, txt)
        }
        val t0 = t.first()
        val span = (t.last() - t0).coerceAtLeast(1)
        fun px(i: Int) = l + (r - l) * (t[i] - t0) / span
        fun py(i: Int) = bot - (bot - top) * v[i] / max
        val p = Path().apply {
            moveTo(px(0), py(0))
            for (i in 1 until v.size) {
                val m = (px(i - 1) + px(i)) / 2
                cubicTo(m, py(i - 1), m, py(i), px(i), py(i))
            }
        }
        val a = Path(p).apply { lineTo(r, bot); lineTo(l, bot); close() }
        cv.drawPath(a, fill)
        cv.drawPath(p, line)
        cv.drawText("%.0f s".format(span / 1000f), r - 40 * d, height - 4 * d, txt)
    }
}