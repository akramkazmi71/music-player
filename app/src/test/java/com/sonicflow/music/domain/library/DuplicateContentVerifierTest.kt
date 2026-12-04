package com.sonicflow.music.domain.library

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateContentVerifierTest {
    @Test
    fun hashesStreamContentAndGroupsOnlyByteIdenticalTracks() {
        val firstHash = ByteArrayInputStream("same bytes".toByteArray()).use(DuplicateContentVerifier::sha256)
        val secondHash = ByteArrayInputStream("same bytes".toByteArray()).use(DuplicateContentVerifier::sha256)
        val differentHash = ByteArrayInputStream("different bytes".toByteArray()).use(DuplicateContentVerifier::sha256)

        assertEquals(firstHash, secondHash)
        assertEquals(
            listOf(listOf(12L, 24L)),
            DuplicateContentVerifier.exactGroups(
                mapOf(
                    12L to firstHash,
                    24L to secondHash,
                    36L to differentHash,
                ),
            ),
        )
    }
}
