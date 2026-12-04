package com.sonicflow.music.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackTitleNormalizerTest {
    @Test
    fun removesCommonDownloadAndVideoSuffixes() {
        assertEquals("Closer", TrackTitleNormalizer.normalize("Closer (Lyrics) ft."))
        assertEquals("Tu Jane na", TrackTitleNormalizer.normalize("Tu Jane na - .."))
        assertEquals("Apna Bana Le", TrackTitleNormalizer.normalize("Apna Bana Le - Official Video 4K.mp3"))
    }

    @Test
    fun preservesNaturalPunctuationAndHyphenatedTitles() {
        assertEquals("Don't Stop Me Now", TrackTitleNormalizer.normalize("Don't Stop Me Now.mp3"))
        assertEquals("Love - Hate", TrackTitleNormalizer.normalize("Love - Hate"))
    }
}
