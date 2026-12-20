package io.github.dongchyeon.dialtimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.dongchyeon.dialtimer.dial.DialState
import io.github.dongchyeon.dialtimer.layout.Placement
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Square "visual timer" face (ported from web VisualTimer.tsx), drawn in units where the dial
 * footprint radius = 100. The red sector shows the remaining time and shrinks counter-clockwise toward
 * 0; minutes run clockwise from 12 o'clock; the knurled knob turns with the dial.
 *
 * The angle is read only inside draw lambdas, so a frame tick redraws the canvas without recomposing.
 */
private const val DISC_R = 70f
private const val KNOB_R = 19f
private val RED_CENTER = Color(0xFFC8141B)
private val RED_MID = Color(0xFFDC1A21)
private val RED_EDGE = Color(0xFFB51117)
private val INK = Color(0xFF141414)

@Composable
fun VisualTimer(
    placement: Placement,
    angle: FloatState,
    state: DialState,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val s = placement.r / 100f
    // Numbers are measured once per dial size (not per frame): 14.5 dial units, in real px.
    val numbers = remember(s, density) {
        val style = TextStyle(color = INK, fontSize = with(density) { (14.5f * s).toSp() })
        (0 until 60 step 5).map { measurer.measure(it.toString(), style) }
    }
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawFacePlate(placement, state)
            withTransform({
                translate(placement.cx, placement.cy)
                scale(s, s, pivot = Offset.Zero)
            }) {
                drawDialStatic(numbers, s)
                drawSector(angle.floatValue)
                drawTicksAndGlare()
                drawKnob(angle.floatValue)
            }
        }
    }
}

/** Casing gradient + recessed white face plate + indicator lamp (top-right; cameras are bottom-left). */
private fun DrawScope.drawFacePlate(pl: Placement, state: DialState) {
    drawRect(Brush.linearGradient(listOf(Color(0xFFFBFBFA), Color(0xFFF1F0EE), Color(0xFFE6E5E2)), Offset.Zero, Offset(size.width * 0.3f, size.height)))
    val inset = minOf(size.width, size.height) * 0.035f
    val r = minOf(size.width, size.height) * 0.07f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF6F6F4))),
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        cornerRadius = CornerRadius(r, r),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.08f),
        topLeft = Offset(inset + 1.5f, inset + 1.5f),
        size = Size(size.width - 2 * inset - 3f, size.height - 2 * inset - 3f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(3f),
    )
    val ledR = minOf(size.width, size.height) * 0.018f
    val led = Offset(size.width - inset - r * 0.9f - ledR, inset + r * 0.9f + ledR)
    if ((led - Offset(pl.cx, pl.cy)).getDistance() > pl.r + ledR * 2) {
        drawCircle(Color(0xFFD9D9D6), ledR * 1.35f, led)
        val lamp = when (state) {
            DialState.RUNNING -> Color(0xFF3FCF63)
            DialState.DRAGGING, DialState.INERTIA -> Color(0xFFF2B233)
            DialState.DONE -> Color(0xFFEE2A2A)
            DialState.IDLE -> null
        }
        if (lamp != null) drawCircle(lamp, ledR, led)
        else drawCircle(Brush.radialGradient(listOf(Color(0xFFF2F2F0), Color(0xFF8D8F8C), Color(0xFF4A4B49)), led - Offset(ledR * 0.3f, ledR * 0.4f), ledR * 1.5f), ledR, led)
    }
}

