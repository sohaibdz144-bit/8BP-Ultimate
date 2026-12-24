package com.sohaibdz.bpultimate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/** Interactive offline-only practice table backed by PoolPhysicsEngine. */
class PracticeControllerView(context: Context) : View(context) {
    enum class ControlMode { HUMAN, AUTO }

    val engine = PoolPhysicsEngine()
    var controlMode = ControlMode.HUMAN
        private set
    var trackingEnabled = true
        private set
    var onStateChanged: (() -> Unit)? = null
    private val cloth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF116447.toInt() }
    private val wood = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF57351F.toInt() }
    private val pocketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF06110D.toInt() }
    private val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F8FC.toInt() }
    private val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF168BFF.toInt() }
    private val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF0B429.toInt() }
    private val eightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF151923.toInt() }
    private val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAA55C5FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.2f
    }
    private val aimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFBCE5FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFEAF4FF.toInt(); textSize = 28f
    }
    private val table = RectF()
    private var draggingCue = false
    private var aiming = false
    private var aimPoint: Vec2? = null
    private var lastFrame = 0L
    private var animationScheduled = false
    private val frameTask = object : Runnable {
        override fun run() {
            val now = System.nanoTime()
            if (lastFrame != 0L) engine.advance(((now-lastFrame)/1_000_000_000.0).coerceIn(0.0, 0.05))
            lastFrame = now
            invalidate()
            onStateChanged?.invoke()
            if (engine.isMoving()) postDelayed(this, 16) else {
                animationScheduled = false
                lastFrame = 0L
            }
        }
    }

    fun setControlMode(mode: ControlMode) {
        controlMode = mode
        onStateChanged?.invoke()
        invalidate()
    }

    fun toggleTracking(): Boolean {
        trackingEnabled = !trackingEnabled
        invalidate()
        onStateChanged?.invoke()
        return trackingEnabled
    }

    fun fireAutoShot(): ShotPlan? {
        if (controlMode != ControlMode.AUTO) return null
        val plan = engine.takeBestShot()
        if (plan != null) startAnimation()
        invalidate()
        onStateChanged?.invoke()
        return plan
    }

    fun resetPractice() {
        engine.reset()
        aimPoint = null
        lastFrame = 0L
        invalidate()
        onStateChanged?.invoke()
    }

    fun shootHuman(power: Double = 0.68): Boolean {
        if (controlMode != ControlMode.HUMAN) return false
        val direction = aimPoint ?: return false
        val ok = engine.shoot(direction, power)
        aimPoint = null
        if (ok) startAnimation()
        invalidate()
        onStateChanged?.invoke()
        return ok
    }

    private fun startAnimation() {
        if (!animationScheduled) {
            animationScheduled = true
            lastFrame = 0L
            post(frameTask)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val margin = dp(12f)
        table.set(margin, margin, width-margin, height-margin)
        val radius = min(table.width()*PoolPhysicsEngine.BALL_RADIUS.toFloat(),
            table.height()*PoolPhysicsEngine.BALL_RADIUS.toFloat()).coerceAtLeast(dp(7f))
        canvas.drawRoundRect(table, dp(15f), dp(15f), wood)
        val inner = RectF(table.left+dp(11f), table.top+dp(11f),
            table.right-dp(11f), table.bottom-dp(11f))
        canvas.drawRoundRect(inner, dp(9f), dp(9f), cloth)
        val pocketR = radius*1.8f
        val pockets = listOf(
            inner.left to inner.top, inner.centerX() to inner.top, inner.right to inner.top,
            inner.left to inner.bottom, inner.centerX() to inner.bottom, inner.right to inner.bottom
        )
        pockets.forEach { canvas.drawCircle(it.first, it.second, pocketR, pocketPaint) }

        if (trackingEnabled) {
            engine.traceSnapshot().forEach { trace ->
                if (trace.points.size > 1) {
                    val path = Path()
                    trace.points.forEachIndexed { index, p ->
                        val x = inner.left + p.x.toFloat()*inner.width()
                        val y = inner.top + p.y.toFloat()*inner.height()
                        if (index == 0) path.moveTo(x,y) else path.lineTo(x,y)
                    }
                    canvas.drawPath(path, tracePaint)
                }
            }
        }

        val cue = engine.cueBall().position
        val cueX = inner.left + cue.x.toFloat()*inner.width()
        val cueY = inner.top + cue.y.toFloat()*inner.height()
        aimPoint?.let { direction ->
            canvas.drawLine(cueX, cueY,
                cueX + direction.x.toFloat()*inner.width()*0.45f,
                cueY + direction.y.toFloat()*inner.height()*0.45f, aimPaint)
        }
        engine.balls.filter { it.active }.forEach { ball ->
            val x = inner.left + ball.position.x.toFloat()*inner.width()
            val y = inner.top + ball.position.y.toFloat()*inner.height()
            val paint = when (ball.kind) {
                PoolBallKind.CUE -> cuePaint
                PoolBallKind.SOLID -> solidPaint
                PoolBallKind.STRIPE -> stripePaint
                PoolBallKind.EIGHT -> eightPaint
            }
            canvas.drawCircle(x,y,radius,paint)
            if (ball.kind == PoolBallKind.STRIPE) {
                canvas.drawRect(x-radius*0.85f,y-radius*0.35f,x+radius*0.85f,y+radius*0.35f,cuePaint)
            }
            if (ball.kind == PoolBallKind.EIGHT) {
                textPaint.textSize = radius*1.15f
                canvas.drawText("8",x-radius*0.35f,y+radius*0.38f,textPaint)
            }
        }
        textPaint.textSize = dp(10f)
        canvas.drawText(if (controlMode == ControlMode.HUMAN) "HUMAN" else "AUTO",
            inner.left+dp(5f), inner.top+dp(18f), textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val margin = dp(12f)
        val inner = RectF(margin+dp(11f), margin+dp(11f),
            width-margin-dp(11f), height-margin-dp(11f))
        if (inner.width() <= 0f || inner.height() <= 0f) return false
        val cue = engine.cueBall().position
        val cx = inner.left + cue.x.toFloat()*inner.width()
        val cy = inner.top + cue.y.toFloat()*inner.height()
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (engine.isMoving()) return false
                draggingCue = hypot(event.x-cx,event.y-cy) < dp(28f) && controlMode == ControlMode.HUMAN
                aiming = !draggingCue && controlMode == ControlMode.HUMAN
                if (aiming) updateAim(event.x,event.y,cx,cy)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (draggingCue) {
                    val p = Vec2(((event.x-inner.left)/inner.width()).toDouble(),
                        ((event.y-inner.top)/inner.height()).toDouble())
                    engine.placeCue(p)
                } else if (aiming) updateAim(event.x,event.y,cx,cy)
                invalidate()
                onStateChanged?.invoke()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (aiming) {
                    updateAim(event.x,event.y,cx,cy)
                    shootHuman()
                }
                draggingCue = false
                aiming = false
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                draggingCue = false; aiming = false; return true
            }
        }
        return true
    }

    private fun updateAim(x: Float,y: Float,cx: Float,cy: Float) {
        val dx = cx-x
        val dy = cy-y
        val length = hypot(dx,dy).coerceAtLeast(1f)
        aimPoint = Vec2((dx/length).toDouble(),(dy/length).toDouble())
    }

    override fun performClick(): Boolean { super.performClick(); return true }
    private fun dp(value: Float) = value*resources.displayMetrics.density
}
