package com.sonicflow.music.data.backup

import com.sonicflow.music.data.local.database.FavoriteEntity
import com.sonicflow.music.data.local.database.FolderPreferenceEntity
import com.sonicflow.music.data.local.database.LibraryBackupData
import com.sonicflow.music.data.local.database.LYRICS_SYNC_OFFSET_LIMIT_MS
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.data.local.database.PlaybackHistoryEntity
import com.sonicflow.music.data.local.database.PlaylistEntity
import com.sonicflow.music.data.local.database.PlaylistSongEntity
import com.sonicflow.music.data.local.database.SongLyricsEntity
import com.sonicflow.music.data.local.database.SongMetadataOverrideEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.StandardCharsets

object LibraryBackupCodec {
    const val MAX_BACKUP_SIZE_BYTES = 20 * 1024 * 1024
    private const val FORMAT_NAME = "sonicflow-library-backup"
    private const val FORMAT_VERSION = 1
    private const val MAX_ROWS_PER_TABLE = 250_000

    fun encode(data: LibraryBackupData): String {
        data.validate()
        val encoded = JSONObject()
            .put("format", FORMAT_NAME)
            .put("version", FORMAT_VERSION)
            .put("exportedAtEpochMs", System.currentTimeMillis())
            .put("favorites", JSONArray().apply {
                data.favorites.forEach { item ->
                    put(JSONObject().put("songId", item.songId).put("addedAtEpochMs", item.addedAtEpochMs))
                }
            })
            .put("playbackHistory", JSONArray().apply {
                data.playbackHistory.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("songId", item.songId)
                            .put("playedAtEpochMs", item.playedAtEpochMs),
                    )
                }
            })
            .put("playlists", JSONArray().apply {
                data.playlists.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("name", item.name)
                            .put("createdAtEpochMs", item.createdAtEpochMs),
                    )
                }
            })
            .put("playlistSongs", JSONArray().apply {
                data.playlistSongs.forEach { item ->
                    put(
                        JSONObject()
                            .put("playlistId", item.playlistId)
                            .put("songId", item.songId)
                            .put("position", item.position),
                    )
                }
            })
            .put("metadataOverrides", JSONArray().apply {
                data.metadataOverrides.forEach { item ->
                    put(
                        JSONObject()
                            .put("songId", item.songId)
                            .put("title", item.title)
                            .put("artist", item.artist)
                            .put("album", item.album)
                            .put("year", item.year)
                            .put("trackNumber", item.trackNumber),
                    )
                }
            })
            .put("listeningStatistics", JSONArray().apply {
                data.listeningStatistics.forEach { item ->
                    put(
                        JSONObject()
                            .put("songId", item.songId)
                            .put("playCount", item.playCount)
                            .put("listenedDurationMs", item.listenedDurationMs)
                            .put("lastPlayedAtEpochMs", item.lastPlayedAtEpochMs),
                    )
                }
            })
            .put("folderPreferences", JSONArray().apply {
                data.folderPreferences.forEach { item ->
                    put(
                        JSONObject()
                            .put("folderPath", item.folderPath)
                            .put("includeSubfolders", item.includeSubfolders)
                            .put("isBookmarked", item.isBookmarked)
                            .put("isExcluded", item.isExcluded),
                    )
                }
            })
            .put("lyrics", JSONArray().apply {
                data.lyrics.forEach { item ->
                    put(
                        JSONObject()
                            .put("songId", item.songId)
                            .put("lyricsText", item.lyricsText)
                            .put("updatedAtEpochMs", item.updatedAtEpochMs)
                            .put("source", item.source)
                            .put("syncOffsetMs", item.syncOffsetMs),
                    )
                }
            })
            .toString()
        require(encoded.toByteArray(StandardCharsets.UTF_8).size <= MAX_BACKUP_SIZE_BYTES) {
            "Library backup is larger than 20 MB."
        }
        return encoded
    }

    fun decode(encoded: String): LibraryBackupData {
        try {
            require(encoded.toByteArray(StandardCharsets.UTF_8).size <= MAX_BACKUP_SIZE_BYTES) {
                "Library backup is larger than 20 MB."
            }
            val root = JSONObject(encoded)
            require(root.getString("format") == FORMAT_NAME) { "This file is not a SonicFlow library backup." }
            require(root.getInt("version") == FORMAT_VERSION) { "This backup format version is not supported." }

            val data = LibraryBackupData(
                favorites = root.array("favorites") { item ->
                    FavoriteEntity(item.getLong("songId"), item.getLong("addedAtEpochMs"))
                },
                playbackHistory = root.array("playbackHistory") { item ->
                    PlaybackHistoryEntity(
                        id = item.getLong("id"),
                        songId = item.getLong("songId"),
                        playedAtEpochMs = item.getLong("playedAtEpochMs"),
                    )
                },
                playlists = root.array("playlists") { item ->
                    PlaylistEntity(
                        id = item.getLong("id"),
                        name = item.getString("name"),
                        createdAtEpochMs = item.getLong("createdAtEpochMs"),
                    )
                },
                playlistSongs = root.array("playlistSongs") { item ->
                    PlaylistSongEntity(
                        playlistId = item.getLong("playlistId"),
                        songId = item.getLong("songId"),
                        position = item.getInt("position"),
                    )
                },
                metadataOverrides = root.array("metadataOverrides") { item ->
                    SongMetadataOverrideEntity(
                        songId = item.getLong("songId"),
                        title = item.nullableString("title"),
                        artist = item.nullableString("artist"),
                        album = item.nullableString("album"),
                        year = item.nullableInt("year"),
                        trackNumber = item.nullableInt("trackNumber"),
                    )
                },
                listeningStatistics = root.array("listeningStatistics") { item ->
                    ListeningStatisticsEntity(
                        songId = item.getLong("songId"),
                        playCount = item.getLong("playCount"),
                        listenedDurationMs = item.getLong("listenedDurationMs"),
                        lastPlayedAtEpochMs = item.getLong("lastPlayedAtEpochMs"),
                    )
                },
                folderPreferences = root.array("folderPreferences") { item ->
                    FolderPreferenceEntity(
                        folderPath = item.getString("folderPath"),
                        includeSubfolders = item.getBoolean("includeSubfolders"),
                        isBookmarked = item.getBoolean("isBookmarked"),
                        isExcluded = item.getBoolean("isExcluded"),
                    )
                },
                lyrics = root.array("lyrics") { item ->
                    SongLyricsEntity(
                        songId = item.getLong("songId"),
                        lyricsText = item.getString("lyricsText"),
                        updatedAtEpochMs = item.getLong("updatedAtEpochMs"),
                        source = item.getString("source"),
                        syncOffsetMs = if (item.has("syncOffsetMs")) item.getLong("syncOffsetMs") else 0L,
                    )
                },
            )
            data.validate()
            return data
        } catch (error: JSONException) {
            throw IllegalArgumentException("The selected backup file is malformed.", error)
        }
    }

    private inline fun <T> JSONObject.array(
        name: String,
        parse: (JSONObject) -> T,
    ): List<T> {
        val array = getJSONArray(name)
        require(array.length() <= MAX_ROWS_PER_TABLE) { "Backup contains too many $name records." }
        return List(array.length()) { index -> parse(array.getJSONObject(index)) }
    }

    private fun JSONObject.nullableString(name: String): String? =
        if (isNull(name)) null else getString(name)

    private fun JSONObject.nullableInt(name: String): Int? =
        if (isNull(name)) null else getInt(name)

    private fun LibraryBackupData.validate() {
        require(
            listOf(
                favorites.size,
                playbackHistory.size,
                playlists.size,
                playlistSongs.size,
                metadataOverrides.size,
                listeningStatistics.size,
                folderPreferences.size,
                lyrics.size,
            ).all { it <= MAX_ROWS_PER_TABLE },
        ) { "Backup contains too many records in a library table." }
        require(favorites.all { it.songId > 0 })
        require(playbackHistory.all { it.id > 0 && it.songId > 0 }) {
            "Backup play history contains an invalid record."
        }
        require(playlists.all { it.id > 0 && it.name.isNotBlank() })
        require(playlistSongs.all { it.playlistId > 0 && it.songId > 0 && it.position >= 0 })
        require(metadataOverrides.all { it.songId > 0 })
        require(listeningStatistics.all {
            it.songId > 0 && it.playCount >= 0 && it.listenedDurationMs >= 0
        })
        require(folderPreferences.all { it.folderPath.isNotBlank() })
        require(lyrics.all {
            it.songId > 0 && it.lyricsText.isNotBlank() && it.source.isNotBlank() &&
                it.syncOffsetMs in -LYRICS_SYNC_OFFSET_LIMIT_MS..LYRICS_SYNC_OFFSET_LIMIT_MS
        })
        require(favorites.map(FavoriteEntity::songId).distinct().size == favorites.size)
        require(playbackHistory.map(PlaybackHistoryEntity::id).distinct().size == playbackHistory.size)
        require(playlists.map(PlaylistEntity::id).distinct().size == playlists.size)
        require(playlistSongs.map { it.playlistId to it.songId }.distinct().size == playlistSongs.size)
        require(playlistSongs.map { it.playlistId to it.position }.distinct().size == playlistSongs.size) {
            "Backup playlist entries contain duplicate positions."
        }
        require(metadataOverrides.map(SongMetadataOverrideEntity::songId).distinct().size == metadataOverrides.size)
        require(listeningStatistics.map(ListeningStatisticsEntity::songId).distinct().size == listeningStatistics.size)
        require(folderPreferences.map(FolderPreferenceEntity::folderPath).distinct().size == folderPreferences.size)
        require(lyrics.map(SongLyricsEntity::songId).distinct().size == lyrics.size)
        val playlistIds = playlists.mapTo(mutableSetOf(), PlaylistEntity::id)
        require(playlistSongs.all { it.playlistId in playlistIds }) {
            "Backup playlist entries refer to a missing playlist."
        }
    }
}
