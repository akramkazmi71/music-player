package com.sonicflow.music.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        PlaybackHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        SongMetadataOverrideEntity::class,
        ListeningStatisticsEntity::class,
        FolderPreferenceEntity::class,
        SongLyricsEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class SonicFlowDatabase : RoomDatabase() {
    abstract fun userLibraryDao(): UserLibraryDao

    companion object {
        @Volatile
        private var instance: SonicFlowDatabase? = null

        fun getInstance(context: Context): SonicFlowDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonicFlowDatabase::class.java,
                    "sonicflow.db",
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                ).build().also { instance = it }
            }
    }
}
