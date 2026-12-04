package com.sonicflow.music.data.repository

import android.content.Context
import com.sonicflow.music.data.local.database.FavoriteEntity
import com.sonicflow.music.data.local.database.FolderPreferenceEntity
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.data.local.database.LibraryBackupData
import com.sonicflow.music.data.local.database.PlaylistEntity
import com.sonicflow.music.data.local.database.PlaylistSummary
import com.sonicflow.music.data.local.database.PlaybackHistoryEntity
import com.sonicflow.music.data.local.database.SongMetadataOverrideEntity
import com.sonicflow.music.data.local.database.SongLyricsEntity
import com.sonicflow.music.data.local.database.LYRICS_SYNC_OFFSET_LIMIT_MS
import com.sonicflow.music.data.local.database.SonicFlowDatabase
import kotlinx.coroutines.flow.Flow

class UserLibraryRepository(context: Context) {
    private val dao = SonicFlowDatabase.getInstance(context).userLibraryDao()

    val favoriteSongIds: Flow<List<Long>> = dao.observeFavoriteSongIds()
    val recentlyPlayedSongIds: Flow<List<Long>> = dao.observeRecentlyPlayedSongIds()
    val mostPlayedSongIds: Flow<List<Long>> = dao.observeMostPlayedSongIds()
    val playlists: Flow<List<PlaylistSummary>> = dao.observePlaylists()
    val playlistSongs = dao.observePlaylistSongs()
    val listeningStatistics: Flow<List<ListeningStatisticsEntity>> = dao.observeListeningStatistics()
    val folderPreferences: Flow<List<FolderPreferenceEntity>> = dao.observeFolderPreferences()
    val songLyrics: Flow<List<SongLyricsEntity>> = dao.observeSongLyrics()

    suspend fun saveLyrics(songId: Long, text: String, source: String = "Local") {
        require(text.isNotBlank()) { "Lyrics cannot be empty." }
        require(source.isNotBlank()) { "Lyrics source cannot be empty." }
        dao.saveSongLyrics(
            SongLyricsEntity(
                songId = songId,
                lyricsText = text,
                updatedAtEpochMs = System.currentTimeMillis(),
                source = source,
            ),
        )
    }

    suspend fun deleteLyrics(songId: Long) {
        dao.deleteSongLyrics(songId)
    }

    suspend fun setLyricsSyncOffset(songId: Long, syncOffsetMs: Long) {
        require(syncOffsetMs in -LYRICS_SYNC_OFFSET_LIMIT_MS..LYRICS_SYNC_OFFSET_LIMIT_MS) {
            "Lyrics timing adjustment must be between -10 and +10 seconds."
        }
        check(dao.updateLyricsSyncOffset(songId, syncOffsetMs) == 1) {
            "Lyrics are no longer available for this song."
        }
    }

    suspend fun saveFolderPreference(preference: FolderPreferenceEntity) {
        require(preference.folderPath.isNotBlank()) { "Folder path cannot be empty." }
        dao.saveFolderPreference(preference)
    }

    suspend fun setFavorite(songId: Long, isFavorite: Boolean) {
        if (isFavorite) {
            dao.addFavorite(FavoriteEntity(songId, System.currentTimeMillis()))
        } else {
            dao.removeFavorite(songId)
        }
    }

    suspend fun recordPlayback(songId: Long) {
        val playedAt = System.currentTimeMillis()
        dao.recordPlayback(PlaybackHistoryEntity(songId = songId, playedAtEpochMs = playedAt))
        dao.incrementPlayCount(songId, playedAt)
    }

    suspend fun recordListeningDuration(songId: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        dao.addListeningDuration(songId, durationMs, System.currentTimeMillis())
    }

    suspend fun getSongMetadataOverrides(): Map<Long, SongMetadataOverrideEntity> =
        dao.getSongMetadataOverrides().associateBy(SongMetadataOverrideEntity::songId)

    suspend fun createLibraryBackup(): LibraryBackupData = dao.createLibraryBackupData()

    suspend fun restoreLibraryBackup(data: LibraryBackupData) {
        dao.replaceLibraryBackup(data)
    }

    suspend fun saveSongMetadata(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        year: Int?,
        trackNumber: Int?,
    ) {
        require(title.isNotBlank()) { "Song title cannot be empty." }
        dao.saveSongMetadataOverride(
            SongMetadataOverrideEntity(
                songId = songId,
                title = title.trim(),
                artist = artist.trim(),
                album = album.trim(),
                year = year,
                trackNumber = trackNumber,
            ),
        )
    }

    suspend fun createPlaylist(name: String): Long {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Playlist name cannot be empty." }
        return dao.createPlaylist(
            PlaylistEntity(name = normalizedName, createdAtEpochMs = System.currentTimeMillis()),
        )
    }

    suspend fun createPlaylist(name: String, songIds: List<Long>): Long {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Playlist name cannot be empty." }
        return dao.createPlaylistWithSongs(
            name = normalizedName,
            createdAtEpochMs = System.currentTimeMillis(),
            songIds = songIds,
        )
    }

    suspend fun importPlaylist(name: String, songIds: List<Long>): Long {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Playlist name cannot be empty." }
        return dao.createPlaylistWithSongs(
            name = normalizedName,
            createdAtEpochMs = System.currentTimeMillis(),
            songIds = songIds,
        )
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        dao.addSongToPlaylist(playlistId, songId)
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Playlist name cannot be empty." }
        dao.renamePlaylist(playlistId, normalizedName)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistAndSongs(playlistId)
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun moveSongInPlaylist(playlistId: Long, songId: Long, offset: Int) {
        dao.movePlaylistSong(playlistId, songId, offset)
    }

    suspend fun getPlaylistSongIds(playlistId: Long): List<Long> = dao.getPlaylistSongIds(playlistId)
}
