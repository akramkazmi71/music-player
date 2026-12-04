package com.sonicflow.music.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sonicflow.music.data.repository.MusicRepository
import com.sonicflow.music.data.repository.UserLibraryRepository
import com.sonicflow.music.data.local.database.PlaylistSummary
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.data.local.database.FolderPreferenceEntity
import com.sonicflow.music.data.local.database.PlaylistSongEntity
import com.sonicflow.music.data.local.database.SongLyricsEntity
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.domain.model.FolderExclusion
import com.sonicflow.music.domain.playlist.M3uEntry
import com.sonicflow.music.domain.playlist.M3uPlaylistCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlaylistImportResult(
    val importedSongs: Int,
    val skippedEntries: Int,
)

class MusicLibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)
    private val userLibraryRepository = UserLibraryRepository(application)
    private val mutableSongs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = mutableSongs.asStateFlow()
    private val mutableAllScannedSongs = MutableStateFlow<List<Song>>(emptyList())
    val allScannedSongs: StateFlow<List<Song>> = mutableAllScannedSongs.asStateFlow()
    private val mutableFolderPreferences = MutableStateFlow<Map<String, FolderPreferenceEntity>>(emptyMap())
    val folderPreferences: StateFlow<Map<String, FolderPreferenceEntity>> = mutableFolderPreferences.asStateFlow()
    private val mutableFavoriteSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val favoriteSongIds: StateFlow<Set<Long>> = mutableFavoriteSongIds.asStateFlow()
    private val mutablePlaylists = MutableStateFlow<List<PlaylistSummary>>(emptyList())
    val playlists: StateFlow<List<PlaylistSummary>> = mutablePlaylists.asStateFlow()
    private val mutablePlaylistSongs = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())
    val playlistSongs: StateFlow<Map<Long, List<Long>>> = mutablePlaylistSongs.asStateFlow()
    private val mutableListeningStatistics = MutableStateFlow<List<ListeningStatisticsEntity>>(emptyList())
    val listeningStatistics: StateFlow<List<ListeningStatisticsEntity>> = mutableListeningStatistics.asStateFlow()
    private val mutableSongLyrics = MutableStateFlow<Map<Long, SongLyricsEntity>>(emptyMap())
    val songLyrics: StateFlow<Map<Long, SongLyricsEntity>> = mutableSongLyrics.asStateFlow()
    private val mutableRecentlyPlayedSongIds = MutableStateFlow<List<Long>>(emptyList())
    val recentlyPlayedSongIds: StateFlow<List<Long>> = mutableRecentlyPlayedSongIds.asStateFlow()
    private val mutableMostPlayedSongIds = MutableStateFlow<List<Long>>(emptyList())
    val mostPlayedSongIds: StateFlow<List<Long>> = mutableMostPlayedSongIds.asStateFlow()
    private val mutableLoading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = mutableLoading.asStateFlow()
    private val mutableHasScanned = MutableStateFlow(false)
    val hasScanned: StateFlow<Boolean> = mutableHasScanned.asStateFlow()
    private val mutableError = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = mutableError.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                userLibraryRepository.favoriteSongIds.collect { ids ->
                    mutableFavoriteSongIds.value = ids.toSet()
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Saved favorites could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.playlists.collect { items ->
                    mutablePlaylists.value = items
                    val remainingIds = items.mapTo(mutableSetOf(), PlaylistSummary::id)
                    mutablePlaylistSongs.value = mutablePlaylistSongs.value.filterKeys { it in remainingIds }
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Saved playlists could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.playlistSongs.collect { entries ->
                    mutablePlaylistSongs.value = entries
                        .groupBy(PlaylistSongEntity::playlistId)
                        .mapValues { (_, songs) -> songs.sortedBy(PlaylistSongEntity::position).map(PlaylistSongEntity::songId) }
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Playlist contents could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.recentlyPlayedSongIds.collect { ids ->
                    mutableRecentlyPlayedSongIds.value = ids
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Playback history could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.mostPlayedSongIds.collect { ids ->
                    mutableMostPlayedSongIds.value = ids
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Most-played songs could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.listeningStatistics.collect { statistics ->
                    mutableListeningStatistics.value = statistics
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Listening statistics could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.folderPreferences.collect { preferences ->
                    mutableFolderPreferences.value = preferences.associateBy(FolderPreferenceEntity::folderPath)
                    applyFolderExclusions()
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Folder preferences could not be loaded."
            }
        }
        viewModelScope.launch {
            try {
                userLibraryRepository.songLyrics.collect { entries ->
                    mutableSongLyrics.value = entries.associateBy(SongLyricsEntity::songId)
                }
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Saved lyrics could not be loaded."
            }
        }
    }

    suspend fun saveLyrics(songId: Long, text: String, source: String = "Local") =
        userLibraryRepository.saveLyrics(songId, text, source)

    suspend fun setLyricsSyncOffset(songId: Long, syncOffsetMs: Long) =
        userLibraryRepository.setLyricsSyncOffset(songId, syncOffsetMs)

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            try {
                userLibraryRepository.setFavorite(
                    songId = songId,
                    isFavorite = songId !in mutableFavoriteSongIds.value,
                )
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The favorite could not be updated."
            }
        }
    }

    fun recordPlayback(songId: Long) {
        viewModelScope.launch {
            try {
                userLibraryRepository.recordPlayback(songId)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Playback history could not be saved."
            }
        }
    }

    fun recordListeningDuration(songId: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        viewModelScope.launch {
            try {
                userLibraryRepository.recordListeningDuration(songId, durationMs)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Listening time could not be saved."
            }
        }
    }

    fun updateSongMetadata(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        year: Int?,
        trackNumber: Int?,
    ) {
        viewModelScope.launch {
            try {
                userLibraryRepository.saveSongMetadata(songId, title, artist, album, year, trackNumber)
                val update = { song: Song ->
                    if (song.id != songId) song else song.copy(
                        title = title.trim(),
                        artist = artist.trim(),
                        album = album.trim(),
                        year = year,
                        trackNumber = trackNumber,
                    )
                }
                mutableSongs.value = mutableSongs.value.map(update)
                mutableAllScannedSongs.value = mutableAllScannedSongs.value.map(update)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Song metadata could not be saved."
            }
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            try {
                userLibraryRepository.createPlaylist(name)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The playlist could not be created."
            }
        }
    }

    fun createPlaylist(name: String, songIds: List<Long>) {
        viewModelScope.launch {
            try {
                userLibraryRepository.createPlaylist(name, songIds)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The folder playlist could not be created."
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            try {
                userLibraryRepository.addSongToPlaylist(playlistId, songId)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The song could not be added to the playlist."
            }
        }
    }

    suspend fun importM3uPlaylist(name: String, entries: List<M3uEntry>): PlaylistImportResult {
        require(entries.isNotEmpty()) { "The playlist file contains no tracks." }
        val currentSongs = mutableAllScannedSongs.value
        val resolvedIds = entries.mapNotNull { entry -> resolvePlaylistEntry(entry, currentSongs) }
        val uniqueIds = resolvedIds.distinct()
        userLibraryRepository.importPlaylist(name, uniqueIds)
        return PlaylistImportResult(
            importedSongs = uniqueIds.size,
            skippedEntries = entries.size - uniqueIds.size,
        )
    }

    suspend fun exportM3uPlaylist(playlistId: Long): String {
        val songsById = mutableAllScannedSongs.value.associateBy(Song::id)
        val playlistSongs = userLibraryRepository.getPlaylistSongIds(playlistId).mapNotNull(songsById::get)
        require(playlistSongs.isNotEmpty()) { "This playlist has no available songs to export." }
        return M3uPlaylistCodec.encode(
            playlistSongs.map { song ->
                M3uEntry(
                    location = song.filePath ?: song.uri.toString(),
                    durationSeconds = song.durationMs / 1_000L,
                    title = "${song.artist} - ${song.title}",
                )
            },
        )
    }

    private fun resolvePlaylistEntry(entry: M3uEntry, songs: List<Song>): Long? {
        songs.singleOrNull { it.uri.toString() == entry.location }?.let { return it.id }
        val parsedUri = Uri.parse(entry.location)
        if (parsedUri.scheme != null && !parsedUri.scheme.equals("file", ignoreCase = true)) return null
        val path = (if (parsedUri.scheme.equals("file", ignoreCase = true)) parsedUri.path else entry.location)
            ?.let(Uri::decode)
            ?.replace('\\', '/')
            ?.trimEnd('/')
            ?: return null
        val normalizedLocation = path.lowercase()
        val filename = path.substringAfterLast('/').takeIf(String::isNotBlank) ?: return null
        val filenameMatches = songs.filter { it.displayName.equals(filename, ignoreCase = true) }
        if (filenameMatches.isEmpty()) return null

        val pathMatches = filenameMatches.filter { song ->
            val relativePath = listOf(song.folderPath.trim('/'), song.displayName)
                .filter(String::isNotBlank)
                .joinToString("/")
                .lowercase()
            normalizedLocation == relativePath || normalizedLocation.endsWith("/$relativePath")
        }
        val candidates = pathMatches.ifEmpty { filenameMatches }
        if (candidates.size == 1) return candidates.single().id
        val entryTitle = entry.title?.trim()?.lowercase() ?: return null
        return candidates.singleOrNull { song ->
            entryTitle == song.title.lowercase() ||
                entryTitle == "${song.artist} - ${song.title}".lowercase()
        }?.id
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            try {
                userLibraryRepository.renamePlaylist(playlistId, name)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The playlist could not be renamed."
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            try {
                userLibraryRepository.deletePlaylist(playlistId)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The playlist could not be deleted."
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            try {
                userLibraryRepository.removeSongFromPlaylist(playlistId, songId)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The song could not be removed from the playlist."
            }
        }
    }

    fun moveSongInPlaylist(playlistId: Long, songId: Long, offset: Int) {
        viewModelScope.launch {
            try {
                userLibraryRepository.moveSongInPlaylist(playlistId, songId, offset)
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Playlist order could not be updated."
            }
        }
    }

    fun updateFolderPreference(
        folderPath: String,
        includeSubfolders: Boolean? = null,
        isBookmarked: Boolean? = null,
        isExcluded: Boolean? = null,
    ) {
        viewModelScope.launch {
            try {
                val current = mutableFolderPreferences.value[folderPath] ?: FolderPreferenceEntity(folderPath)
                userLibraryRepository.saveFolderPreference(
                    current.copy(
                        includeSubfolders = includeSubfolders ?: current.includeSubfolders,
                        isBookmarked = isBookmarked ?: current.isBookmarked,
                        isExcluded = isExcluded ?: current.isExcluded,
                    ),
                )
            } catch (error: Exception) {
                mutableError.value = error.message ?: "Folder preference could not be saved."
            }
        }
    }

    private fun applyFolderExclusions() {
        val excludedPaths = mutableFolderPreferences.value.values
            .filter(FolderPreferenceEntity::isExcluded)
            .map(FolderPreferenceEntity::folderPath)
        mutableSongs.value = mutableAllScannedSongs.value.filter { song ->
            !FolderExclusion.excludes(song.folderPath, excludedPaths)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            mutableLoading.value = true
            mutableError.value = null
            try {
                val scannedSongs = withContext(Dispatchers.IO) { repository.scanSongs() }
                val overrides = userLibraryRepository.getSongMetadataOverrides()
                mutableAllScannedSongs.value = scannedSongs.map { song ->
                    val metadata = overrides[song.id] ?: return@map song
                    song.copy(
                        title = metadata.title ?: song.title,
                        artist = metadata.artist ?: song.artist,
                        album = metadata.album ?: song.album,
                        year = metadata.year,
                        trackNumber = metadata.trackNumber,
                    )
                }
                applyFolderExclusions()
                mutableHasScanned.value = true
            } catch (error: SecurityException) {
                mutableError.value = "Music access was denied. Allow audio access to scan your library."
            } catch (error: Exception) {
                mutableError.value = error.message ?: "The music library could not be scanned."
            } finally {
                mutableLoading.value = false
            }
        }
    }
}
