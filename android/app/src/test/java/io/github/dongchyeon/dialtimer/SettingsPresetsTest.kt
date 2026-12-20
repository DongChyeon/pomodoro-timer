package io.github.dongchyeon.dialtimer

import io.github.dongchyeon.dialtimer.dial.FeelParams
import io.github.dongchyeon.dialtimer.settings.HapticSettings
import io.github.dongchyeon.dialtimer.settings.HapticType
import io.github.dongchyeon.dialtimer.settings.Settings
import io.github.dongchyeon.dialtimer.settings.snappedToPresets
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
        assertEquals(Settings(feel = Settings().feel.copy(), haptic = HapticSettings(HapticType.TICK, 0.8f)), Settings().snappedToPresets())
    }
}
