package com.sonicflow.music.data.local.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistDaoTest {
    private lateinit var database: SonicFlowDatabase
    private lateinit var dao: UserLibraryDao

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            SonicFlowDatabase::class.java,
        ).build()
        dao = database.userLibraryDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun playlistCanBeReorderedRenamedAndDeletedWithoutLeavingSongRows() = runBlocking {
        val playlistId = dao.createPlaylist(PlaylistEntity(name = "Road trip", createdAtEpochMs = 1L))
        dao.addSongToPlaylist(playlistId, 10L)
        dao.addSongToPlaylist(playlistId, 20L)
        dao.addSongToPlaylist(playlistId, 30L)
        dao.addSongToPlaylist(playlistId, 20L)

        assertEquals(listOf(10L, 20L, 30L), dao.getPlaylistSongIds(playlistId))

        dao.movePlaylistSong(playlistId, songId = 30L, offset = -1)
        assertEquals(listOf(10L, 30L, 20L), dao.getPlaylistSongIds(playlistId))

        dao.removeSongFromPlaylist(playlistId, songId = 30L)
        assertEquals(listOf(10L, 20L), dao.getPlaylistSongIds(playlistId))

        dao.renamePlaylist(playlistId, "Commute")
        assertEquals("Commute", dao.observePlaylists().first().single().name)

        dao.deletePlaylistAndSongs(playlistId)
        assertTrue(dao.getPlaylistSongIds(playlistId).isEmpty())
        assertTrue(dao.observePlaylists().first().isEmpty())
    }

    @Test
    fun importedPlaylistCreatesPlaylistAndOrderedUniqueTracksInOneTransaction() = runBlocking {
        val playlistId = dao.createPlaylistWithSongs(
            name = "Imported",
            createdAtEpochMs = 10L,
            songIds = listOf(7L, 3L, 7L, 11L),
        )

        assertEquals(listOf(7L, 3L, 11L), dao.getPlaylistSongIds(playlistId))
        assertEquals("Imported", dao.observePlaylists().first().single().name)
    }

    @Test
    fun folderPreferencesPersistBookmarksExclusionsAndSubfolderChoice() = runBlocking {
        dao.saveFolderPreference(
            FolderPreferenceEntity(
                folderPath = "Music/Podcasts",
                includeSubfolders = true,
                isBookmarked = true,
                isExcluded = true,
            ),
        )

        assertEquals(
            listOf(FolderPreferenceEntity("Music/Podcasts", true, true, true)),
            dao.observeFolderPreferences().first(),
        )
    }

    @Test
    fun lyricsPersistAgainstStableSongIds() = runBlocking {
        val lyrics = SongLyricsEntity(
            songId = 52L,
            lyricsText = "[00:01.00]Start",
            updatedAtEpochMs = 99L,
            syncOffsetMs = 500L,
        )
        dao.saveSongLyrics(lyrics)
        assertEquals(1, dao.updateLyricsSyncOffset(songId = 52L, syncOffsetMs = -500L))

        assertEquals(listOf(lyrics.copy(syncOffsetMs = -500L)), dao.observeSongLyrics().first())
    }
}
