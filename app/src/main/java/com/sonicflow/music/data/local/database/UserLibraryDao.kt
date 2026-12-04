package com.sonicflow.music.data.local.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface UserLibraryDao {
    @Query("SELECT songId FROM favorites ORDER BY addedAtEpochMs DESC")
    fun observeFavoriteSongIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: Long)

    @Insert
    suspend fun recordPlayback(history: PlaybackHistoryEntity)

    @Query(
        """
        INSERT INTO listening_statistics (songId, playCount, listenedDurationMs, lastPlayedAtEpochMs)
        VALUES (:songId, 1, 0, :playedAtEpochMs)
        ON CONFLICT(songId) DO UPDATE SET
            playCount = playCount + 1,
            lastPlayedAtEpochMs = MAX(lastPlayedAtEpochMs, excluded.lastPlayedAtEpochMs)
        """,
    )
    suspend fun incrementPlayCount(songId: Long, playedAtEpochMs: Long)

    @Query(
        """
        INSERT INTO listening_statistics (songId, playCount, listenedDurationMs, lastPlayedAtEpochMs)
        VALUES (:songId, 0, :durationMs, :playedAtEpochMs)
        ON CONFLICT(songId) DO UPDATE SET
            listenedDurationMs = listenedDurationMs + excluded.listenedDurationMs,
            lastPlayedAtEpochMs = MAX(lastPlayedAtEpochMs, excluded.lastPlayedAtEpochMs)
        """,
    )
    suspend fun addListeningDuration(songId: Long, durationMs: Long, playedAtEpochMs: Long)

    @Query("SELECT * FROM listening_statistics ORDER BY playCount DESC, lastPlayedAtEpochMs DESC")
    fun observeListeningStatistics(): Flow<List<ListeningStatisticsEntity>>

    @Query("SELECT * FROM song_metadata_overrides")
    suspend fun getSongMetadataOverrides(): List<SongMetadataOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSongMetadataOverride(metadata: SongMetadataOverrideEntity)

    @Query("DELETE FROM song_metadata_overrides WHERE songId = :songId")
    suspend fun removeSongMetadataOverride(songId: Long)

    @Query(
        """
        SELECT songId FROM playback_history
        GROUP BY songId
        ORDER BY MAX(playedAtEpochMs) DESC
        """,
    )
    fun observeRecentlyPlayedSongIds(): Flow<List<Long>>

    @Query(
        """
        SELECT songId FROM playback_history
        GROUP BY songId
        ORDER BY COUNT(*) DESC, MAX(playedAtEpochMs) DESC
        """,
    )
    fun observeMostPlayedSongIds(): Flow<List<Long>>

    @Query(
        """
        SELECT playlists.id, playlists.name, COUNT(playlist_songs.songId) AS songCount
        FROM playlists
        LEFT JOIN playlist_songs ON playlists.id = playlist_songs.playlistId
        GROUP BY playlists.id
        ORDER BY playlists.createdAtEpochMs DESC
        """,
    )
    fun observePlaylists(): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId, position")
    fun observePlaylistSongs(): Flow<List<PlaylistSongEntity>>

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deletePlaylistSongs(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: Long): Int

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId)")
    suspend fun playlistContainsSong(playlistId: Long, songId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSong(song: PlaylistSongEntity)

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position")
    suspend fun getPlaylistSongIds(playlistId: Long): List<Long>

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removePlaylistSong(playlistId: Long, songId: Long)

    @Query("SELECT position FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun getPlaylistSongPosition(playlistId: Long, songId: Long): Int?

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun setPlaylistSongPosition(playlistId: Long, songId: Long, position: Int)

    @Query("UPDATE playlist_songs SET position = position - 1 WHERE playlistId = :playlistId AND position > :position")
    suspend fun closePlaylistPositionGap(playlistId: Long, position: Int)

    @Query("UPDATE playlist_songs SET position = position + 1 WHERE playlistId = :playlistId AND position >= :position")
    suspend fun openPlaylistPositionGap(playlistId: Long, position: Int)

    @Transaction
    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        if (!playlistContainsSong(playlistId, songId)) {
            insertPlaylistSong(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    songId = songId,
                    position = nextPlaylistPosition(playlistId),
                ),
            )
        }
    }

    @Transaction
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        songIds.distinct().forEach { songId ->
            addSongToPlaylist(playlistId, songId)
        }
    }

    @Transaction
    suspend fun createPlaylistWithSongs(name: String, createdAtEpochMs: Long, songIds: List<Long>): Long {
        val playlistId = createPlaylist(PlaylistEntity(name = name, createdAtEpochMs = createdAtEpochMs))
        addSongsToPlaylist(playlistId, songIds)
        return playlistId
    }

    @Transaction
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        val position = getPlaylistSongPosition(playlistId, songId) ?: return
        removePlaylistSong(playlistId, songId)
        closePlaylistPositionGap(playlistId, position)
    }

    @Transaction
    suspend fun movePlaylistSong(playlistId: Long, songId: Long, offset: Int) {
        require(offset == -1 || offset == 1)
        val currentPosition = getPlaylistSongPosition(playlistId, songId) ?: return
        val targetPosition = currentPosition + offset
        val songIds = getPlaylistSongIds(playlistId)
        if (targetPosition < 0 || targetPosition >= songIds.size) return

        val adjacentSongId = songIds[targetPosition]
        setPlaylistSongPosition(playlistId, songId, -1)
        setPlaylistSongPosition(playlistId, adjacentSongId, currentPosition)
        setPlaylistSongPosition(playlistId, songId, targetPosition)
    }

    @Transaction
    suspend fun deletePlaylistAndSongs(playlistId: Long) {
        deletePlaylistSongs(playlistId)
        deletePlaylist(playlistId)
    }

    @Query("SELECT * FROM folder_preferences ORDER BY folderPath COLLATE NOCASE")
    fun observeFolderPreferences(): Flow<List<FolderPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFolderPreference(preference: FolderPreferenceEntity)

    @Query("DELETE FROM folder_preferences WHERE folderPath = :folderPath")
    suspend fun deleteFolderPreference(folderPath: String)

    @Query("SELECT * FROM song_lyrics ORDER BY songId")
    fun observeSongLyrics(): Flow<List<SongLyricsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSongLyrics(lyrics: SongLyricsEntity)

    @Query("UPDATE song_lyrics SET syncOffsetMs = :syncOffsetMs WHERE songId = :songId")
    suspend fun updateLyricsSyncOffset(songId: Long, syncOffsetMs: Long): Int

    @Query("DELETE FROM song_lyrics WHERE songId = :songId")
    suspend fun deleteSongLyrics(songId: Long)

    @Query("SELECT * FROM favorites ORDER BY songId")
    suspend fun getFavoritesForBackup(): List<FavoriteEntity>

    @Query("SELECT * FROM playback_history ORDER BY id")
    suspend fun getPlaybackHistoryForBackup(): List<PlaybackHistoryEntity>

    @Query("SELECT * FROM playlists ORDER BY id")
    suspend fun getPlaylistsForBackup(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId, position")
    suspend fun getPlaylistSongsForBackup(): List<PlaylistSongEntity>

    @Query("SELECT * FROM listening_statistics ORDER BY songId")
    suspend fun getListeningStatisticsForBackup(): List<ListeningStatisticsEntity>

    @Query("SELECT * FROM folder_preferences ORDER BY folderPath")
    suspend fun getFolderPreferencesForBackup(): List<FolderPreferenceEntity>

    @Query("SELECT * FROM song_lyrics ORDER BY songId")
    suspend fun getSongLyricsForBackup(): List<SongLyricsEntity>

    @Transaction
    suspend fun createLibraryBackupData(): LibraryBackupData = LibraryBackupData(
        favorites = getFavoritesForBackup(),
        playbackHistory = getPlaybackHistoryForBackup(),
        playlists = getPlaylistsForBackup(),
        playlistSongs = getPlaylistSongsForBackup(),
        metadataOverrides = getSongMetadataOverrides(),
        listeningStatistics = getListeningStatisticsForBackup(),
        folderPreferences = getFolderPreferencesForBackup(),
        lyrics = getSongLyricsForBackup(),
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoritesForBackup(items: List<FavoriteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaybackHistoryForBackup(items: List<PlaybackHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistsForBackup(items: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistSongsForBackup(items: List<PlaylistSongEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetadataOverridesForBackup(items: List<SongMetadataOverrideEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListeningStatisticsForBackup(items: List<ListeningStatisticsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolderPreferencesForBackup(items: List<FolderPreferenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyricsForBackup(items: List<SongLyricsEntity>)

    @Query("DELETE FROM playlist_songs")
    suspend fun clearPlaylistSongsForBackup()

    @Query("DELETE FROM playlists")
    suspend fun clearPlaylistsForBackup()

    @Query("DELETE FROM favorites")
    suspend fun clearFavoritesForBackup()

    @Query("DELETE FROM playback_history")
    suspend fun clearPlaybackHistoryForBackup()

    @Query("DELETE FROM song_metadata_overrides")
    suspend fun clearMetadataOverridesForBackup()

    @Query("DELETE FROM listening_statistics")
    suspend fun clearListeningStatisticsForBackup()

    @Query("DELETE FROM folder_preferences")
    suspend fun clearFolderPreferencesForBackup()

    @Query("DELETE FROM song_lyrics")
    suspend fun clearLyricsForBackup()

    @Transaction
    suspend fun replaceLibraryBackup(data: LibraryBackupData) {
        clearPlaylistSongsForBackup()
        clearPlaylistsForBackup()
        clearFavoritesForBackup()
        clearPlaybackHistoryForBackup()
        clearMetadataOverridesForBackup()
        clearListeningStatisticsForBackup()
        clearFolderPreferencesForBackup()
        clearLyricsForBackup()
        if (data.playlists.isNotEmpty()) insertPlaylistsForBackup(data.playlists)
        if (data.playlistSongs.isNotEmpty()) insertPlaylistSongsForBackup(data.playlistSongs)
        if (data.favorites.isNotEmpty()) insertFavoritesForBackup(data.favorites)
        if (data.playbackHistory.isNotEmpty()) insertPlaybackHistoryForBackup(data.playbackHistory)
        if (data.metadataOverrides.isNotEmpty()) insertMetadataOverridesForBackup(data.metadataOverrides)
        if (data.listeningStatistics.isNotEmpty()) insertListeningStatisticsForBackup(data.listeningStatistics)
        if (data.folderPreferences.isNotEmpty()) insertFolderPreferencesForBackup(data.folderPreferences)
        if (data.lyrics.isNotEmpty()) insertLyricsForBackup(data.lyrics)
    }
}
