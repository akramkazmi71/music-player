package com.sonicflow.music.domain.library

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForgottenMusicSelectorTest {
    @Test
    fun includesOnlyTracksWithNoRecentActivityAndOrdersOldestFirst() {
        val now = 1_800_000_000_000L
        val songs = listOf(
            song(id = 1L, dateAddedSeconds = 1_000_000L),
            song(id = 2L, dateAddedSeconds = (now - 10 * DAY_MS) / 1_000),
            song(id = 3L, dateAddedSeconds = (now - 180 * DAY_MS) / 1_000),
            song(id = 4L, dateAddedSeconds = (now - 180 * DAY_MS) / 1_000),
        )
        val statistics = listOf(
            ListeningStatisticsEntity(1L, playCount = 5L, listenedDurationMs = 5_000L, lastPlayedAtEpochMs = now - 120 * DAY_MS),
            ListeningStatisticsEntity(2L, playCount = 2L, listenedDurationMs = 2_000L, lastPlayedAtEpochMs = now - 10 * DAY_MS),
        )

        val selected = ForgottenMusicSelector.select(songs, statistics, now)

        assertEquals(listOf(3L, 4L, 1L), selected.map(Song::id))
    }

    @Test
    fun excludesSongsWithUnknownAddDateUntilTheirPlaybackHistoryIsKnown() {
        val songs = listOf(song(id = 1L, dateAddedSeconds = 0L))

        assertEquals(emptyList<Song>(), ForgottenMusicSelector.select(songs, emptyList(), 1_000_000_000_000L))
    }

    private fun song(id: Long, dateAddedSeconds: Long) = Song(
        id = id,
        title = "Song $id",
        artist = "Artist",
        album = "Album",
        durationMs = 60_000L,
        uri = Uri.parse("content://media/external/audio/media/$id"),
        albumId = 1L,
        dateAdded = dateAddedSeconds,
    )

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1_000
    }
}
