package com.sonicflow.music.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicMetadataEnrichmentPolicyTest {
    @Test
    fun findsTracksWithMissingOrNoisyMetadata() {
        assertTrue(MusicMetadataEnrichmentPolicy.needsLookup("Closer (Lyrics) ft.", "The Chainsmokers", "Collage", 2016))
        assertTrue(MusicMetadataEnrichmentPolicy.needsLookup("Closer", "Unknown Artist", "Collage", 2016))
        assertFalse(MusicMetadataEnrichmentPolicy.needsLookup("Closer", "The Chainsmokers", "Collage", 2016))
    }

    @Test
    fun onlyAutomaticallyAcceptsAnExactHighConfidenceMatch() {
        val candidate = MusicBrainzRecording("recording", "Closer", "The Chainsmokers", "Collage", "2016", "release", 100)
        val match = MusicMetadataEnrichmentPolicy.bestAutomaticMatch(
            "Closer (Lyrics)",
            "The Chainsmokers",
            listOf(candidate),
        )

        assertEquals(candidate, match)
    }

    @Test
    fun ambiguousTitleOnlyMatchesAreNotAppliedAutomatically() {
        val results = listOf(
            MusicBrainzRecording("r1", "Closer", "Artist One", "Album One", "2016", "a1", 100),
            MusicBrainzRecording("r2", "Closer", "Artist Two", "Album Two", "2017", "a2", 100),
        )

        assertNull(MusicMetadataEnrichmentPolicy.bestAutomaticMatch("Closer", "Unknown Artist", results))
    }
}
