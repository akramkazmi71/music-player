package com.sonicflow.music.data.remote

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.sonicflow.music.domain.model.Song
import java.util.concurrent.TimeUnit

object LibraryMetadataEnrichment {
    const val UNIQUE_WORK_NAME = "library_musicbrainz_enrichment"
    const val PREFS_NAME = "library_metadata_enrichment"
    const val KEY_CHECKED_SONG_IDS = "checked_song_ids"
    const val KEY_ENRICHED_SONG_IDS = "enriched_song_ids"
    const val PROGRESS_CHECKED = "checked"
    const val PROGRESS_TOTAL = "total"
    const val PROGRESS_ENRICHED = "enriched"
    const val OUTPUT_ENRICHED = "enriched"
    const val OUTPUT_COMPLETED_AT = "completed_at"

    fun enqueueIfNeeded(context: Context, songs: List<Song>) {
        if (songs.isEmpty()) return
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val checked = preferences.getStringSet(KEY_CHECKED_SONG_IDS, emptySet()).orEmpty()
        val hasPending = songs.any { song ->
            song.id.toString() !in checked && MusicMetadataEnrichmentPolicy.needsLookup(song)
        }
        if (!hasPending) return

        val request = OneTimeWorkRequestBuilder<LibraryMetadataEnrichmentWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 20, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun progressData(checked: Int, total: Int, enriched: Int): Data = Data.Builder()
        .putInt(PROGRESS_CHECKED, checked)
        .putInt(PROGRESS_TOTAL, total)
        .putInt(PROGRESS_ENRICHED, enriched)
        .build()
}
