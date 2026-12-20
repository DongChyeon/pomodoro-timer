/**
 * Pure rotation math for the timer dial.
 *
 * Conventions
 * - Angles are degrees, measured clockwise from 12 o'clock (screen y grows downward).
 * - `total` is the cumulative (unwrapped) wind angle in [0, MAX_ANGLE]; 6° == 1 minute.
 * - Winding is clockwise (total grows). A running timer unwinds counter-clockwise toward 0.
 * - Minutes are printed clockwise from 12 o'clock; the red sector spans 0..total clockwise.
 */

export const DEG_PER_MINUTE = 6;
export const MAX_MINUTES = 60;
export const MAX_ANGLE = DEG_PER_MINUTE * MAX_MINUTES; // 360

export interface Point {
  x: number;
  y: number;
}

/** Angle of `point` around `center`, clockwise from 12 o'clock, in [0, 360). */
export function pointerToAngle(center: Point, point: Point): number {
  const deg = (Math.atan2(point.x - center.x, center.y - point.y) * 180) / Math.PI;
  return deg < 0 ? deg + 360 : deg;
}

/** Shortest signed delta from `prev` to `next` (both in degrees), in (-180, 180]. */
export function unwrapDelta(prev: number, next: number): number {
  let d = (next - prev) % 360;
  if (d > 180) d -= 360;
  if (d <= -180) d += 360;
  return d;
}

/**
 * Apply `delta` to the cumulative angle with hard stops at 0 and `max`.
 * There is no modulo wrapping: winding past 60 minutes stays at 60.
 * Because callers feed per-event deltas (re-anchoring the finger every event), reversing after a
 * hard stop moves the dial immediately.
 */
export function accumulate(total: number, delta: number, max: number = MAX_ANGLE): number {
  return clamp(total + delta, 0, max);
}

/** Index of the nearest detent (one per minute by default). */
export function detentIndex(total: number, stepDeg: number = DEG_PER_MINUTE): number {
  return Math.round(total / stepDeg);
}

/**
 * Pull `total` toward its nearest detent. `strength` 1 = hard snap, 0 = free.
 */
export function snapToDetent(total: number, stepDeg: number = DEG_PER_MINUTE, strength = 1): number {
  const nearest = detentIndex(total, stepDeg) * stepDeg;
  return total + (nearest - total) * clamp(strength, 0, 1);
}

export function angleToMinutes(total: number): number {
  return total / DEG_PER_MINUTE;
}

export function minutesToAngle(minutes: number): number {
  return minutes * DEG_PER_MINUTE;
}

export function clamp(v: number, lo: number, hi: number): number {
  return v < lo ? lo : v > hi ? hi : v;
}
