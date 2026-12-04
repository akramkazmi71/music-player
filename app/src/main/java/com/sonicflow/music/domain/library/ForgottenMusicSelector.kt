package com.sonicflow.music.domain.library

import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.domain.model.Song

object ForgottenMusicSelector {
    const val DEFAULT_INACTIVITY_PERIOD_MS = 90L * 24 * 60 * 60 * 1_000

    fun select(
        songs: List<Song>,
        statistics: List<ListeningStatisticsEntity>,
        nowEpochMs: Long,
        inactivityPeriodMs: Long = DEFAULT_INACTIVITY_PERIOD_MS,
    ): List<Song> {
        require(nowEpochMs >= 0L)
        require(inactivityPeriodMs > 0L)
        val cutoff = (nowEpochMs - inactivityPeriodMs).coerceAtLeast(0L)
        val statisticsBySongId = statistics.associateBy(ListeningStatisticsEntity::songId)

        return songs.mapNotNull { song ->
            val stats = statisticsBySongId[song.id]
            val lastPlayedAt = stats?.lastPlayedAtEpochMs?.takeIf { it > 0L }
            val lastActivityAt = lastPlayedAt ?: song.dateAdded
                .takeIf { it > 0L }
                ?.let { seconds ->
                    if (seconds > Long.MAX_VALUE / 1_000L) Long.MAX_VALUE else seconds * 1_000L
                }
            if (lastActivityAt != null && lastActivityAt <= cutoff) song to lastActivityAt else null
        }.sortedWith(
            compareBy<Pair<Song, Long>> { it.second }
                .thenBy { it.first.title.lowercase() }
                .thenBy { it.first.id },
        ).map { it.first }
    }
}
