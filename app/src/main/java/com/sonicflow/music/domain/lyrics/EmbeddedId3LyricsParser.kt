package com.sonicflow.music.domain.lyrics

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale

object EmbeddedId3LyricsParser {
    const val MAX_TAG_SIZE_BYTES = 8 * 1024 * 1024

    fun extract(tag: ByteArray): String? {
        if (tag.size < 10 || tag[0] != 'I'.code.toByte() ||
            tag[1] != 'D'.code.toByte() || tag[2] != '3'.code.toByte()
        ) {
            return null
        }
        val version = tag[3].toInt() and 0xff
        require(version in 2..4) { "This ID3 version is not supported." }
        val flags = tag[5].toInt() and 0xff
        require(flags and 0x80 == 0) { "This ID3 tag uses unsupported unsynchronization." }
        require(flags and 0x40 == 0 || version >= 3) { "This ID3 tag uses an unsupported extended header." }
        val payloadSize = readSynchsafeInt(tag, 6)
        require(payloadSize <= MAX_TAG_SIZE_BYTES && payloadSize <= tag.size - 10) {
            "The embedded ID3 tag is incomplete or too large."
        }
        val footerSize = if (version == 4 && flags and 0x10 != 0) 10 else 0
        require(payloadSize >= footerSize) { "The embedded ID3 footer is malformed." }

        var cursor = 10
        val payloadEnd = 10 + payloadSize - footerSize
        if (flags and 0x40 != 0) {
            require(version >= 3) { "This ID3 extended header is not supported." }
            val extendedSize = if (version == 3) {
                readBigEndianInt(tag, cursor)
            } else {
                readSynchsafeInt(tag, cursor)
            }
            require(extendedSize >= 0) { "The embedded ID3 extended header is malformed." }
            cursor += if (version == 3) 4 + extendedSize else extendedSize
            require(cursor <= payloadEnd) { "The embedded ID3 extended header is malformed." }
        }

        var plainLyrics: String? = null
        var syncedLyrics: String? = null
        while (cursor < payloadEnd) {
            val headerSize = if (version == 2) 6 else 10
            if (tag[cursor] == 0.toByte()) break
            require(cursor + headerSize <= payloadEnd) { "The embedded ID3 frame is incomplete." }
            val frameIdLength = if (version == 2) 3 else 4
            val frameId = String(tag, cursor, frameIdLength, StandardCharsets.ISO_8859_1)
            val frameSize = if (version == 2) {
                readThreeByteInt(tag, cursor + 3)
            } else if (version == 4) {
                readSynchsafeInt(tag, cursor + 4)
            } else {
                readBigEndianInt(tag, cursor + 4)
            }
            val formatFlags = if (version == 2) 0 else tag[cursor + 9].toInt() and 0xff
            val frameStart = cursor + headerSize
            val frameEnd = frameStart.toLong() + frameSize
            require(frameSize >= 0 && frameEnd <= payloadEnd) { "The embedded ID3 frame size is invalid." }

            if (formatFlags == 0 && frameId in setOf("USLT", "ULT")) {
                plainLyrics = plainLyrics ?: parseUnsynchronizedLyrics(tag, frameStart, frameSize)
            } else if (formatFlags == 0 && frameId == "SYLT") {
                syncedLyrics = syncedLyrics ?: parseSynchronizedLyrics(tag, frameStart, frameSize)
            }
            cursor = frameEnd.toInt()
        }
        return syncedLyrics ?: plainLyrics
    }

    private fun parseUnsynchronizedLyrics(bytes: ByteArray, start: Int, size: Int): String? {
        if (size < 4) return null
        val encoding = charset(bytes[start])
        val languageAndTextStart = start + 4
        val descriptionEnd = findTerminator(bytes, languageAndTextStart, start + size, encoding)
        if (descriptionEnd < 0) return null
        val lyricsStart = descriptionEnd + terminatorSize(encoding)
        return decode(bytes, lyricsStart, start + size - lyricsStart, encoding).trim().takeIf(String::isNotBlank)
    }

    private fun parseSynchronizedLyrics(bytes: ByteArray, start: Int, size: Int): String? {
        if (size < 7 || bytes[start + 4].toInt() and 0xff != 2) return null
        val encoding = charset(bytes[start])
        val end = start + size
        val descriptionStart = start + 6
        val descriptionEnd = findTerminator(bytes, descriptionStart, end, encoding)
        if (descriptionEnd < 0) return null
        var cursor = descriptionEnd + terminatorSize(encoding)
        val lines = mutableListOf<String>()
        while (cursor < end) {
            val textEnd = findTerminator(bytes, cursor, end, encoding)
            if (textEnd < 0 || textEnd + terminatorSize(encoding) + 4 > end) break
            val text = decode(bytes, cursor, textEnd - cursor, encoding).trim()
            cursor = textEnd + terminatorSize(encoding)
            val timestamp = readBigEndianInt(bytes, cursor).toLong() and 0xffffffffL
            cursor += 4
            if (text.isNotBlank()) {
                val minutes = timestamp / 60_000
                if (minutes <= 999) {
                    val seconds = timestamp / 1_000 % 60
                    val millis = timestamp % 1_000
                    lines += String.format(Locale.ROOT, "[%02d:%02d.%03d]%s", minutes, seconds, millis, text)
                }
            }
        }
        return if (lines.isEmpty()) null else lines.joinToString("\n")
    }

    private fun charset(encodingByte: Byte): Charset = when (encodingByte.toInt() and 0xff) {
        0 -> StandardCharsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> StandardCharsets.UTF_8
        else -> throw IllegalArgumentException("The embedded ID3 lyrics use an unknown text encoding.")
    }

    private fun findTerminator(bytes: ByteArray, start: Int, end: Int, charset: Charset): Int {
        if (charset == Charsets.UTF_16 || charset == Charsets.UTF_16BE) {
            var index = start
            while (index + 1 < end) {
                if (bytes[index] == 0.toByte() && bytes[index + 1] == 0.toByte()) return index
                index += 2
            }
        } else {
            for (index in start until end) {
                if (bytes[index] == 0.toByte()) return index
            }
        }
        return -1
    }

    private fun terminatorSize(charset: Charset): Int =
        if (charset == Charsets.UTF_16 || charset == Charsets.UTF_16BE) 2 else 1

    private fun decode(bytes: ByteArray, start: Int, size: Int, charset: Charset): String =
        String(bytes, start, size, charset)

    private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int {
        require(offset >= 0 && offset + 4 <= bytes.size) { "The embedded ID3 header is incomplete." }
        require((0..3).all { bytes[offset + it].toInt() and 0x80 == 0 }) {
            "The embedded ID3 size field is invalid."
        }
        return ((bytes[offset].toInt() and 0x7f) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7f) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7f) shl 7) or
            (bytes[offset + 3].toInt() and 0x7f)
    }

    private fun readBigEndianInt(bytes: ByteArray, offset: Int): Int {
        require(offset >= 0 && offset + 4 <= bytes.size) { "The embedded ID3 frame is incomplete." }
        return ((bytes[offset].toInt() and 0xff) shl 24) or
            ((bytes[offset + 1].toInt() and 0xff) shl 16) or
            ((bytes[offset + 2].toInt() and 0xff) shl 8) or
            (bytes[offset + 3].toInt() and 0xff)
    }

    private fun readThreeByteInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xff) shl 16) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            (bytes[offset + 2].toInt() and 0xff)
}
