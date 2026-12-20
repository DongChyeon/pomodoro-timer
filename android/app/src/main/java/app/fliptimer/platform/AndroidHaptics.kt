package app.fliptimer.platform

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import app.fliptimer.dial.DialHaptics
import app.fliptimer.dial.Ticker

/**
 * Detent "tick" as crisp as the hardware allows:
 *  1. haptic primitive CLICK/TICK (short, sharp waveform tuned by the OEM) when supported,
 *  2. predefined EFFECT_TICK otherwise.
 * Unlike the web `navigator.vibrate(ms)`, these are designed for UI ticks rather than buzzes.
 */
class AndroidHaptics(context: Context) : DialHaptics {
    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    private val primitive: Int? = listOf(
        VibrationEffect.Composition.PRIMITIVE_CLICK,
        VibrationEffect.Composition.PRIMITIVE_TICK,
    ).firstOrNull { vibrator.areAllPrimitivesSupported(it) }

    private val detentEffect: VibrationEffect = primitive
        ?.let { VibrationEffect.startComposition().addPrimitive(it, 0.7f).compose() }
        ?: VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)

    private val doneEffect: VibrationEffect =
        VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200, 100, 400), -1)

    /** Which path was picked — shown in logs for on-device diagnosis. */
    val description: String = when (primitive) {
        VibrationEffect.Composition.PRIMITIVE_CLICK -> "primitive CLICK"
        VibrationEffect.Composition.PRIMITIVE_TICK -> "primitive TICK"
        else -> "predefined EFFECT_TICK"
    }

    override fun detent() = vibrator.vibrate(detentEffect)
    override fun done() = vibrator.vibrate(doneEffect)
}

/** Choreographer-driven frame loop (vsync aligned). */
object ChoreographerTicker : Ticker {
    override fun start(onFrame: () -> Unit): () -> Unit {
        val choreographer = Choreographer.getInstance()
        var alive = true
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!alive) return
                onFrame()
                if (alive) choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        return {
            alive = false
            choreographer.removeFrameCallback(callback)
        }
    }
}
