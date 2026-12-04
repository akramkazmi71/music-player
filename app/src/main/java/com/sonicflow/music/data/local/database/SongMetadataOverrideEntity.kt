package com.sonicflow.music.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "song_metadata_overrides")
data class SongMetadataOverrideEntity(
    @PrimaryKey val songId: Long,
    val title: String?,
    val artist: String?,
    val album: String?,
    val year: Int?,
    val trackNumber: Int?,
)
