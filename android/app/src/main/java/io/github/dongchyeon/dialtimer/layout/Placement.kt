package io.github.dongchyeon.dialtimer.layout

import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Axis-aligned rect (px), e.g. a display cutout bounding rect reported by the system. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Dial footprint circle (px): everything the dial draws, number ring included. */
data class Placement(val cx: Float, val cy: Float, val r: Float)

/**
 * Pure placement math (ported from web `dialPlacement.ts` / `geometry.ts`), but driven by the real
 * display cutout rects instead of estimated camera positions.
 */
object PlacementMath {
    /** Clearance kept from the screen edge and camera cutouts (px at 380dpi ≈ 10 profile px). */
    const val MARGIN = 10f

    /** Signed distance from a point to a box (negative inside). */
    fun sdBox(px: Float, py: Float, b: Box): Float {
        val cx = (b.left + b.right) / 2
        val cy = (b.top + b.bottom) / 2
        val qx = kotlin.math.abs(px - cx) - (b.right - b.left) / 2
        val qy = kotlin.math.abs(py - cy) - (b.bottom - b.top) / 2
        val outside = hypot(max(qx, 0f), max(qy, 0f))
        val inside = min(max(qx, qy), 0f)
        return outside + inside
    }

    /** Largest radius at (cx, cy) inside the screen (with [cornerR]) and clear of [obstacles]. */
    fun clearance(cx: Float, cy: Float, w: Float, h: Float, cornerR: Float, obstacles: List<Box>): Float {
        var c = -sdRoundedRect(cx, cy, w, h, cornerR)
        for (o in obstacles) c = min(c, sdBox(cx, cy, o))
        return c
    }

    fun sdRoundedRect(px: Float, py: Float, w: Float, h: Float, r: Float): Float {
        val hw = w / 2
        val hh = h / 2
        val rr = min(r, min(hw, hh))
        val qx = kotlin.math.abs(px - hw) - (hw - rr)
        val qy = kotlin.math.abs(py - hh) - (hh - rr)
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - rr
    }

    /**
     * Chosen layout (user decision, web M1a): horizontally centered; vertical position that maximizes
     * the dial clear of the cameras — which lands slightly above the middle (the optical center).
     */
    fun hCenter(w: Float, h: Float, cornerR: Float, obstacles: List<Box>, margin: Float = MARGIN): Placement {
        val cx = w / 2
        var bestY = h / 2
        var bestR = 0f
        var y = 0f
        while (y <= h) {
            val r = clearance(cx, y, w, h, cornerR, obstacles) - margin
            if (r > bestR) {
                bestR = r
                bestY = y
            }
            y += 1f
        }
        return Placement(cx, bestY, floor(bestR))
    }
}
