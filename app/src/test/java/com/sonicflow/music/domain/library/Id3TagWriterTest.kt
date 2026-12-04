package com.sonicflow.music.domain.library

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Id3TagWriterTest {
    private val audio = byteArrayOf(0xff.toByte(), 0xfb.toByte(), 0x90.toByte(), 0x64, 1, 2, 3)

    @Test
    fun writesTagsForUntaggedAudioAndPreservesAllAudioBytes() {
        val output = write(audio, Id3TagMetadata("Title", "Artist", "Album", 2024, 3))

        assertEquals(4, output[3].toInt())
        assertEquals("Title", textFrame(output, "TIT2"))
        assertEquals("Artist", textFrame(output, "TPE1"))
        assertEquals("Album", textFrame(output, "TALB"))
        assertEquals("2024", textFrame(output, "TDRC"))
        assertEquals("3", textFrame(output, "TRCK"))
        assertArrayEquals(audio, audioBytes(output))
    }

    @Test
    fun replacesSupportedTagsAndPreservesOtherFramesAndAudio() {
        val customFrame = frame("TXXX", ByteArray(160) { it.toByte() }, version = 3)
        val input = tag(version = 3, frames = listOf(frame("TIT2", text("Old title"), 3), customFrame)) + audio
        val output = write(input, Id3TagMetadata("New title", "Artist", "Album", 2020, null))

        assertEquals(3, output[3].toInt())
        assertEquals("New title", textFrame(output, "TIT2"))
        assertEquals("2020", textFrame(output, "TYER"))
        assertFalse(textFrameIds(output).contains("TDRC"))
        assertTrue(textFrameIds(output).contains("TXXX"))
        assertArrayEquals(audio, audioBytes(output))
    }

    @Test
    fun rejectsUnsupportedUnsynchronizedTagsInsteadOfCorruptingAudio() {
        val input = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 4, 0, 0x80.toByte(),
            0, 0, 0, 0,
        ) + audio

        assertThrows(IllegalArgumentException::class.java) {
            write(input, Id3TagMetadata("Title", "", "", null, null))
        }
    }

    private fun write(input: ByteArray, metadata: Id3TagMetadata): ByteArray =
        ByteArrayOutputStream().also { output ->
            Id3TagWriter.write(ByteArrayInputStream(input), output, metadata)
        }.toByteArray()

    private fun tag(version: Int, frames: List<ByteArray>): ByteArray {
        val payload = frames.fold(ByteArray(0)) { bytes, frame -> bytes + frame }
        return byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), version.toByte(), 0, 0) +
            payload.size.toSynchsafeBytes() + payload
    }

    private fun frame(id: String, data: ByteArray, version: Int): ByteArray =
        id.toByteArray(StandardCharsets.ISO_8859_1) +
            (if (version == 4) data.size.toSynchsafeBytes() else data.size.toBigEndianBytes()) +
            byteArrayOf(0, 0) + data

    private fun text(value: String): ByteArray =
        byteArrayOf(1) + byteArrayOf(0xff.toByte(), 0xfe.toByte()) +
            value.toByteArray(StandardCharsets.UTF_16LE)

    private fun textFrame(bytes: ByteArray, id: String): String? =
        frames(bytes).firstOrNull { it.first == id }?.second?.let { frameData ->
            val charset = if (frameData[0].toInt() == 1) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
            String(frameData, 1, frameData.size - 1, charset)
        }

    private fun textFrameIds(bytes: ByteArray): List<String> = frames(bytes).map { it.first }

    private fun frames(bytes: ByteArray): List<Pair<String, ByteArray>> {
        val size = bytes.readSynchsafeInt(6)
        val version = bytes[3].toInt()
        val result = mutableListOf<Pair<String, ByteArray>>()
        var offset = 10
        val end = 10 + size
        while (offset + 10 <= end && bytes[offset] != 0.toByte()) {
            val id = String(bytes, offset, 4, StandardCharsets.ISO_8859_1)
            val frameSize = if (version == 4) {
                bytes.readSynchsafeInt(offset + 4)
            } else {
                bytes.readBigEndianInt(offset + 4)
            }
            result += id to bytes.copyOfRange(offset + 10, offset + 10 + frameSize)
            offset += 10 + frameSize
        }
        return result
    }

    private fun audioBytes(bytes: ByteArray): ByteArray {
        val tagEnd = 10 + bytes.readSynchsafeInt(6)
        return bytes.copyOfRange(tagEnd, bytes.size)
    }

    private fun ByteArray.readSynchsafeInt(offset: Int): Int =
        ((this[offset].toInt() and 0x7f) shl 21) or
            ((this[offset + 1].toInt() and 0x7f) shl 14) or
            ((this[offset + 2].toInt() and 0x7f) shl 7) or
            (this[offset + 3].toInt() and 0x7f)

    private fun ByteArray.readBigEndianInt(offset: Int): Int =
        ((this[offset].toInt() and 0xff) shl 24) or
            ((this[offset + 1].toInt() and 0xff) shl 16) or
            ((this[offset + 2].toInt() and 0xff) shl 8) or
            (this[offset + 3].toInt() and 0xff)

    private fun Int.toSynchsafeBytes(): ByteArray =
        byteArrayOf(
            (this shr 21 and 0x7f).toByte(),
            (this shr 14 and 0x7f).toByte(),
            (this shr 7 and 0x7f).toByte(),
            (this and 0x7f).toByte(),
        )

    private fun Int.toBigEndianBytes(): ByteArray =
        byteArrayOf((this shr 24).toByte(), (this shr 16).toByte(), (this shr 8).toByte(), toByte())
}
