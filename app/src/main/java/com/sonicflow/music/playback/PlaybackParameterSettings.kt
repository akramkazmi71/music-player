package com.sonicflow.music.playback

data class PlaybackParameterSettings(
    val speed: Float = DEFAULT_VALUE,
    val pitch: Float = DEFAULT_VALUE,
) {
    init {
        require(speed.isFinite() && speed in MIN_VALUE..MAX_VALUE) {
            "Playback speed must be between $MIN_VALUE and $MAX_VALUE."
        }
        require(pitch.isFinite() && pitch in MIN_VALUE..MAX_VALUE) {
            "Playback pitch must be between $MIN_VALUE and $MAX_VALUE."
        }
    }

    companion object {
        const val MIN_VALUE = 0.5f
        const val MAX_VALUE = 2f
        const val DEFAULT_VALUE = 1f
    }
}
