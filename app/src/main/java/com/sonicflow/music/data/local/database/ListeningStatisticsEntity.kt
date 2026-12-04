package com.sonicflow.music.data.local.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "listening_statistics",
    indices = [Index("playCount"), Index("lastPlayedAtEpochMs")],
)
data class ListeningStatisticsEntity(
    @PrimaryKey val songId: Long,
    val playCount: Long,
    val listenedDurationMs: Long,
    val lastPlayedAtEpochMs: Long,
)
