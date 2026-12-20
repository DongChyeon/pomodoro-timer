package io.github.dongchyeon.dialtimer

import android.os.Bundle
import android.util.Log
import android.view.RoundedCorner
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.dongchyeon.dialtimer.dial.DialController
import io.github.dongchyeon.dialtimer.dial.DialEvents
import io.github.dongchyeon.dialtimer.dial.DialState
import io.github.dongchyeon.dialtimer.layout.Box
import io.github.dongchyeon.dialtimer.layout.PlacementMath
import io.github.dongchyeon.dialtimer.platform.AndroidHaptics
import io.github.dongchyeon.dialtimer.platform.ChoreographerTicker
import io.github.dongchyeon.dialtimer.settings.SettingsButton
import io.github.dongchyeon.dialtimer.settings.SettingsScreen
import io.github.dongchyeon.dialtimer.settings.SharedPrefsSettingsStore
import io.github.dongchyeon.dialtimer.settings.snappedToPresets
import io.github.dongchyeon.dialtimer.ui.VisualTimer
import kotlin.math.hypot
import kotlin.math.roundToInt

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
    val store = remember { SharedPrefsSettingsStore(context) }
    var settings by remember { mutableStateOf(store.load().snappedToPresets().also(store::save)) }
    var settingsOpen by remember { mutableStateOf(false) }
    val haptics = remember { AndroidHaptics(context).also { Log.i("DialTimer", "haptics supported: ${it.supported}") } }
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
    // Apply (and persist) feel settings whenever they change.
    SideEffect {
        controller.params = settings.feel
        haptics.settings = settings.haptic
    }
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
                Log.i("DialTimer", "screen ${w}x$h corner=$cornerR cutouts=$cutouts -> $it")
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

        // Settings gear at the bottom-left of the face plate (cameras are bottom-right on the Flip7).
        val btn = 44.dp
        val btnPx = with(density) { btn.toPx() }
        val inset = minOf(w, h) * 0.035f + minOf(w, h) * 0.03f
        val bx = inset
        val by = h - inset - btnPx
        val clearOfDial = hypot(bx + btnPx / 2 - placement.cx, by + btnPx / 2 - placement.cy) > placement.r + btnPx / 2
        val clearOfCutout = cutouts.none { PlacementMath.sdBox(bx + btnPx / 2, by + btnPx / 2, it) < btnPx / 2 }
        if (clearOfDial && clearOfCutout) {
            SettingsButton(
                size = btn,
                onClick = { settingsOpen = true },
                modifier = Modifier.offset { IntOffset(bx.roundToInt(), by.roundToInt()) },
            )
        }
        if (settingsOpen) {
            BackHandler { settingsOpen = false }
            SettingsScreen(
                settings = settings,
                supportedHaptics = haptics.supported,
                onChange = {
                    settings = it
                    store.save(it)
                },
                onPreviewHaptic = { haptics.preview(it) },
                onBack = { settingsOpen = false },
            )
        }
    }
}
