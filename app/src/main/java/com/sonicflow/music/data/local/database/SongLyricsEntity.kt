package com.sonicflow.music.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

const val LYRICS_SYNC_OFFSET_LIMIT_MS = 10_000L

@Entity(tableName = "song_lyrics")
data class SongLyricsEntity(
    @PrimaryKey val songId: Long,
    val lyricsText: String,
    val updatedAtEpochMs: Long,
    val source: String = "Local",
    val syncOffsetMs: Long = 0L,
)
