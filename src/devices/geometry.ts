/** Pure 2D geometry for display masks and camera obstacles (all in profile pixel space). */

export interface Circle {
  type: 'circle';
  cx: number;
  cy: number;
  r: number;
}

export interface RoundedRect {
  type: 'rrect';
  x: number;
  y: number;
  w: number;
  h: number;
  r: number;
}

export type Shape = Circle | RoundedRect;

/** Signed distance from point to a rounded rect (negative inside). */
export function sdRoundedRect(px: number, py: number, s: RoundedRect): number {
  const hw = s.w / 2;
  const hh = s.h / 2;
  const cx = s.x + hw;
  const cy = s.y + hh;
  const r = Math.min(s.r, hw, hh);
  const qx = Math.abs(px - cx) - (hw - r);
  const qy = Math.abs(py - cy) - (hh - r);
  const outside = Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
  const inside = Math.min(Math.max(qx, qy), 0);
  return outside + inside - r;
}

export function sdShape(px: number, py: number, s: Shape): number {
  return s.type === 'circle' ? Math.hypot(px - s.cx, py - s.cy) - s.r : sdRoundedRect(px, py, s);
}

/**
 * Smallest clearance between a circle and (a) the inside edge of the mask, (b) every obstacle.
 * Positive = fully clear by that many px; negative = intrusion.
 *
 * For a circle, exact clearance against a convex shape S is sd_S(center) - r (when the center is
 * outside S) and, for the mask, -sd_mask(center) - r.
 */
export function circleClearance(c: { cx: number; cy: number; r: number }, mask: RoundedRect, obstacles: Shape[]): number {
  let min = -sdRoundedRect(c.cx, c.cy, mask) - c.r;
  for (const o of obstacles) {
    min = Math.min(min, sdShape(c.cx, c.cy, o) - c.r);
  }
  return min;
}

/** Side of the largest axis-aligned square inscribed in the mask (= its shorter side). */
export function inscribedSquareSide(mask: RoundedRect): number {
  return Math.min(mask.w, mask.h);
}
