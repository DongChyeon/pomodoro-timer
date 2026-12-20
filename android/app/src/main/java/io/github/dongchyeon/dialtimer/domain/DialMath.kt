package io.github.dongchyeon.dialtimer.domain

import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Pure rotation math for the timer dial (ported from web `src/domain/dialMath.ts`).
 *
 * - Angles are degrees, clockwise from 12 o'clock (screen y grows downward).
 * - `total` is the cumulative (unwrapped) wind angle in [0, MAX_ANGLE]; 6° == 1 minute.
 * - Minutes are printed clockwise from 12 o'clock; the red sector spans 0..total clockwise.
 */
object DialMath {
    const val DEG_PER_MINUTE = 6f
    const val MAX_MINUTES = 60
    const val MAX_ANGLE = DEG_PER_MINUTE * MAX_MINUTES // 360

    /** Angle of (x, y) around the origin, clockwise from 12 o'clock, in [0, 360). */
    fun pointerToAngle(x: Float, y: Float): Float {
        val deg = Math.toDegrees(atan2(x.toDouble(), (-y).toDouble())).toFloat()
        return if (deg < 0f) deg + 360f else deg
    }

    /** Shortest signed delta from [prev] to [next], in (-180, 180]. */
    fun unwrapDelta(prev: Float, next: Float): Float {
        var d = (next - prev) % 360f
        if (d > 180f) d -= 360f
        if (d <= -180f) d += 360f
        return d
    }

    /** Apply [delta] with hard stops at 0 and [max] — no modulo wrapping. */
    fun accumulate(total: Float, delta: Float, max: Float = MAX_ANGLE): Float =
        (total + delta).coerceIn(0f, max)

    fun detentIndex(total: Float, stepDeg: Float = DEG_PER_MINUTE): Int = (total / stepDeg).roundToInt()

    /** Pull [total] toward its nearest detent; [strength] 1 = hard snap, 0 = free. */
    fun snapToDetent(total: Float, stepDeg: Float = DEG_PER_MINUTE, strength: Float = 1f): Float {
        val nearest = detentIndex(total, stepDeg) * stepDeg
        return total + (nearest - total) * strength.coerceIn(0f, 1f)
    }

    fun angleToMinutes(total: Float): Float = total / DEG_PER_MINUTE
    fun minutesToAngle(minutes: Float): Float = minutes * DEG_PER_MINUTE
}
