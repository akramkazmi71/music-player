package com.sonicflow.music.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcLyricsParserTest {
    @Test
    fun parsesCentisecondAndMillisecondTimestampsAndSortsThem() {
        val lines = LrcLyricsParser.parse(
            """
            [00:02.35]Second
            [00:01.2][00:01.25]First
            [ar:Example]
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                LyricLine(1_200L, "First"),
                LyricLine(1_250L, "First"),
                LyricLine(2_350L, "Second"),
            ),
            lines,
        )
        assertEquals(0, LrcLyricsParser.activeLineIndex(lines, 1_249L))
        assertEquals(1, LrcLyricsParser.activeLineIndex(lines, 1_250L))
    }

    @Test
    fun keepsPlainLyricsAndIgnoresMalformedTimestampLines() {
        assertEquals(
            listOf(LyricLine(null, "Plain line")),
            LrcLyricsParser.parse("Plain line\n[01:99]Invalid timestamp\n[ti:Title]"),
        )
    }

    @Test
    fun appliesManualTimingOffsetToActiveLineSelection() {
        val lines = LrcLyricsParser.parse("[00:01.00]Line")

        assertEquals(-1, LrcLyricsParser.activeLineIndex(lines, 1_000L, syncOffsetMs = 500L))
        assertEquals(0, LrcLyricsParser.activeLineIndex(lines, 1_500L, syncOffsetMs = 500L))
        assertEquals(0, LrcLyricsParser.activeLineIndex(lines, 500L, syncOffsetMs = -500L))
    }
}
