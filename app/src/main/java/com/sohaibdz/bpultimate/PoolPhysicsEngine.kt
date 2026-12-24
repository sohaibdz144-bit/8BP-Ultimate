package com.sohaibdz.bpultimate

import kotlin.math.*

/**
 * Offline-only pool simulation engine.
 * Coordinates are normalized to the playable cloth rectangle (0..1).
 * No screen capture, accessibility, network, or external-game control.
 */
data class Vec2(var x: Double, var y: Double) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Double) = Vec2(x * k, y * k)
    fun dot(o: Vec2) = x * o.x + y * o.y
    fun length() = hypot(x, y)
    fun normalized(): Vec2 { val n = length().coerceAtLeast(1e-9); return Vec2(x/n, y/n) }
    fun distance(o: Vec2) = (this - o).length()
}

enum class PoolBallKind { CUE, SOLID, STRIPE, EIGHT }

data class PoolBall(
    val id: Int,
    val kind: PoolBallKind,
    var position: Vec2,
    var velocity: Vec2 = Vec2(0.0, 0.0),
    var active: Boolean = true
)

data class ShotPlan(
    val direction: Vec2,
    val power: Double,
    val targetBallId: Int?,
    val pocketIndex: Int?,
    val score: Double,
    val explanation: String
)

data class BallTrace(val ballId: Int, val points: List<Vec2>)

class PoolPhysicsEngine {
    companion object {
        const val BALL_RADIUS = 0.018
        private const val DIAMETER = BALL_RADIUS * 2.0
        private const val FRICTION = 0.986
        private const val WALL_RESTITUTION = 0.82
        private const val BALL_RESTITUTION = 0.94
        private const val STOP_SPEED = 0.003
        private const val MAX_TRACE_POINTS = 220
        private val POCKETS = listOf(
            Vec2(0.0, 0.0), Vec2(0.5, 0.0), Vec2(1.0, 0.0),
            Vec2(0.0, 1.0), Vec2(0.5, 1.0), Vec2(1.0, 1.0)
        )
    }

    val balls: MutableList<PoolBall> = mutableListOf()
    private val traces = linkedMapOf<Int, MutableList<Vec2>>()
    var simulationTime: Double = 0.0
        private set
    var lastShot: ShotPlan? = null
        private set

    init { reset() }

    fun reset() {
        balls.clear()
        traces.clear()
        simulationTime = 0.0
        lastShot = null
        balls += PoolBall(0, PoolBallKind.CUE, Vec2(0.25, 0.5))
        val rack = listOf(
            Vec2(0.69, 0.50),
            Vec2(0.72, 0.47), Vec2(0.72, 0.53),
            Vec2(0.75, 0.44), Vec2(0.75, 0.50), Vec2(0.75, 0.56),
            Vec2(0.78, 0.41), Vec2(0.78, 0.47), Vec2(0.78, 0.53),
            Vec2(0.78, 0.59), Vec2(0.81, 0.38), Vec2(0.81, 0.44),
            Vec2(0.81, 0.50), Vec2(0.81, 0.56), Vec2(0.81, 0.62)
        )
        rack.forEachIndexed { index, point ->
            val kind = when (index) {
                7 -> PoolBallKind.EIGHT
                in 0..6 -> PoolBallKind.SOLID
                else -> PoolBallKind.STRIPE
            }
            balls += PoolBall(index + 1, kind, point)
        }
        recordTraces()
    }

    fun cueBall() = balls.first { it.kind == PoolBallKind.CUE }
    fun isMoving() = balls.any { it.active && it.velocity.length() > STOP_SPEED }

    fun placeCue(point: Vec2) {
        if (isMoving()) return
        val p = Vec2(point.x.coerceIn(0.04, 0.96), point.y.coerceIn(0.04, 0.96))
        if (balls.filter { it.active && it.kind != PoolBallKind.CUE }
                .none { it.position.distance(p) < DIAMETER * 1.15 }) {
            cueBall().position = p
            cueBall().velocity = Vec2(0.0, 0.0)
            clearTraces()
        }
    }

    fun clearTraces() {
        traces.clear()
        recordTraces()
    }

    fun traceSnapshot(): List<BallTrace> =
        traces.map { BallTrace(it.key, it.value.toList()) }

    fun shoot(direction: Vec2, power: Double): Boolean {
        if (isMoving()) return false
        val d = direction.normalized()
        if (d.length() < 0.5) return false
        val strength = power.coerceIn(0.05, 1.0)
        cueBall().velocity = d * (0.72 * strength)
        lastShot = ShotPlan(d, strength, null, null, strength, "Manual offline shot")
        clearTraces()
        return true
    }

