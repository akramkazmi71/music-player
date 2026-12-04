package com.sonicflow.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaybackParameterSettingsTest {
    @Test
    fun defaultsToNormalSpeedAndPitch() {
        assertEquals(PlaybackParameterSettings(), PlaybackParameterSettings(1f, 1f))
    }

    @Test
    fun acceptsSupportedSlowAndFastValues() {
        assertEquals(PlaybackParameterSettings(0.5f, 2f), PlaybackParameterSettings(0.5f, 2f))
    }

    @Test
    fun rejectsOutOfRangeAndNonFiniteValues() {
        assertThrows(IllegalArgumentException::class.java) {
            PlaybackParameterSettings(speed = 2.1f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PlaybackParameterSettings(pitch = Float.NaN)
        }
    }
}
