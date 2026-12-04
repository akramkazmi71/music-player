package com.sonicflow.music.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonicflow.music.data.local.database.FavoriteEntity
import com.sonicflow.music.data.local.database.FolderPreferenceEntity
import com.sonicflow.music.data.local.database.LibraryBackupData
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.data.local.database.PlaybackHistoryEntity
import com.sonicflow.music.data.local.database.PlaylistEntity
import com.sonicflow.music.data.local.database.PlaylistSongEntity
import com.sonicflow.music.data.local.database.SongLyricsEntity
import com.sonicflow.music.data.local.database.SongMetadataOverrideEntity
import com.sonicflow.music.data.local.database.SonicFlowDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryBackupTest {
    private lateinit var database: SonicFlowDatabase
    private val dao get() = database.userLibraryDao()

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            SonicFlowDatabase::class.java,
        ).build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun codecRoundTripsEveryLibraryRecordType() {
        val data = sampleBackup()

        assertEquals(data, LibraryBackupCodec.decode(LibraryBackupCodec.encode(data)))
    }

    @Test
    fun restoreReplacesExistingRecordsAcrossAllLibraryTables() = runBlocking {
        dao.addFavorite(FavoriteEntity(songId = 999L, addedAtEpochMs = 1L))
        val backup = sampleBackup()

        dao.replaceLibraryBackup(LibraryBackupCodec.decode(LibraryBackupCodec.encode(backup)))

        assertEquals(backup.favorites, dao.getFavoritesForBackup())
        assertEquals(backup.playbackHistory, dao.getPlaybackHistoryForBackup())
        assertEquals(backup.playlists, dao.getPlaylistsForBackup())
        assertEquals(backup.playlistSongs, dao.getPlaylistSongsForBackup())
        assertEquals(backup.metadataOverrides, dao.getSongMetadataOverrides())
        assertEquals(backup.listeningStatistics, dao.getListeningStatisticsForBackup())
        assertEquals(backup.folderPreferences, dao.getFolderPreferencesForBackup())
        assertEquals(backup.lyrics, dao.getSongLyricsForBackup())
    }

    @Test
    fun malformedBackupIsRejectedBeforeExistingDataCanBeChanged() = runBlocking {
        val existing = FavoriteEntity(songId = 999L, addedAtEpochMs = 1L)
        dao.addFavorite(existing)

        assertThrows(IllegalArgumentException::class.java) {
            LibraryBackupCodec.decode("""{"format":"sonicflow-library-backup","version":2}""")
        }

        assertEquals(listOf(existing), dao.getFavoritesForBackup())
    }

    @Test
    fun databaseFailureRollsBackTheEntireReplacement() = runBlocking {
        val existing = FavoriteEntity(songId = 999L, addedAtEpochMs = 1L)
        dao.addFavorite(existing)
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_backup_lyrics BEFORE INSERT ON song_lyrics
            BEGIN SELECT RAISE(ABORT, 'test failure'); END
            """.trimIndent(),
        )

        assertThrows(Exception::class.java) {
            runBlocking { dao.replaceLibraryBackup(sampleBackup()) }
        }

        assertEquals(listOf(existing), dao.getFavoritesForBackup())
        assertEquals(emptyList<SongLyricsEntity>(), dao.getSongLyricsForBackup())
    }

    private fun sampleBackup() = LibraryBackupData(
        favorites = listOf(FavoriteEntity(songId = 10L, addedAtEpochMs = 101L)),
        playbackHistory = listOf(PlaybackHistoryEntity(id = 1L, songId = 10L, playedAtEpochMs = 102L)),
        playlists = listOf(PlaylistEntity(id = 2L, name = "Road trip", createdAtEpochMs = 103L)),
        playlistSongs = listOf(PlaylistSongEntity(playlistId = 2L, songId = 10L, position = 0)),
        metadataOverrides = listOf(
            SongMetadataOverrideEntity(
                songId = 10L,
                title = "Custom title",
                artist = null,
                album = "Album",
                year = 2024,
                trackNumber = null,
            ),
        ),
        listeningStatistics = listOf(
            ListeningStatisticsEntity(
                songId = 10L,
                playCount = 3L,
                listenedDurationMs = 45_000L,
                lastPlayedAtEpochMs = 104L,
            ),
        ),
        folderPreferences = listOf(
            FolderPreferenceEntity(
                folderPath = "Music/Live",
                includeSubfolders = true,
                isBookmarked = true,
                isExcluded = false,
            ),
        ),
        lyrics = listOf(
            SongLyricsEntity(
                songId = 10L,
                lyricsText = "[00:01.00]First line",
                updatedAtEpochMs = 105L,
                source = "LRCLIB",
                syncOffsetMs = 750L,
            ),
        ),
    )
}
