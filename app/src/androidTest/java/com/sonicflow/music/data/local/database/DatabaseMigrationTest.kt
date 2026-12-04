package com.sonicflow.music.data.local.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @Test
    fun migrationFromVersionSixAddsLyricsTimingOffsetWithoutLosingLyrics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("sonicflow-lyrics-sync-migration-test.db")
            .callback(
                object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE song_lyrics (
                                songId INTEGER NOT NULL PRIMARY KEY,
                                lyricsText TEXT NOT NULL,
                                updatedAtEpochMs INTEGER NOT NULL,
                                source TEXT NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            "INSERT INTO song_lyrics (songId, lyricsText, updatedAtEpochMs, source) VALUES (9, 'Saved', 123, 'Local')",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            MIGRATION_6_7.migrate(db)
            db.query("SELECT lyricsText, source, syncOffsetMs FROM song_lyrics WHERE songId = 9").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved", cursor.getString(0))
                assertEquals("Local", cursor.getString(1))
                assertEquals(0L, cursor.getLong(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase("sonicflow-lyrics-sync-migration-test.db")
        }
    }

    @Test
    fun migrationFromVersionFiveAddsLyricsAttributionWithoutLosingLyrics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("sonicflow-lyrics-attribution-migration-test.db")
            .callback(
                object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE song_lyrics (
                                songId INTEGER NOT NULL PRIMARY KEY,
                                lyricsText TEXT NOT NULL,
                                updatedAtEpochMs INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            "INSERT INTO song_lyrics (songId, lyricsText, updatedAtEpochMs) VALUES (9, 'Saved', 123)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            MIGRATION_5_6.migrate(db)
            db.query("SELECT lyricsText, source FROM song_lyrics WHERE songId = 9").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved", cursor.getString(0))
                assertEquals("Local", cursor.getString(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase("sonicflow-lyrics-attribution-migration-test.db")
        }
    }

    @Test
    fun migrationFromVersionFourAddsLyricsTableWithoutLosingExistingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("sonicflow-lyrics-migration-test.db")
            .callback(
                object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE favorites (
                                songId INTEGER NOT NULL PRIMARY KEY,
                                addedAtEpochMs INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO favorites (songId, addedAtEpochMs) VALUES (9, 123)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            MIGRATION_4_5.migrate(db)
            db.execSQL(
                "INSERT INTO song_lyrics (songId, lyricsText, updatedAtEpochMs) VALUES (9, '[00:01.00]Test', 456)",
            )

            db.query("SELECT lyricsText FROM song_lyrics WHERE songId = 9").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("[00:01.00]Test", cursor.getString(0))
            }
            db.query("SELECT addedAtEpochMs FROM favorites WHERE songId = 9").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(123L, cursor.getLong(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase("sonicflow-lyrics-migration-test.db")
        }
    }

    @Test
    fun migrationFromVersionThreeAddsFolderPreferencesWithoutLosingExistingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("sonicflow-folder-migration-test.db")
            .callback(
                object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE favorites (
                                songId INTEGER NOT NULL PRIMARY KEY,
                                addedAtEpochMs INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO favorites (songId, addedAtEpochMs) VALUES (9, 123)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            MIGRATION_3_4.migrate(db)
            db.execSQL(
                """
                INSERT INTO folder_preferences (folderPath, includeSubfolders, isBookmarked, isExcluded)
                VALUES ('Music/Podcasts', 1, 1, 1)
                """.trimIndent(),
            )

            db.query("SELECT includeSubfolders, isBookmarked, isExcluded FROM folder_preferences WHERE folderPath = 'Music/Podcasts'")
                .use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1L, cursor.getLong(0))
                    assertEquals(1L, cursor.getLong(1))
                    assertEquals(1L, cursor.getLong(2))
                }
            db.query("SELECT addedAtEpochMs FROM favorites WHERE songId = 9").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(123L, cursor.getLong(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase("sonicflow-folder-migration-test.db")
        }
    }

    @Test
    fun migrationFromVersionTwoPreservesHistoryAndSeedsListeningStatistics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name("sonicflow-migration-test.db")
            .callback(
                object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE playback_history (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                songId INTEGER NOT NULL,
                                playedAtEpochMs INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO playback_history (songId, playedAtEpochMs) VALUES (41, 1000)")
                        db.execSQL("INSERT INTO playback_history (songId, playedAtEpochMs) VALUES (41, 2000)")
                        db.execSQL("INSERT INTO playback_history (songId, playedAtEpochMs) VALUES (42, 1500)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            MIGRATION_2_3.migrate(db)

            db.query("SELECT playCount, listenedDurationMs, lastPlayedAtEpochMs FROM listening_statistics WHERE songId = 41")
                .use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(2L, cursor.getLong(0))
                    assertEquals(0L, cursor.getLong(1))
                    assertEquals(2_000L, cursor.getLong(2))
                }
            db.query("SELECT COUNT(*) FROM playback_history").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3L, cursor.getLong(0))
            }
            db.execSQL(
                """
                INSERT INTO song_metadata_overrides (songId, title, artist, album, year, trackNumber)
                VALUES (41, 'Edited title', 'Edited artist', 'Edited album', 2025, 3)
                """.trimIndent(),
            )
            db.query("SELECT title FROM song_metadata_overrides WHERE songId = 41").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Edited title", cursor.getString(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase("sonicflow-migration-test.db")
        }
    }
}
