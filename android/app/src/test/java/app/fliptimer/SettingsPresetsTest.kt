package app.fliptimer

import app.fliptimer.dial.FeelParams
import app.fliptimer.settings.HapticSettings
import app.fliptimer.settings.HapticType
import app.fliptimer.settings.Settings
import app.fliptimer.settings.snappedToPresets
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsPresetsTest {
    @Test fun oldSliderValuesSnapToWhatThePageShows() {
        val old = Settings(
            feel = FeelParams(detentStrength = 0.31f, overshootDeg = 0.4f, overshootMs = 40f, inertiaFriction = 0.004f, dragRatio = 1.12f),
            haptic = HapticSettings(HapticType.TICK, scale = 0.21f),
        )
        val s = old.snappedToPresets()
        assertEquals(0.5f, s.haptic.scale, 0f) // "약하게" now really plays at 50%
        assertEquals(HapticType.TICK, s.haptic.type)
        assertEquals(0.2f, s.feel.detentStrength, 0f)
        assertEquals(0f, s.feel.overshootDeg, 0f)
        assertEquals(0f, s.feel.overshootMs, 0f)
        assertEquals(0.0045f, s.feel.inertiaFriction, 0f)
        assertEquals(1f, s.feel.dragRatio, 0f)
    }

    @Test fun defaultsAreAlreadyPresets() {
        assertEquals(Settings(feel = Settings().feel.copy(), haptic = HapticSettings(HapticType.CLICK, 0.8f)), Settings().snappedToPresets())
    }
}
