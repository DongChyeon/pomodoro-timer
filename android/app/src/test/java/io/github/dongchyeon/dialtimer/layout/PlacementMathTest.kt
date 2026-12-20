package io.github.dongchyeon.dialtimer.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementMathTest {
    @Test fun noCutoutCentersExactly() {
        val p = PlacementMath.hCenter(800f, 800f, 48f, emptyList())
        assertEquals(400f, p.cx, 0f)
        assertEquals(400f, p.cy, 0f)
        assertEquals(390f, p.r, 0f)
    }

    @Test fun bottomCutoutKeepsHorizontalCenterAndMovesUp() {
        // Z Flip7-like: 948x1048 with a camera cutout band at the lower-left.
        val cut = Box(40f, 836f, 402f, 1004f)
        val p = PlacementMath.hCenter(948f, 1048f, 96f, listOf(cut))
        assertEquals(474f, p.cx, 0f)
        assertTrue("moves above the middle", p.cy < 524f)
        assertTrue("clear of the cutout", PlacementMath.sdBox(p.cx, p.cy, cut) - p.r >= PlacementMath.MARGIN - 1f)
        assertTrue("clear of the screen edge", -PlacementMath.sdRoundedRect(p.cx, p.cy, 948f, 1048f, 96f) - p.r >= PlacementMath.MARGIN - 1f)
    }
}
