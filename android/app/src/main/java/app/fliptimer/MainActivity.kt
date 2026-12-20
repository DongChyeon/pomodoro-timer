package app.fliptimer

import android.os.Bundle
import android.util.Log
import android.view.RoundedCorner
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.fliptimer.dial.DialController
import app.fliptimer.dial.DialEvents
import app.fliptimer.dial.DialState
import app.fliptimer.layout.Box
import app.fliptimer.layout.PlacementMath
import app.fliptimer.platform.AndroidHaptics
import app.fliptimer.platform.ChoreographerTicker
import app.fliptimer.ui.VisualTimer
import kotlin.math.hypot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Own the whole cover panel: draw behind the camera cutout, hide status + nav bars.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { TimerScreen() }
    }
}

@Composable
private fun TimerScreen() {
    val context = LocalContext.current
    val view = LocalView.current
    val angle = remember { mutableFloatStateOf(0f) }
    val dialState = remember { mutableStateOf(DialState.IDLE) }
    val state by dialState
    val haptics = remember { AndroidHaptics(context).also { Log.i("FlipTimer", "haptics: ${it.description}") } }
    val controller = remember {
        DialController(
            sink = { angle.floatValue = it },
            ticker = ChoreographerTicker,
            haptics = haptics,
            events = object : DialEvents {
                override fun onStateChange(state: DialState) {
                    dialState.value = state
                }
            },
        )
    }
    DisposableEffect(Unit) { onDispose { controller.dispose() } }
    // Keep the cover screen awake while a session runs.
    SideEffect { view.keepScreenOn = state == DialState.RUNNING }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val insets = view.rootWindowInsets
        val cutouts = insets?.displayCutout?.boundingRects.orEmpty()
            .map { Box(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
        val cornerR = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat()
            ?: (minOf(w, h) * 0.07f)
        val placement = remember(w, h, cutouts, cornerR) {
            PlacementMath.hCenter(w, h, cornerR, cutouts).also {
                Log.i("FlipTimer", "screen ${w}x$h corner=$cornerR cutouts=$cutouts -> $it")
            }
        }
        VisualTimer(
            placement = placement,
            angle = angle,
            state = state,
            modifier = Modifier.pointerInput(placement) {
                val discR = placement.r * 0.7f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val x0 = down.position.x - placement.cx
                    val y0 = down.position.y - placement.cy
                    if (hypot(x0, y0) > placement.r) return@awaitEachGesture // outside the dial
                    val id = down.id.value
                    if (!controller.pointerDown(id, x0, y0, discR)) return@awaitEachGesture
                    down.consume()
                    // Track only this pointer; other fingers are ignored entirely.
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                        if (event.type == PointerEventType.Release || !change.pressed) {
                            controller.pointerUp(id)
                            break
                        }
                        if (change.isConsumed && event.type != PointerEventType.Move) {
                            controller.pointerCancel(id)
                            break
                        }
                        controller.pointerMove(id, change.position.x - placement.cx, change.position.y - placement.cy)
                        change.consume()
                    }
                }
            },
        )
    }
}
