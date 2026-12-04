package com.sonicflow.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AudioEffectsSettingsTest {
    @Test
    fun providesFiveNeutralBandsAndValidatesEffectRanges() {
        assertEquals(List(5) { 0 }, AudioEffectsSettings().equalizerBandsMillibels)
        assertEquals(
            listOf(-1_500, -750, 0, 750, 1_500),
            AudioEffectsSettings(equalizerBandsMillibels = listOf(-1_500, -750, 0, 750, 1_500))
                .equalizerBandsMillibels,
        )
    }

    @Test
    fun rejectsInvalidEqualizerBandCountOrEffectStrength() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioEffectsSettings(equalizerBandsMillibels = listOf(0, 0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            AudioEffectsSettings(bassBoostStrength = 1_001)
        }
    }
}
