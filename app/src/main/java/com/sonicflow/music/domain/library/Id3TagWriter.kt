package com.sonicflow.music.domain.library

import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class Id3TagMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val year: Int?,
    val trackNumber: Int?,
)

object Id3TagWriter {
    private const val MAX_TAG_SIZE_BYTES = 8 * 1024 * 1024
    private val editedFrameIds = setOf("TIT2", "TPE1", "TALB", "TDRC", "TYER", "TRCK")

    fun write(source: InputStream, destination: OutputStream, metadata: Id3TagMetadata) {
        require(metadata.title.length <= 4_096 && metadata.artist.length <= 4_096 && metadata.album.length <= 4_096) {
            "ID3 text fields cannot exceed 4,096 characters."
        }
        val prefix = ByteArray(10)
        val prefixSize = readUpTo(source, prefix)
        val frames = mutableListOf<ByteArray>()
        var version = 4
        var remainingPrefixOffset = 0

        if (prefixSize == prefix.size && prefix.hasId3Header()) {
            version = prefix[3].toInt() and 0xff
            require(version in 3..4) { "Only ID3v2.3 and ID3v2.4 tags can be edited." }
            require(prefix[4].toInt() == 0) { "This ID3 tag uses an unsupported revision." }
            val flags = prefix[5].toInt() and 0xff
            require(flags and 0x80 == 0) { "This ID3 tag uses unsupported unsynchronization." }
            require(flags and 0x40 == 0) { "This ID3 tag uses an unsupported extended header." }
            require(version != 4 || flags and 0x10 == 0) { "This ID3 tag uses an unsupported footer." }
            val tagSize = prefix.readSynchsafeInt(6)
            require(tagSize in 0..MAX_TAG_SIZE_BYTES) { "The ID3 tag is too large to edit." }
            val payload = ByteArray(tagSize)
            source.readFully(payload)
            frames += parseFrames(payload, version)
            remainingPrefixOffset = prefixSize
        } else {
            remainingPrefixOffset = 0
        }

        val framesToWrite = frames.filterNot { frame -> frame.frameId() in editedFrameIds }.toMutableList()
        framesToWrite += metadata.toFrames(version)
        val tagPayload = framesToWrite.fold(0L) { total, frame -> total + frame.size }
        require(tagPayload <= MAX_TAG_SIZE_BYTES) { "The updated ID3 tag would be too large." }

        destination.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), version.toByte(), 0, 0))
        destination.write(tagPayload.toInt().toSynchsafeBytes())
        framesToWrite.forEach(destination::write)
        if (prefixSize > 0) destination.write(prefix, remainingPrefixOffset, prefixSize - remainingPrefixOffset)
        source.copyTo(destination)
    }

    private fun parseFrames(payload: ByteArray, version: Int): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()
        var cursor = 0
        while (cursor < payload.size) {
            if (payload[cursor] == 0.toByte()) break
            require(cursor + 10 <= payload.size) { "The embedded ID3 frame header is incomplete." }
            val frameSize = if (version == 4) {
                payload.readSynchsafeInt(cursor + 4)
            } else {
                payload.readBigEndianInt(cursor + 4)
            }
            val end = cursor.toLong() + 10 + frameSize
            require(frameSize >= 0 && end <= payload.size) { "The embedded ID3 frame size is invalid." }
            frames += payload.copyOfRange(cursor, end.toInt())
            cursor = end.toInt()
        }
        return frames
    }

    private fun Id3TagMetadata.toFrames(version: Int): List<ByteArray> {
        val fields = if (version == 4) {
            listOf(
                "TIT2" to title,
                "TPE1" to artist,
                "TALB" to album,
                "TDRC" to year?.toString(),
                "TRCK" to trackNumber?.toString(),
            )
        } else {
            listOf(
                "TIT2" to title,
                "TPE1" to artist,
                "TALB" to album,
                "TYER" to year?.toString(),
                "TRCK" to trackNumber?.toString(),
            )
        }
        return fields.mapNotNull { (frameId, value) ->
            value?.takeIf(String::isNotBlank)?.let { frameId to it }
        }.map { (frameId, value) ->
            val encoding = if (version == 4) 3 else 1
            val charset: Charset = if (version == 4) StandardCharsets.UTF_8 else Charsets.UTF_16
            val contents = byteArrayOf(encoding.toByte()) + value.toByteArray(charset)
            val identifier = frameId.toByteArray(StandardCharsets.ISO_8859_1)
            identifier + (if (version == 4) contents.size.toSynchsafeBytes() else contents.size.toBigEndianBytes()) +
                byteArrayOf(0, 0) + contents
        }
    }

    private fun ByteArray.frameId(): String =
        String(this, 0, 4, StandardCharsets.ISO_8859_1)

    private fun ByteArray.hasId3Header(): Boolean =
        this[0] == 'I'.code.toByte() && this[1] == 'D'.code.toByte() && this[2] == '3'.code.toByte()

    private fun ByteArray.readSynchsafeInt(offset: Int): Int {
        require((0..3).all { this[offset + it].toInt() and 0x80 == 0 }) { "The ID3 size field is invalid." }
        return ((this[offset].toInt() and 0x7f) shl 21) or
            ((this[offset + 1].toInt() and 0x7f) shl 14) or
            ((this[offset + 2].toInt() and 0x7f) shl 7) or
            (this[offset + 3].toInt() and 0x7f)
    }

    private fun ByteArray.readBigEndianInt(offset: Int): Int =
        ((this[offset].toInt() and 0xff) shl 24) or
            ((this[offset + 1].toInt() and 0xff) shl 16) or
            ((this[offset + 2].toInt() and 0xff) shl 8) or
            (this[offset + 3].toInt() and 0xff)

    private fun Int.toSynchsafeBytes(): ByteArray {
        require(this in 0..MAX_TAG_SIZE_BYTES) { "The ID3 tag is too large." }
        return byteArrayOf(
            (this shr 21 and 0x7f).toByte(),
            (this shr 14 and 0x7f).toByte(),
            (this shr 7 and 0x7f).toByte(),
            (this and 0x7f).toByte(),
        )
    }

    private fun Int.toBigEndianBytes(): ByteArray = byteArrayOf(
        (this shr 24).toByte(),
        (this shr 16).toByte(),
        (this shr 8).toByte(),
        toByte(),
    )

    private fun readUpTo(source: InputStream, bytes: ByteArray): Int {
        var total = 0
        while (total < bytes.size) {
            val count = source.read(bytes, total, bytes.size - total)
            if (count < 0) break
            if (count == 0) continue
            total += count
        }
        return total
    }

    private fun InputStream.readFully(bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val count = read(bytes, offset, bytes.size - offset)
            require(count >= 0) { "The embedded ID3 tag is incomplete." }
            if (count > 0) offset += count
        }
    }
}
