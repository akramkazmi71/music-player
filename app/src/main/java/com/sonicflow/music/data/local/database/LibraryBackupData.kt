package com.sonicflow.music.data.local.database

data class LibraryBackupData(
    val favorites: List<FavoriteEntity>,
    val playbackHistory: List<PlaybackHistoryEntity>,
    val playlists: List<PlaylistEntity>,
    val playlistSongs: List<PlaylistSongEntity>,
    val metadataOverrides: List<SongMetadataOverrideEntity>,
    val listeningStatistics: List<ListeningStatisticsEntity>,
    val folderPreferences: List<FolderPreferenceEntity>,
    val lyrics: List<SongLyricsEntity>,
)
