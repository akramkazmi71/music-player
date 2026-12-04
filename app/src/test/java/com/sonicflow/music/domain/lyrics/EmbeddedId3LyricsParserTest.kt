package com.sonicflow.music.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.charset.StandardCharsets

class EmbeddedId3LyricsParserTest {
    @Test
    fun extractsUtf8UnsynchronizedLyricsFromId3v24() {
        val tag = id3(frame("USLT", byteArrayOf(3) + "eng\u0000First line".toByteArray(StandardCharsets.UTF_8)))

        assertEquals("First line", EmbeddedId3LyricsParser.extract(tag))
    }

    @Test
    fun prefersMillisecondSynchronizedLyricsAndConvertsThemToLrc() {
        val plain = frame("USLT", byteArrayOf(3) + "eng\u0000Plain line".toByteArray(StandardCharsets.UTF_8))
        val synced = frame(
            "SYLT",
            byteArrayOf(3) + "eng".toByteArray(StandardCharsets.US_ASCII) +
                byteArrayOf(2, 1, 0) +
                "Timed line".toByteArray(StandardCharsets.UTF_8) +
                byteArrayOf(0, 0, 0, 0x05, 0xdc.toByte()),
        )

        assertEquals("[00:01.500]Timed line", EmbeddedId3LyricsParser.extract(id3(plain, synced)))
    }

    @Test
    fun returnsNullForFilesWithoutAnId3LyricsTag() {
        assertNull(EmbeddedId3LyricsParser.extract(byteArrayOf(1, 2, 3)))
        assertNull(EmbeddedId3LyricsParser.extract(id3(frame("TIT2", byteArrayOf(3, 65)))))
    }

    @Test
    fun rejectsUnsupportedUnsynchronizedTagsAndMalformedFrames() {
        val unsynchronized = id3(frame("USLT", byteArrayOf(3) + "eng\u0000Line".toByteArray()), flags = 0x80)
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddedId3LyricsParser.extract(unsynchronized)
        }

        val brokenFrame = id3(byteArrayOf('U'.code.toByte(), 'S'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte()))
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddedId3LyricsParser.extract(brokenFrame)
        }
    }

    private fun id3(vararg frames: ByteArray, flags: Int = 0): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, frame -> all + frame }
        return byteArrayOf(
            'I'.code.toByte(),
            'D'.code.toByte(),
            '3'.code.toByte(),
            4,
            0,
            flags.toByte(),
        ) + synchsafe(body.size) + body
    }

    private fun frame(id: String, payload: ByteArray): ByteArray =
        id.toByteArray(StandardCharsets.US_ASCII) + synchsafe(payload.size) + byteArrayOf(0, 0) + payload

    private fun synchsafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7f).toByte(),
        ((value shr 14) and 0x7f).toByte(),
        ((value shr 7) and 0x7f).toByte(),
        (value and 0x7f).toByte(),
    )
}
