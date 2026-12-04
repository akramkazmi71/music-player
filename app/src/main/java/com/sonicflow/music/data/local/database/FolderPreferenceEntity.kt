package com.sonicflow.music.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folder_preferences")
data class FolderPreferenceEntity(
    @PrimaryKey val folderPath: String,
    val includeSubfolders: Boolean = false,
    val isBookmarked: Boolean = false,
    val isExcluded: Boolean = false,
)