/** Numbers + direction arrow (everything that never moves and sits outside the disc). */
private fun DrawScope.drawDialStatic(numbers: List<TextLayoutResult>, scale: Float) {
    drawCircle(Color(0xFFFAFAF9), DISC_R, Offset.Zero)
    // Text layouts are in real px; counter-scale so they sit crisply inside the dial-unit transform.
    numbers.forEachIndexed { i, layout ->
        val a = i * 5 * 6.0 * PI / 180.0
        val center = Offset((sin(a) * 85).toFloat(), (-cos(a) * 85).toFloat())
        withTransform({
            translate(center.x, center.y)
            scale(1f / scale, 1f / scale, pivot = Offset.Zero)
        }) {
            drawText(layout, topLeft = Offset(-layout.size.width / 2f, -layout.size.height / 2f))
        }
    }
    rotate(4f, pivot = Offset.Zero) {
        val arc = Path().apply {
            moveTo(8.5f, -84.5f)
            quadraticTo(16f, -87.5f, 23.5f, -84.6f)
            moveTo(23.5f, -84.6f); lineTo(19.9f, -86.8f)
            moveTo(23.5f, -84.6f); lineTo(20.4f, -81.7f)
        }
        drawPath(arc, INK, style = Stroke(1f, cap = StrokeCap.Round))
    }
}

/** The red sector: 0..deg clockwise from 12 o'clock. */
private fun DrawScope.drawSector(deg: Float) {
    val sweep = deg.coerceIn(0f, 360f)
    if (sweep <= 0.01f) return
    drawArc(
        brush = Brush.radialGradient(0f to RED_CENTER, 0.35f to RED_MID, 0.93f to Color(0xFFD5171E), 1f to RED_EDGE, center = Offset.Zero, radius = DISC_R),
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = true,
        topLeft = Offset(-DISC_R, -DISC_R),
        size = Size(DISC_R * 2, DISC_R * 2),
    )
}

/** Printed minute ticks over the disc + the clear lens glare and rim shading. */
private fun DrawScope.drawTicksAndGlare() {
    for (m in 0 until 60) {
        val major = m % 5 == 0
        rotate(m * 6f, pivot = Offset.Zero) {
            drawLine(INK, Offset(0f, -(if (major) 42f else 58f)), Offset(0f, -(DISC_R - 1f)), strokeWidth = if (major) 1.25f else 0.55f)
        }
    }
    drawCircle(
        Brush.linearGradient(0f to Color.White.copy(alpha = 0.22f), 0.38f to Color.White.copy(alpha = 0.06f), 0.39f to Color.Transparent, start = Offset(-DISC_R, -DISC_R), end = Offset(DISC_R, DISC_R)),
        DISC_R + 0.5f, Offset.Zero,
    )
    drawCircle(
        Brush.radialGradient(0.94f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.12f), center = Offset.Zero, radius = DISC_R + 0.5f),
        DISC_R + 0.5f, Offset.Zero,
    )
}

private val KNURL: Path = Path().apply {
    val teeth = 44
    for (i in 0 until teeth * 2) {
        val a = i.toDouble() / (teeth * 2) * 2 * PI
        val rr = if (i % 2 == 0) KNOB_R else KNOB_R - 1.1f
        val x = (sin(a) * rr).toFloat()
        val y = (-cos(a) * rr).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Knob: static shadow, rotating knurled body, static lighting so highlights stay put. */
private fun DrawScope.drawKnob(deg: Float) {
    drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = 0.28f), 0.7f to Color.Black.copy(alpha = 0.12f), 1f to Color.Transparent, center = Offset(0f, 3f), radius = KNOB_R + 3f), KNOB_R + 3f, Offset(0f, 3f))
    rotate(deg, pivot = Offset.Zero) {
        drawPath(KNURL, Brush.radialGradient(0f to Color.White, 0.8f to Color(0xFFF6F6F5), 1f to Color(0xFFDCDCDA), center = Offset.Zero, radius = KNOB_R))
        drawPath(KNURL, Color(0xFFC9C9C6), style = Stroke(0.35f))
        drawCircle(Color(0xFFFDFDFC), KNOB_R - 3.2f, Offset.Zero)
        drawCircle(Color(0xFFE6E6E3), KNOB_R - 3.2f, Offset.Zero, style = Stroke(0.5f))
    }
    drawCircle(
        Brush.radialGradient(0f to Color.White.copy(alpha = 0.7f), 0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.14f), center = Offset(-KNOB_R * 0.36f, -KNOB_R * 0.44f), radius = KNOB_R * 1.6f),
        KNOB_R, Offset.Zero,
    )
}
