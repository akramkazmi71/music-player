package com.sonicflow.music.domain.playlist

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uPlaylistCodecTest {
    @Test
    fun parsesUtf8BomCrLfAndExtendedMetadata() {
        val entries = M3uPlaylistCodec.parse(
            "\uFEFF#EXTM3U\r\n#EXTINF:215,Artist - Song, with comma\r\ncontent://media/external/audio/media/9\r\n",
        )

        assertEquals(
            listOf(M3uEntry("content://media/external/audio/media/9", 215L, "Artist - Song, with comma")),
            entries,
        )
    }

    @Test
    fun ignoresCommentsAndAcceptsEntriesWithoutExtendedMetadata() {
        val entries = M3uPlaylistCodec.parse(
            """
            #EXTM3U
            # Comment
            folder/track.flac
            #EXTINF:-1,Title only
            file:///storage/emulated/0/Music/other.mp3
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                M3uEntry("folder/track.flac", null, null),
                M3uEntry("file:///storage/emulated/0/Music/other.mp3", null, "Title only"),
            ),
            entries,
        )
    }

    @Test
    fun encodesAndParsesPlaylistEntries() {
        val entries = listOf(
            M3uEntry("content://media/external/audio/media/1", 180L, "Artist - First"),
            M3uEntry("content://media/external/audio/media/2", null, null),
        )

        assertEquals(entries, M3uPlaylistCodec.parse(M3uPlaylistCodec.encode(entries)))
    }
}
