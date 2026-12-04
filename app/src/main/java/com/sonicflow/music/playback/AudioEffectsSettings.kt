package com.sonicflow.music.playback

data class AudioEffectsSettings(
    val enabled: Boolean = false,
    val equalizerBandsMillibels: List<Int> = List(EQUALIZER_BAND_COUNT) { 0 },
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
) {
    init {
        require(equalizerBandsMillibels.size == EQUALIZER_BAND_COUNT)
        require(equalizerBandsMillibels.all { it in MIN_EQUALIZER_MILLIBELS..MAX_EQUALIZER_MILLIBELS })
        require(bassBoostStrength in 0..MAX_EFFECT_STRENGTH)
        require(virtualizerStrength in 0..MAX_EFFECT_STRENGTH)
    }

    companion object {
        const val EQUALIZER_BAND_COUNT = 5
        const val MIN_EQUALIZER_MILLIBELS = -1_500
        const val MAX_EQUALIZER_MILLIBELS = 1_500
        const val MAX_EFFECT_STRENGTH = 1_000
    }
}
