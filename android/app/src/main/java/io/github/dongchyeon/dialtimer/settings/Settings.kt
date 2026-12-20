package io.github.dongchyeon.dialtimer.settings

import android.content.Context
import io.github.dongchyeon.dialtimer.dial.FeelParams

enum class HapticType(val label: String) { CLICK("CLICK"), TICK("TICK"), LOW_TICK("LOW TICK"), OFF("끄기") }

/** Detent haptic choice: primitive type + intensity (0..1). */
/** Defaults chosen on the Z Flip7 (2026-12-20): TICK at 80%. */
data class HapticSettings(val type: HapticType = HapticType.TICK, val scale: Float = 0.8f)

data class Settings(val feel: FeelParams = FeelParams(), val haptic: HapticSettings = HapticSettings())

/** Persistence seam: swap the implementation without touching the UI (spec AC-R4 spirit). */
interface SettingsStore {
    fun load(): Settings
    fun save(settings: Settings)
}

class SharedPrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("feel", Context.MODE_PRIVATE)

    override fun load(): Settings {
        val d = Settings()
        return Settings(
            feel = FeelParams(
                detentStrength = prefs.getFloat("detentStrength", d.feel.detentStrength),
                overshootDeg = prefs.getFloat("overshootDeg", d.feel.overshootDeg),
                overshootMs = prefs.getFloat("overshootMs", d.feel.overshootMs),
                inertiaFriction = prefs.getFloat("inertiaFriction", d.feel.inertiaFriction),
                dragRatio = prefs.getFloat("dragRatio", d.feel.dragRatio),
            ),
            haptic = HapticSettings(
                type = prefs.getString("hapticType", null)
                    ?.let { runCatching { HapticType.valueOf(it) }.getOrNull() } ?: d.haptic.type,
                scale = prefs.getFloat("hapticScale", d.haptic.scale),
            ),
        )
    }

    override fun save(settings: Settings) {
        prefs.edit()
            .putFloat("detentStrength", settings.feel.detentStrength)
            .putFloat("overshootDeg", settings.feel.overshootDeg)
            .putFloat("overshootMs", settings.feel.overshootMs)
            .putFloat("inertiaFriction", settings.feel.inertiaFriction)
            .putFloat("dragRatio", settings.feel.dragRatio)
            .putString("hapticType", settings.haptic.type.name)
            .putFloat("hapticScale", settings.haptic.scale)
            .apply()
    }
}

/** A user-facing choice that maps to concrete parameter values. */
class Choice<T>(val label: String, val value: T)

/**
 * The only values the settings page can produce. Stored values are snapped to these on load so what
 * the page shows is exactly what plays (an old slider value of 0.21 used to display as "약하게").
 */
object Presets {
    val hapticFeel = listOf(
        Choice("딸깍", HapticType.CLICK),
        Choice("톡", HapticType.TICK),
        Choice("툭", HapticType.LOW_TICK),
    )
    val hapticStrength = listOf(Choice("약하게", 0.5f), Choice("보통", 0.8f), Choice("강하게", 1f))
    val detent = listOf(Choice("부드럽게", 0.2f), Choice("보통", 0.55f), Choice("딱딱하게", 0.9f))
    val bounce = listOf(Choice("없음", 0f to 0f), Choice("살짝", 1.2f to 90f), Choice("크게", 2.6f to 150f))
    val spin = listOf(Choice("짧게", 0.009f), Choice("보통", 0.0045f), Choice("길게", 0.002f))
    val windSpeed = listOf(Choice("느리게", 0.75f), Choice("손가락과 같이", 1f), Choice("빠르게", 1.3f))

    fun <T> nearest(choices: List<Choice<T>>, distance: (T) -> Float): Int =
        choices.indices.minBy { distance(choices[it].value) }
}

/** Snap every value to its nearest preset. */
fun Settings.snappedToPresets(): Settings {
    fun near(list: List<Choice<Float>>, v: Float) = list[Presets.nearest(list) { kotlin.math.abs(it - v) }].value
    val bounce = Presets.bounce[Presets.nearest(Presets.bounce) { kotlin.math.abs(it.first - feel.overshootDeg) }].value
    return copy(
        feel = feel.copy(
            detentStrength = near(Presets.detent, feel.detentStrength),
            overshootDeg = bounce.first,
            overshootMs = bounce.second,
            inertiaFriction = near(Presets.spin, feel.inertiaFriction),
            dragRatio = near(Presets.windSpeed, feel.dragRatio),
        ),
        haptic = haptic.copy(scale = near(Presets.hapticStrength, haptic.scale)),
    )
}
