package app.fliptimer.settings

import android.content.Context
import app.fliptimer.dial.FeelParams

enum class HapticType(val label: String) { CLICK("CLICK"), TICK("TICK"), LOW_TICK("LOW TICK"), OFF("끄기") }

/** Detent haptic choice: primitive type + intensity (0..1). */
data class HapticSettings(val type: HapticType = HapticType.CLICK, val scale: Float = 0.7f)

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
