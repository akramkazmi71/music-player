package com.sonicflow.music.domain.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val albumId: Long,
    val dateAdded: Long,
    val folderPath: String = "",
    val sizeBytes: Long = 0,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val genre: String? = null,
    val displayName: String = "",
    val filePath: String? = null,
) {
    val durationLabel: String
        get() {
            val seconds = durationMs / 1_000
            return "%d:%02d".format(seconds / 60, seconds % 60)
        }
}
