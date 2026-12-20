package io.github.dongchyeon.dialtimer.dial

import io.github.dongchyeon.dialtimer.domain.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Port of the web DialController.test.ts. */
class DialControllerTest {
    private val r = 100f
    private var now = 1_000_000L
    private var frame: (() -> Unit)? = null
    private val angles = mutableListOf<Float>()
    private val states = mutableListOf<DialState>()
    private val started = mutableListOf<Session>()
    private val done = mutableListOf<Session>()
    private var cancels = 0
    private var ticks = 0
    private lateinit var ctl: DialController

    private fun at(deg: Float, radius: Float = 80f): Pair<Float, Float> {
        val rad = Math.toRadians(deg.toDouble())
        return (sin(rad) * radius).toFloat() to (-cos(rad) * radius).toFloat()
    }

    @Before fun setup() {
        ctl = DialController(
            sink = { angles += it },
            ticker = { cb ->
                frame = cb
                val stop = { if (frame === cb) frame = null }
                stop
            },
            haptics = object : DialHaptics {
                override fun detent() { ticks++ }
                override fun done() {}
            },
            clock = { now },
            events = object : DialEvents {
                override fun onStart(session: Session) { started += session }
                override fun onDone(session: Session) { done += session }
                override fun onCancel() { cancels++ }
                override fun onStateChange(state: DialState) { states += state }
            },
            params = FeelParams(overshootMs = 0f),
        )
    }

    private fun down(id: Long, deg: Float, radius: Float = 80f): Boolean {
        val (x, y) = at(deg, radius); return ctl.pointerDown(id, x, y, r)
    }
    private fun move(id: Long, deg: Float, radius: Float = 80f) {
        val (x, y) = at(deg, radius); ctl.pointerMove(id, x, y)
    }
    private fun step(ms: Long = 16) { now += ms; frame?.invoke() }

    /** Slow drag from [from] to [to] in 2° steps, 50ms apart, then rest 200ms. */
    private fun slowWind(from: Int, to: Int, id: Long = 1) {
        assertTrue(down(id, from.toFloat()))
        val dir = if (to >= from) 2 else -2
        var d = from + dir
        while (if (dir > 0) d <= to else d >= to) { now += 50; move(id, d.toFloat()); d += dir }
        now += 200
    }

    @Test fun slowWindStartsSessionWithMatchingMinutes() {
        slowWind(0, 150)
        assertEquals(DialState.DRAGGING, ctl.state)
        ctl.pointerUp(1)
        assertEquals(DialState.RUNNING, ctl.state)
        assertEquals(25, started.single().durationMin)
        assertEquals(now + 25 * 60_000L, started.single().endAt)
        assertTrue(ticks > 0)
    }

    @Test fun knobGrabTurnsOnlyAfterLeavingDeadZone() {
        assertTrue(ctl.pointerDown(1, 5f, -5f, r))
        now += 16; ctl.pointerMove(1, 10f, 8f)
        assertEquals(0f, ctl.angle, 1e-3f)
        now += 16; move(1, 90f, 40f)
        assertEquals(0f, ctl.angle, 1e-3f)
        var d = 92; while (d <= 120) { now += 50; move(1, d.toFloat(), 40f); d += 2 }
        assertEquals(30f, ctl.angle, 1e-3f)
        now += 50; ctl.pointerMove(1, 0f, 2f)
        now += 50; move(1, 300f, 40f)
        assertEquals(30f, ctl.angle, 1e-3f)
    }

    @Test fun tracksOnlyOnePointer() {
        assertTrue(down(1, 0f))
        assertFalse(down(2, 90f))
        now += 50; move(2, 120f)
        assertEquals(0f, ctl.angle, 1e-3f)
    }

    @Test fun releaseAtZeroCancels() {
        slowWind(0, 2)
        ctl.pointerUp(1)
        assertEquals(DialState.IDLE, ctl.state)
        assertEquals(1, cancels)
        assertTrue(started.isEmpty())
    }

    @Test fun noSessionUntilInertiaSettles() {
        assertTrue(down(1, 0f))
        var d = 10; while (d <= 90) { now += 16; move(1, d.toFloat()); d += 10 }
        ctl.pointerUp(1)
        assertEquals(DialState.INERTIA, ctl.state)
        var frames = 0
        while (ctl.state == DialState.INERTIA && frames < 1000) {
            step()
            if (ctl.state == DialState.INERTIA) assertTrue(started.isEmpty())
            frames++
        }
        assertEquals(DialState.RUNNING, ctl.state)
        assertTrue(ctl.angle > 90f)
        assertEquals((ctl.angle / 6f).roundToInt(), started.single().durationMin)
    }

    @Test fun pointerCancelMidFlickDoesNotFling() {
        assertTrue(down(1, 0f))
        var d = 10; while (d <= 90) { now += 16; move(1, d.toFloat()); d += 10 }
        ctl.pointerCancel(1)
        assertEquals(DialState.RUNNING, ctl.state)
        assertEquals(15, started.single().durationMin)
    }

    @Test fun runsDownToDoneThenDoneToDragging() {
        slowWind(0, 6)
        ctl.pointerUp(1)
        step(30_000)
        assertEquals(3f, ctl.angle, 1e-3f)
        step(31_000)
        assertEquals(DialState.DONE, ctl.state)
        assertEquals(1, done.size)
        assertNull(frame)
        assertTrue(down(2, 0f))
        assertEquals(DialState.DRAGGING, ctl.state)
    }

    @Test fun tapOnRunningDialResumesSameSession() {
        slowWind(0, 60)
        ctl.pointerUp(1)
        val first = started.single()
        step(60_000)
        assertTrue(down(2, 0f))
        assertEquals(54f, ctl.angle, 1e-3f)
        now += 100
        ctl.pointerUp(2)
        assertEquals(DialState.RUNNING, ctl.state)
        assertSame(first, ctl.session)
    }

    @Test fun hardStopAtSixtyThenImmediateReversal() {
        assertTrue(down(1, 0f))
        var d = 2; while (d <= 420) { now += 50; move(1, d.toFloat()); d += 2 }
        assertEquals(360f, ctl.angle, 1e-3f)
        now += 50; move(1, 416f)
        assertEquals(356f, ctl.angle, 1e-3f)
    }
}
