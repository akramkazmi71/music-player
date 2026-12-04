package com.sonicflow.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

internal class AudioEffectsController(
    private val equalizerFactory: (Int) -> Equalizer = { Equalizer(0, it) },
    private val bassBoostFactory: (Int) -> BassBoost = { BassBoost(0, it) },
    private val virtualizerFactory: (Int) -> Virtualizer = { Virtualizer(0, it) },
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var sessionId: Int? = null

    fun apply(audioSessionId: Int, settings: AudioEffectsSettings) {
        if (!settings.enabled) {
            releaseEffects()
            return
        }
        require(audioSessionId > 0) { "Playback audio session is not ready." }
        if (sessionId != audioSessionId) {
            release()
            sessionId = audioSessionId
        }

        if (equalizer == null) equalizer = equalizerFactory(audioSessionId)
        if (bassBoost == null) bassBoost = bassBoostFactory(audioSessionId)
        if (virtualizer == null) virtualizer = virtualizerFactory(audioSessionId)

        equalizer?.let { effect ->
            val bandsToApply = minOf(effect.numberOfBands.toInt(), settings.equalizerBandsMillibels.size)
            repeat(bandsToApply) { band ->
                val range = effect.bandLevelRange
                val level = settings.equalizerBandsMillibels[band]
                    .coerceIn(range[0].toInt(), range[1].toInt())
                effect.setBandLevel(band.toShort(), level.toShort())
            }
            effect.enabled = settings.equalizerBandsMillibels.any { it != 0 }
        }
        bassBoost?.let { effect ->
            if (effect.strengthSupported) {
                effect.setStrength(settings.bassBoostStrength.coerceIn(0, 1_000).toShort())
                effect.enabled = settings.bassBoostStrength > 0
            }
        }
        virtualizer?.let { effect ->
            if (effect.strengthSupported) {
                effect.setStrength(settings.virtualizerStrength.coerceIn(0, 1_000).toShort())
                effect.enabled = settings.virtualizerStrength > 0
            }
        }
    }

    fun release() {
        releaseEffects()
        sessionId = null
    }

    private fun releaseEffects() {
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        equalizer = null
        bassBoost = null
        virtualizer = null
    }
}