    /** Chooses a simple, explainable offline practice shot toward the nearest clear pocket lane. */
    fun findBestShot(): ShotPlan? {
        if (isMoving()) return null
        val cue = cueBall()
        val candidates = balls.filter { it.active && it.kind != PoolBallKind.CUE }
        if (candidates.isEmpty()) return null
        var best: ShotPlan? = null
        for (target in candidates) {
            for ((pocketIndex, pocket) in POCKETS.withIndex()) {
                val objectDirection = (pocket - target.position).normalized()
                val ghost = target.position - objectDirection * DIAMETER
                val cueVector = ghost - cue.position
                val cueDistance = cueVector.length()
                if (cueDistance < 1e-4 || cueDistance > 1.25) continue
                val direction = cueVector.normalized()
                val cutAlignment = direction.dot(objectDirection).coerceIn(-1.0, 1.0)
                if (cutAlignment < 0.08) continue
                val laneBlocked = candidates.any { other ->
                    other.id != target.id && distanceToSegment(other.position, ghost, target.position) < DIAMETER * 1.12
                }
                if (laneBlocked) continue
                val pocketBlocked = candidates.any { other ->
                    other.id != target.id && distanceToSegment(other.position, target.position, pocket) < DIAMETER * 1.15
                }
                val distancePenalty = (cueDistance + target.position.distance(pocket)) * 0.22
                val cutPenalty = (1.0 - cutAlignment) * 0.75
                val score = 1.0 - distancePenalty - cutPenalty - if (pocketBlocked) 0.8 else 0.0
                if (best == null || score > best.score) {
                    best = ShotPlan(
                        direction, (0.42 + cueDistance * 0.25).coerceIn(0.35, 0.85),
                        target.id, pocketIndex, score,
                        "Target ball #${target.id} toward pocket ${pocketIndex + 1}"
                    )
                }
            }
        }
        return best
    }

    fun takeBestShot(): ShotPlan? {
        val plan = findBestShot() ?: return null
        if (shoot(plan.direction, plan.power)) {
            lastShot = plan
            return plan
        }
        return null
    }

    /** Advance fixed simulation steps; callers may use a Choreographer/frame callback. */
    fun advance(frameSeconds: Double) {
        val remaining = frameSeconds.coerceIn(0.0, 0.05)
        if (remaining <= 0.0) return
        val steps = ceil(remaining / (1.0 / 120.0)).toInt().coerceAtLeast(1)
        val dt = remaining / steps
        repeat(steps) { singleStep(dt) }
        simulationTime += remaining
    }

    private fun singleStep(dt: Double) {
        val frictionFactor = FRICTION.pow(dt * 60.0)
        balls.filter { it.active }.forEach { ball ->
            ball.position.x += ball.velocity.x * dt
            ball.position.y += ball.velocity.y * dt
            ball.velocity = ball.velocity * frictionFactor
            if (ball.velocity.length() < STOP_SPEED) ball.velocity = Vec2(0.0, 0.0)
            collideWithRails(ball)
        }
        resolveBallCollisions()
        removePocketedBalls()
        recordTraces()
    }

    private fun collideWithRails(ball: PoolBall) {
        val r = BALL_RADIUS
        if (ball.position.x < r) {
            ball.position.x = r
            ball.velocity.x = abs(ball.velocity.x) * WALL_RESTITUTION
        } else if (ball.position.x > 1.0-r) {
            ball.position.x = 1.0-r
            ball.velocity.x = -abs(ball.velocity.x) * WALL_RESTITUTION
        }
        if (ball.position.y < r) {
            ball.position.y = r
            ball.velocity.y = abs(ball.velocity.y) * WALL_RESTITUTION
        } else if (ball.position.y > 1.0-r) {
            ball.position.y = 1.0-r
            ball.velocity.y = -abs(ball.velocity.y) * WALL_RESTITUTION
        }
    }

    private fun resolveBallCollisions() {
        val active = balls.filter { it.active }
        for (i in 0 until active.size) for (j in i+1 until active.size) {
            val a = active[i]
            val b = active[j]
            val delta = b.position - a.position
            val distance = delta.length()
            if (distance <= 1e-8 || distance >= DIAMETER) continue
            val normal = delta * (1.0 / distance)
            val overlap = DIAMETER - distance
            a.position = a.position - normal * (overlap * 0.5)
            b.position = b.position + normal * (overlap * 0.5)
            val relative = (b.velocity - a.velocity).dot(normal)
            if (relative < 0.0) {
                val impulse = -(1.0 + BALL_RESTITUTION) * relative * 0.5
                a.velocity = a.velocity - normal * impulse
                b.velocity = b.velocity + normal * impulse
            }
        }
    }

    private fun removePocketedBalls() {
        balls.filter { it.active }.forEach { ball ->
            val pocket = POCKETS.any { ball.position.distance(it) < 0.035 }
            if (pocket) {
                ball.active = false
                ball.velocity = Vec2(0.0, 0.0)
            }
        }
    }

    private fun recordTraces() {
        balls.filter { it.active }.forEach { ball ->
            val path = traces.getOrPut(ball.id) { mutableListOf() }
            if (path.isEmpty() || path.last().distance(ball.position) > 0.004) {
                path += Vec2(ball.position.x, ball.position.y)
                if (path.size > MAX_TRACE_POINTS) path.removeAt(0)
            }
        }
    }

    private fun distanceToSegment(p: Vec2, a: Vec2, b: Vec2): Double {
        val ab = b - a
        val denom = ab.dot(ab).coerceAtLeast(1e-9)
        val t = ((p-a).dot(ab) / denom).coerceIn(0.0, 1.0)
        return p.distance(a + ab*t)
    }

    fun activeBallCount() = balls.count { it.active }
    fun speedSummary(): String {
        val moving = balls.count { it.active && it.velocity.length() > STOP_SPEED }
        return "$moving moving · ${activeBallCount()} on table"
    }
}
