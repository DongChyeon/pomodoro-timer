package io.github.dongchyeon.dialtimer.dial

import io.github.dongchyeon.dialtimer.domain.DialMath
import io.github.dongchyeon.dialtimer.domain.Session
import io.github.dongchyeon.dialtimer.domain.SessionKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

enum class DialState { IDLE, DRAGGING, INERTIA, RUNNING, DONE }

/** Receives the displayed rotation. The controller is the ONLY writer of the dial angle. */
fun interface DialSink { fun setAngle(deg: Float) }

/** Frame scheduler: calls the callback every frame until the returned stop function is invoked. */
fun interface Ticker { fun start(onFrame: () -> Unit): () -> Unit }

fun interface Clock { fun now(): Long }

/** Detent feedback (one call per minute crossed) and the end-of-session alert. */
interface DialHaptics {
    fun detent()
    fun done()
}

interface DialEvents {
    fun onStart(session: Session) {}
    fun onCancel() {}
    fun onDone(session: Session) {}
    fun onStateChange(state: DialState) {}
}

/**
 * Port of the web DialController (same transitions and constants, same tests):
 * idle→dragging, dragging→inertia|running|idle, inertia→running|idle, running→dragging,
 * running→done, done→dragging. A session is created only after inertia settles.
 */
class DialController(
    private val sink: DialSink,
    private val ticker: Ticker,
    private val haptics: DialHaptics,
    private val clock: Clock = Clock { System.currentTimeMillis() },
    private val events: DialEvents = object : DialEvents {},
    var params: FeelParams = FeelParams(),
) {
    companion object {
        /** Inside this fraction of the radius the angle is unstable: grabs start turning once outside. */
        const val DEAD_ZONE = 0.25f
        /** Pointer travel (px) before detent snapping engages after a grab. */
        const val SNAP_ENGAGE_PX = 4f
        /** Release speed (deg/ms) above which the dial keeps spinning with inertia. */
        const val INERTIA_MIN_SPEED = 0.12f
        /** Inertia ends when speed drops below this (deg/ms). */
        const val INERTIA_STOP_SPEED = 0.015f
        /** If the finger rested this long before release, the release speed is treated as 0. */
        const val RELEASE_STALE_MS = 80L
    }

    private class Grab(
        val id: Long,
        val startX: Float,
        val startY: Float,
        var prevAngle: Float?,
        val deadRadius: Float,
        var lastMoveAt: Long,
        var velocity: Float = 0f,
        var moved: Boolean = false,
        val resumable: Session?,
    )

    var state: DialState = DialState.IDLE
        private set
    var session: Session? = null
        private set
    var angle: Float = 0f
        private set

    private var grab: Grab? = null
    private var inertiaVelocity = 0f
    private var lastFrameAt = 0L
    private var lastDetent = 0
    private var kickDeg = 0f
    private var kickAt = 0L
    private var stopLoop: (() -> Unit)? = null

    init { render() }

    /** [x], [y] relative to the dial center (px); [radius] = turning-disc radius (px). */
    fun pointerDown(id: Long, x: Float, y: Float, radius: Float): Boolean {
        if (grab != null || state == DialState.INERTIA) return false
        val now = clock.now()
        var resumable: Session? = null
        val s = session
        if (state == DialState.RUNNING && s != null) {
            angle = DialMath.minutesToAngle(s.remaining(now) / 60_000f)
            resumable = s
        }
        val deadRadius = radius * DEAD_ZONE
        grab = Grab(
            id = id, startX = x, startY = y,
            prevAngle = if (hypot(x, y) < deadRadius) null else DialMath.pointerToAngle(x, y),
            deadRadius = deadRadius, lastMoveAt = now, resumable = resumable,
        )
        lastDetent = DialMath.detentIndex(angle)
        setState(DialState.DRAGGING)
        render()
        return true
    }

    fun pointerMove(id: Long, x: Float, y: Float) {
        val g = grab ?: return
        if (g.id != id || state != DialState.DRAGGING) return
        val now = clock.now()
        if (!g.moved && hypot(x - g.startX, y - g.startY) >= SNAP_ENGAGE_PX) {
            g.moved = true
            lastDetent = DialMath.detentIndex(angle)
        }
        if (hypot(x, y) < g.deadRadius) {
            g.prevAngle = null // re-anchor when the finger comes back out
            g.lastMoveAt = now
            return
        }
        val a = DialMath.pointerToAngle(x, y)
        val prev = g.prevAngle
        if (prev == null) {
            g.prevAngle = a
            g.lastMoveAt = now
            return
        }
        val delta = DialMath.unwrapDelta(prev, a) * params.dragRatio
        g.prevAngle = a
        val before = angle
        angle = DialMath.accumulate(angle, delta)
        val dt = (now - g.lastMoveAt).coerceAtLeast(1L)
        g.velocity = 0.6f * ((angle - before) / dt) + 0.4f * g.velocity
        g.lastMoveAt = now
        if (g.moved) checkDetent(now)
        render()
    }

    fun pointerUp(id: Long) {
        val g = grab ?: return
        if (g.id != id) return
        grab = null
        val now = clock.now()
        if (!g.moved && g.resumable != null) {
            session = g.resumable // a tap on a running dial resumes untouched
            setState(DialState.RUNNING)
            ensureLoop()
            return
        }
        val v = if (now - g.lastMoveAt > RELEASE_STALE_MS) 0f else g.velocity
        if (abs(v) >= INERTIA_MIN_SPEED) {
            inertiaVelocity = v
            lastFrameAt = now
            setState(DialState.INERTIA)
            ensureLoop()
            return
        }
        settle(now)
    }

    /** A cancelled gesture releases at the current angle — never flings into inertia. */
    fun pointerCancel(id: Long) {
        grab?.let { if (it.id == id) it.velocity = 0f }
        pointerUp(id)
    }

    fun dispose() {
        stopLoop?.invoke()
        stopLoop = null
    }

    private fun settle(now: Long) {
        angle = DialMath.snapToDetent(angle)
        val minutes = (angle / DialMath.DEG_PER_MINUTE).roundToInt()
        if (minutes <= 0) {
            angle = 0f
            session = null
            setState(DialState.IDLE)
            render()
            events.onCancel()
            return
        }
        val s = Session.create(SessionKind.FOCUS, minutes, now) // M2 picks the kind from the cycle
        session = s
        setState(DialState.RUNNING)
        render()
        events.onStart(s)
        ensureLoop()
    }

    private fun checkDetent(now: Long) {
        val idx = DialMath.detentIndex(angle)
        if (idx != lastDetent) {
            val dir = sign((idx - lastDetent).toFloat())
            lastDetent = idx
            haptics.detent()
            kickDeg = dir * params.overshootDeg
            kickAt = now
            ensureLoop()
        }
    }

    private fun kickOffset(now: Long): Float {
        if (kickDeg == 0f || params.overshootMs <= 0f) return 0f
        val t = (now - kickAt) / params.overshootMs
        if (t >= 1f) {
            kickDeg = 0f
            return 0f
        }
        return kickDeg * cos(t * PI).toFloat() * (1f - t)
    }

    private val frame: () -> Unit = frame@{
        val now = clock.now()
        if (state == DialState.INERTIA) {
            val dt = (now - lastFrameAt).coerceAtLeast(0L).toFloat()
            lastFrameAt = now
            val before = angle
            angle = DialMath.accumulate(angle, inertiaVelocity * dt)
            if (angle == before && dt > 0f) inertiaVelocity = 0f // hit a hard stop
            inertiaVelocity *= exp(-params.inertiaFriction * dt)
            checkDetent(now)
            if (abs(inertiaVelocity) < INERTIA_STOP_SPEED) {
                inertiaVelocity = 0f
                settle(now) // the session is created only now, after settling
                return@frame
            }
        } else if (state == DialState.RUNNING) {
            val s = session
            if (s != null) {
                val rem = s.remaining(now)
                angle = DialMath.minutesToAngle(rem / 60_000f)
                if (rem <= 0L) {
                    angle = 0f
                    setState(DialState.DONE)
                    render()
                    haptics.done()
                    events.onDone(s)
                    maybeStopLoop()
                    return@frame
                }
            }
        }
        render(now)
        maybeStopLoop()
    }

    private fun ensureLoop() {
        if (stopLoop == null) stopLoop = ticker.start(frame)
    }

    private fun maybeStopLoop() {
        val animating = state == DialState.INERTIA || state == DialState.RUNNING ||
            (kickDeg != 0f && params.overshootMs > 0f)
        if (!animating) {
            stopLoop?.invoke()
            stopLoop = null
        }
    }

    private fun displayAngle(now: Long): Float {
        var a = angle
        if (state == DialState.DRAGGING && grab?.moved == true) {
            a = DialMath.snapToDetent(a, DialMath.DEG_PER_MINUTE, params.detentStrength)
        }
        return a.coerceIn(0f, DialMath.MAX_ANGLE) + kickOffset(now)
    }

    private fun render(now: Long = clock.now()) = sink.setAngle(displayAngle(now))

    private fun setState(s: DialState) {
        if (state == s) return
        state = s
        events.onStateChange(s)
    }
}
