package com.sonicflow.music.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicBrainzQueryTest {
    @Test
    fun searchesWithCleanTitleAndDoesNotRequireAnArtistTag() {
        val url = MusicBrainzClient(nowMs = { 10_000L }, wait = {}).buildSearchUrl("Closer (Lyrics) ft.", "Unknown Artist")

        assertTrue(url.contains("recording%3A%22Closer%22"))
        assertFalse(url.contains("artist%3A"))
    }
}
