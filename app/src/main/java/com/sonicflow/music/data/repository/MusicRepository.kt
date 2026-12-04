package com.sonicflow.music.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.sonicflow.music.domain.model.Song
import java.io.File

class MusicRepository(private val context: Context) {
    fun scanSongs(): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATA,
        )
        val folderColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        projection += folderColumn
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 1000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val genreBySongId = scanGenres()
        val songs = mutableListOf<Song>()

        context.contentResolver.query(collection, projection.toTypedArray(), selection, null, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val yearColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val trackColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val filePathColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val folderColumnIndex = cursor.getColumnIndexOrThrow(folderColumn)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val rawFolderPath = cursor.getString(folderColumnIndex).orEmpty()
                val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    rawFolderPath.trimEnd('/')
                } else {
                    File(rawFolderPath).parentFile?.path.orEmpty()
                }
                songs += Song(
                    id = id,
                    title = cursor.getString(titleColumn).orEmpty().ifBlank { "Unknown title" },
                    artist = cursor.getString(artistColumn).orEmpty().ifBlank { "Unknown artist" },
                    album = cursor.getString(albumColumn).orEmpty().ifBlank { "Unknown album" },
                    durationMs = cursor.getLong(durationColumn),
                    uri = ContentUris.withAppendedId(collection, id),
                    albumId = cursor.getLong(albumIdColumn),
                    dateAdded = cursor.getLong(dateAddedColumn),
                    folderPath = folderPath,
                    sizeBytes = cursor.getLong(sizeColumn),
                    year = cursor.getInt(yearColumn).takeIf { it > 0 },
                    trackNumber = cursor.getInt(trackColumn).takeIf { it > 0 }?.rem(1_000),
                    genre = genreBySongId[id],
                    displayName = cursor.getString(displayNameColumn).orEmpty(),
                    filePath = if (filePathColumn >= 0) {
                        cursor.getString(filePathColumn)?.takeIf(String::isNotBlank)
                    } else {
                        null
                    },
                )
            }
        }
        return songs
    }

    private fun scanGenres(): Map<Long, String> {
        val volume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.VOLUME_EXTERNAL
        } else {
            "external"
        }
        val genresUri = MediaStore.Audio.Genres.getContentUri(volume)
        val genreSongs = mutableMapOf<Long, String>()

        context.contentResolver.query(
            genresUri,
            arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
            null,
            null,
            "${MediaStore.Audio.Genres.NAME} COLLATE NOCASE ASC",
        )?.use { genres ->
            val genreIdColumn = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
            val genreNameColumn = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
            while (genres.moveToNext()) {
                val genreId = genres.getLong(genreIdColumn)
                val genreName = genres.getString(genreNameColumn)?.trim().orEmpty()
                if (genreName.isBlank()) continue

                val membersUri = MediaStore.Audio.Genres.Members.getContentUri(volume, genreId)
                context.contentResolver.query(
                    membersUri,
                    arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                    null,
                    null,
                    null,
                )?.use { members ->
                    val audioIdColumn = members.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                    while (members.moveToNext()) {
                        genreSongs.putIfAbsent(members.getLong(audioIdColumn), genreName)
                    }
                }
            }
        }
        return genreSongs
    }
}
