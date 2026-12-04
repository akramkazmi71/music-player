package com.sonicflow.music.domain.library

import org.junit.Assert.assertEquals
import org.junit.Test

class PotentialDuplicateFinderTest {
    @Test
    fun groupsMatchingMetadataDurationAndSizeWithoutRepeatingSongIds() {
        val first = track(id = 1, title = "  Track   Name ", artist = "Artist", duration = 180_000, size = 5_000)
        val duplicate = track(id = 2, title = "track name", artist = " artist ", duration = 180_700, size = 5_000)

        assertEquals(listOf(listOf(first, duplicate)), PotentialDuplicateFinder.find(listOf(first, duplicate, first)))
    }

    @Test
    fun excludesDifferentFilesWithDifferentSizesOrDurations() {
        val original = track(id = 1, duration = 180_000, size = 5_000)
        val differentSize = track(id = 2, duration = 180_000, size = 6_000)
        val differentDuration = track(id = 3, duration = 182_000, size = 5_000)

        assertEquals(emptyList<List<DuplicateTrack>>(), PotentialDuplicateFinder.find(listOf(original, differentSize, differentDuration)))
    }

    @Test
    fun acceptsUnknownFileSizesWhenMetadataAndDurationMatch() {
        val first = track(id = 1, size = 0)
        val second = track(id = 2, size = 0, duration = 180_500)

        assertEquals(listOf(listOf(first, second)), PotentialDuplicateFinder.find(listOf(first, second)))
    }

    private fun track(
        id: Long,
        title: String = "Track Name",
        artist: String = "Artist",
        duration: Long = 180_000,
        size: Long,
    ) = DuplicateTrack(
        songId = id,
        title = title,
        artist = artist,
        durationMs = duration,
        sizeBytes = size,
    )
}
