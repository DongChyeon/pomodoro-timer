package io.github.dongchyeon.dialtimer.platform

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import io.github.dongchyeon.dialtimer.dial.DialHaptics
import io.github.dongchyeon.dialtimer.dial.Ticker
import io.github.dongchyeon.dialtimer.settings.HapticSettings
import io.github.dongchyeon.dialtimer.settings.HapticType

/**
 * Detent "tick" as crisp as the hardware allows: a haptic primitive (short OEM-tuned waveform) at the
 * chosen intensity, falling back to the predefined EFFECT_TICK when the primitive is unsupported.
 * Unlike the web `navigator.vibrate(ms)`, these are designed for UI ticks rather than buzzes.
 */
class AndroidHaptics(context: Context) : DialHaptics {
    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    /** Types the hardware can actually play as primitives (OFF is always available). */
    val supported: List<HapticType> =
        HapticType.entries.filter { it == HapticType.OFF || primitiveOf(it)?.let(vibrator::areAllPrimitivesSupported) == true }

    var settings: HapticSettings = HapticSettings()
        set(value) {
            field = value
            detentEffect = buildDetent(value)
        }

    private var detentEffect: VibrationEffect? = buildDetent(settings)

    private val doneEffect: VibrationEffect =
        VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200, 100, 400), -1)

    private fun primitiveOf(type: HapticType): Int? = when (type) {
        HapticType.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
        HapticType.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
        HapticType.LOW_TICK -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        HapticType.OFF -> null
    }

    private fun buildDetent(s: HapticSettings): VibrationEffect? {
        if (s.type == HapticType.OFF) return null
        val primitive = primitiveOf(s.type)
        return if (primitive != null && vibrator.areAllPrimitivesSupported(primitive)) {
            VibrationEffect.startComposition().addPrimitive(primitive, s.scale.coerceIn(0.05f, 1f)).compose()
        } else {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        }
    }

    /** Play one detent with [s] (used to preview a choice in settings before it is applied). */
    fun preview(s: HapticSettings) {
        buildDetent(s)?.let(vibrator::vibrate)
    }

    override fun detent() {
        detentEffect?.let(vibrator::vibrate)
    }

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
