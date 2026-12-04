package com.sonicflow.music.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

object AudioEffectsCommand {
    const val ACTION = "com.sonicflow.music.action.SET_AUDIO_EFFECTS"
    const val ENABLED = "enabled"
    const val EQUALIZER_BANDS = "equalizer_bands_millibels"
    const val BASS_BOOST = "bass_boost_strength"
    const val VIRTUALIZER = "virtualizer_strength"
    val command = SessionCommand(ACTION, Bundle.EMPTY)
}
