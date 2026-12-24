package com.sohaibdz.bpultimate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

class PoolTableView(context: Context) : View(context) {
    enum class Mode { DIRECT, BANK }
    data class Metrics(val angle: Double, val distance: Double)

    var mode = Mode.DIRECT
        private set
    var onMetricsChanged: (() -> Unit)? = null

    private val felt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF126447.toInt() }
    private val rail = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF51331F.toInt() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF37A5FF.toInt(); strokeWidth = 3.5f; style = Paint.Style.STROKE
    }
    private val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAAFFFFFF.toInt(); strokeWidth = 2f; style = Paint.Style.STROKE
    }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F7FA.toInt() }
    private val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE34D5B.toInt() }
    private val pocket = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF07110D.toInt() }
    private val cue = floatArrayOf(.28f, .52f)
    private val objectBall = floatArrayOf(.70f, .42f)
    private var active = 0
    private var radius = 15f
    private var table = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 12f
        table = RectF(pad, pad, width - pad, height - pad)
        radius = min(table.width() * .035f, table.height() * .075f).coerceAtLeast(10f)
        canvas.drawRoundRect(table, 18f, 18f, rail)
        val inner = RectF(table.left + 15, table.top + 15, table.right - 15, table.bottom - 15)
        canvas.drawRoundRect(inner, 10f, 10f, felt)
        val pr = radius * 1.5f
        val points = arrayOf(
            inner.left to inner.top, inner.centerX() to inner.top, inner.right to inner.top,
            inner.left to inner.bottom, inner.centerX() to inner.bottom, inner.right to inner.bottom
        )
        points.forEach { canvas.drawCircle(it.first, it.second, pr, pocket) }

        val c = point(cue)
        val o = point(objectBall)
        if (mode == Mode.DIRECT) {
            canvas.drawLine(c.x, c.y, o.x, o.y, line)
            val dx = o.x - c.x
            val dy = o.y - c.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            canvas.drawLine(o.x, o.y, o.x + ux * table.width() * .22f,
                o.y + uy * table.width() * .22f, dashed)
        } else {
            val hitX = if (o.x > c.x) table.right - 25f else table.left + 25f
            val t = ((hitX - c.x) / (o.x - c.x).coerceAtLeast(0.001f)).coerceIn(0f, 2f)
            val hitY = (c.y + (o.y - c.y) * t).coerceIn(table.top + 25f, table.bottom - 25f)
            canvas.drawLine(c.x, c.y, hitX, hitY, line)
            canvas.drawLine(hitX, hitY, o.x, o.y, dashed)
            canvas.drawCircle(hitX, hitY, 5f, white)
        }
        canvas.drawCircle(c.x, c.y, radius, white)
        canvas.drawCircle(o.x, o.y, radius, red)
    }

    private fun point(p: FloatArray) = android.graphics.PointF(
        table.left + p[0] * table.width(), table.top + p[1] * table.height()
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val c = point(cue); val o = point(objectBall)
                active = if (hypot(event.x - c.x, event.y - c.y) <
                    hypot(event.x - o.x, event.y - o.y)) 1 else 2
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (table.width() <= 0 || table.height() <= 0) return true
                val x = ((event.x - table.left) / table.width()).coerceIn(.06f, .94f)
                val y = ((event.y - table.top) / table.height()).coerceIn(.08f, .92f)
                if (active == 1) { cue[0] = x; cue[1] = y }
                if (active == 2) { objectBall[0] = x; objectBall[1] = y }
                invalidate()
                onMetricsChanged?.invoke()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active = 0
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun setMode(value: Mode) { mode = value; invalidate() }
    fun reset() {
        cue[0] = .28f; cue[1] = .52f
        objectBall[0] = .70f; objectBall[1] = .42f
        mode = Mode.DIRECT
        invalidate()
        onMetricsChanged?.invoke()
    }
    fun metrics(): Pair<Double, Double> {
        val dx = (objectBall[0] - cue[0]).toDouble()
        val dy = (objectBall[1] - cue[1]).toDouble()
        val angle = Math.toDegrees(atan2(-dy, dx))
        val distance = hypot(dx, dy) * 100.0
        return Metrics(angle, distance).let { it.angle to it.distance }
    }
}
