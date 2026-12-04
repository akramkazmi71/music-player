package com.sonicflow.music.playback

data class ListeningDuration(val songId: Long, val durationMs: Long)

class ListeningTimeTracker(
    private val flushIntervalMs: Long = 10_000L,
) {
    private var songId: Long? = null
    private var isPlaying = false
    private var lastSampleAtMs: Long? = null
    private var pendingDurationMs = 0L

    fun onTrackChanged(newSongId: Long?, nowMs: Long): List<ListeningDuration> {
        sampleTime(nowMs)
        val durations = drain()
        songId = newSongId
        lastSampleAtMs = nowMs
        return durations
    }

    fun onIsPlayingChanged(playing: Boolean, nowMs: Long): List<ListeningDuration> {
        sampleTime(nowMs)
        isPlaying = playing
        return if (playing) emptyList() else drain()
    }

    fun sample(nowMs: Long): List<ListeningDuration> {
        sampleTime(nowMs)
        return if (pendingDurationMs >= flushIntervalMs) drain() else emptyList()
    }

    fun flush(nowMs: Long): List<ListeningDuration> {
        sampleTime(nowMs)
        return drain()
    }

    private fun sampleTime(nowMs: Long) {
        val previousSampleAtMs = lastSampleAtMs
        if (previousSampleAtMs != null && nowMs < previousSampleAtMs) return
        if (isPlaying && songId != null && previousSampleAtMs != null) {
            pendingDurationMs += nowMs - previousSampleAtMs
        }
        lastSampleAtMs = nowMs
    }

    private fun drain(): List<ListeningDuration> {
        val currentSongId = songId ?: return emptyList()
        val durationMs = pendingDurationMs
        pendingDurationMs = 0L
        return if (durationMs > 0L) listOf(ListeningDuration(currentSongId, durationMs)) else emptyList()
    }
}
