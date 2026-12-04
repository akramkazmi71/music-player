package com.sonicflow.music.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlists (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                createdAtEpochMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlist_songs (
                playlistId INTEGER NOT NULL,
                songId INTEGER NOT NULL,
                position INTEGER NOT NULL,
                PRIMARY KEY(playlistId, songId)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_songs_songId ON playlist_songs(songId)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS song_metadata_overrides (
                songId INTEGER NOT NULL PRIMARY KEY,
                title TEXT,
                artist TEXT,
                album TEXT,
                year INTEGER,
                trackNumber INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS listening_statistics (
                songId INTEGER NOT NULL PRIMARY KEY,
                playCount INTEGER NOT NULL,
                listenedDurationMs INTEGER NOT NULL,
                lastPlayedAtEpochMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_listening_statistics_playCount ON listening_statistics(playCount)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_listening_statistics_lastPlayedAtEpochMs ON listening_statistics(lastPlayedAtEpochMs)")
        db.execSQL(
            """
            INSERT INTO listening_statistics (songId, playCount, listenedDurationMs, lastPlayedAtEpochMs)
            SELECT songId, COUNT(*), 0, MAX(playedAtEpochMs)
            FROM playback_history
            GROUP BY songId
            """.trimIndent(),
        )
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS folder_preferences (
                folderPath TEXT NOT NULL PRIMARY KEY,
                includeSubfolders INTEGER NOT NULL DEFAULT 0,
                isBookmarked INTEGER NOT NULL DEFAULT 0,
                isExcluded INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
    }

}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS song_lyrics (
                songId INTEGER NOT NULL PRIMARY KEY,
                lyricsText TEXT NOT NULL,
                updatedAtEpochMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE song_lyrics ADD COLUMN source TEXT NOT NULL DEFAULT 'Local'")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE song_lyrics ADD COLUMN syncOffsetMs INTEGER NOT NULL DEFAULT 0")
    }
}
