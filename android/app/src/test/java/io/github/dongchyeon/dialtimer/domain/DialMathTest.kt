package io.github.dongchyeon.dialtimer.domain

import io.github.dongchyeon.dialtimer.domain.DialMath.accumulate
import io.github.dongchyeon.dialtimer.domain.DialMath.angleToMinutes
import io.github.dongchyeon.dialtimer.domain.DialMath.detentIndex
import io.github.dongchyeon.dialtimer.domain.DialMath.minutesToAngle
import io.github.dongchyeon.dialtimer.domain.DialMath.pointerToAngle
import io.github.dongchyeon.dialtimer.domain.DialMath.snapToDetent
import io.github.dongchyeon.dialtimer.domain.DialMath.unwrapDelta
import org.junit.Assert.assertEquals
import org.junit.Test

class DialMathTest {
    private val eps = 1e-3f

    @Test fun pointerAngleIsClockwiseFromTwelveWithScreenYDown() {
        assertEquals(0f, pointerToAngle(0f, -10f), eps)
        assertEquals(90f, pointerToAngle(10f, 0f), eps)
        assertEquals(180f, pointerToAngle(0f, 10f), eps)
        assertEquals(270f, pointerToAngle(-10f, 0f), eps)
    }

    @Test fun unwrapCrossesZeroWithoutJumping() {
        assertEquals(2f, unwrapDelta(359f, 1f), eps)
        assertEquals(-2f, unwrapDelta(1f, 359f), eps)
        assertEquals(30f, unwrapDelta(10f, 40f), eps)
    }

    @Test fun hardStopsWithoutWrap() {
        assertEquals(360f, accumulate(accumulate(350f, 20f), 90f), eps)
        assertEquals(0f, accumulate(3f, -10f), eps)
    }

    @Test fun reversalAfterHardStopMovesImmediately() {
        assertEquals(355f, accumulate(accumulate(360f, 45f), -5f), eps)
        assertEquals(4f, accumulate(accumulate(0f, -45f), 4f), eps)
    }

    @Test fun detents() {
        assertEquals(6f, snapToDetent(8f), eps)
        assertEquals(12f, snapToDetent(10f), eps)
        assertEquals(5, detentIndex(29.9f))
        assertEquals(7f, snapToDetent(8f, 6f, 0.5f), eps)
    }

    @Test fun minutesAngleRoundTrip() {
        for (m in listOf(0f, 1f, 5f, 25f, 59.5f, 60f)) assertEquals(m, angleToMinutes(minutesToAngle(m)), eps)
        assertEquals(150f, minutesToAngle(25f), eps)
    }

    @Test fun sessionRemainingClampsAtZero() {
        val s = Session.create(SessionKind.FOCUS, 1, 0L)
        assertEquals(30_000L, s.remaining(30_000L))
        assertEquals(0L, s.remaining(90_000L))
    }
}
