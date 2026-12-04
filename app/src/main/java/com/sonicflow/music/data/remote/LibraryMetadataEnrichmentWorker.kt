package com.sonicflow.music.data.remote

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.sonicflow.music.data.repository.MusicRepository
import com.sonicflow.music.data.repository.UserLibraryRepository
import com.sonicflow.music.domain.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class LibraryMetadataEnrichmentWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val musicRepository = MusicRepository(applicationContext)
        val userRepository = UserLibraryRepository(applicationContext)
        val preferences = applicationContext.getSharedPreferences(
            LibraryMetadataEnrichment.PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val baseSongs = try {
            withContext(Dispatchers.IO) { musicRepository.scanSongs() }
        } catch (_: SecurityException) {
            // A later library scan after permission is granted will enqueue it again.
            return Result.success(completedData(0))
        } catch (_: Exception) {
            return Result.retry()
        }
        if (baseSongs.isEmpty()) return Result.success(completedData(0))

        val overrides = try {
            userRepository.getSongMetadataOverrides()
        } catch (_: Exception) {
            return Result.retry()
        }
        val songs = baseSongs.map { song ->
            val metadata = overrides[song.id] ?: return@map song
            song.copy(
                title = metadata.title ?: song.title,
                artist = metadata.artist ?: song.artist,
                album = metadata.album ?: song.album,
                year = metadata.year ?: song.year,
                trackNumber = metadata.trackNumber ?: song.trackNumber,
            )
        }
        val checkedIds = preferences.getStringSet(LibraryMetadataEnrichment.KEY_CHECKED_SONG_IDS, emptySet())
            .orEmpty()
            .toMutableSet()
        val enrichedIds = preferences.getStringSet(LibraryMetadataEnrichment.KEY_ENRICHED_SONG_IDS, emptySet())
            .orEmpty()
            .toMutableSet()
        val currentIds = songs.mapTo(mutableSetOf()) { it.id.toString() }
        checkedIds.retainAll(currentIds)
        enrichedIds.retainAll(currentIds)
        preferences.edit()
            .putStringSet(LibraryMetadataEnrichment.KEY_CHECKED_SONG_IDS, checkedIds.toSet())
            .putStringSet(LibraryMetadataEnrichment.KEY_ENRICHED_SONG_IDS, enrichedIds.toSet())
            .apply()
        val candidates = songs.filter { MusicMetadataEnrichmentPolicy.needsLookup(it) }
        val pending = candidates.filter { it.id.toString() !in checkedIds }
        if (pending.isEmpty()) {
            return Result.success(
                completedData(enrichedIds.count { id -> songs.any { it.id.toString() == id } }),
            )
        }

        val total = candidates.size
        var checked = candidates.count { it.id.toString() in checkedIds }
        var enriched = enrichedIds.count { it in currentIds }
        setProgress(LibraryMetadataEnrichment.progressData(checked, total, enriched))
        val client = MusicBrainzClient()
        val deadline = SystemClock.elapsedRealtime() + MAX_RUN_MS

        for (song in pending) {
            if (isStopped) return Result.retry()
            if (SystemClock.elapsedRealtime() >= deadline) break

            val matches = try {
                withContext(Dispatchers.IO) { client.search(song) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: SecurityException) {
                return Result.success(completedData(enriched))
            } catch (error: MusicBrainzHttpException) {
                if (error.statusCode in 400..499 && error.statusCode != 429) {
                    Log.w(TAG, "Skipping invalid metadata query for song ${song.id}: HTTP ${error.statusCode}")
                    emptyList()
                } else {
                    Log.w(TAG, "MusicBrainz is temporarily unavailable for song ${song.id}; will retry", error)
                    return Result.retry()
                }
            } catch (_: IOException) {
                Log.w(TAG, "MusicBrainz request failed for song ${song.id}; will retry")
                return Result.retry()
            } catch (error: Exception) {
                Log.e(TAG, "Metadata enrichment failed for song ${song.id}; will retry", error)
                return Result.retry()
            }

            val match = MusicMetadataEnrichmentPolicy.bestAutomaticMatch(song, matches)
            if (match != null) {
                val updated = MusicMetadataEnrichmentPolicy.mergedMetadata(song, match)
                try {
                    userRepository.saveSongMetadata(
                        songId = song.id,
                        title = updated.title,
                        artist = updated.artist,
                        album = updated.album,
                        year = updated.year,
                        trackNumber = updated.trackNumber,
                    )
                    enrichedIds += song.id.toString()
                    enriched += 1
                } catch (_: Exception) {
                    return Result.retry()
                }
            }

            checkedIds += song.id.toString()
            checked += 1
            // apply() persists asynchronously and avoids a disk sync for each track.
            preferences.edit()
                .putStringSet(LibraryMetadataEnrichment.KEY_CHECKED_SONG_IDS, checkedIds.toSet())
                .putStringSet(LibraryMetadataEnrichment.KEY_ENRICHED_SONG_IDS, enrichedIds.toSet())
                .apply()
            setProgress(LibraryMetadataEnrichment.progressData(checked, total, enriched))
        }

        return if (checked < total) {
            Result.retry()
        } else {
            Result.success(completedData(enriched))
        }
    }

    private fun completedData(enrichedCount: Int): androidx.work.Data =
        Data.Builder()
            .putInt(LibraryMetadataEnrichment.OUTPUT_ENRICHED, enrichedCount)
            .putLong(LibraryMetadataEnrichment.OUTPUT_COMPLETED_AT, System.currentTimeMillis())
            .build()

    private companion object {
        const val TAG = "MetadataEnrichment"
        const val MAX_RUN_MS = 8 * 60 * 1_000L
    }
}
