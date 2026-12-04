package com.sonicflow.music.data.remote

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class CoverArtArchiveClient(
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val wait: (Long) -> Unit = Thread::sleep,
) {
    @Volatile
    private var lastRequestAtMs = 0L

    @Synchronized
    fun downloadFrontArtwork(releaseMbid: String, destinationDirectory: File): File? {
        require(releaseMbid.matches(RELEASE_MBID_PATTERN)) { "MusicBrainz release ID is invalid." }
        val destination = File(destinationDirectory, "$releaseMbid.img")
        if (destination.isFile && destination.length() > 0) return destination

        val spacingMs = (MIN_REQUEST_INTERVAL_MS - (nowMs() - lastRequestAtMs)).coerceAtLeast(0L)
        if (spacingMs > 0) wait(spacingMs)
        lastRequestAtMs = nowMs()

        val connection = connectionFactory(URL("$BASE_URL/$releaseMbid/front-250"))
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("Accept", "image/jpeg, image/png, image/webp")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status == HTTP_TOO_MANY_REQUESTS || status == HTTP_SERVICE_UNAVAILABLE) {
                throw IOException("Cover Art Archive is temporarily rate-limited (HTTP $status).")
            }
            if (status !in 200..299) throw IOException("Cover Art Archive request failed with HTTP $status.")
            if (!connection.contentType.orEmpty().startsWith("image/", ignoreCase = true)) {
                throw IOException("Cover Art Archive returned a non-image response.")
            }
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > MAX_IMAGE_BYTES) {
                        throw IOException("Cover artwork exceeded the 8 MB size limit.")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            require(isSupportedImage(bytes)) { "Cover Art Archive returned an unsupported image." }
            require(destinationDirectory.exists() || destinationDirectory.mkdirs()) {
                "Could not create the cover-art cache directory."
            }
            val temporary = File(destinationDirectory, "$releaseMbid.tmp")
            try {
                temporary.writeBytes(bytes)
                if (!temporary.renameTo(destination)) {
                    throw IOException("Could not save cover artwork to the local cache.")
                }
            } finally {
                if (temporary.exists() && !temporary.delete()) {
                    throw IOException("Could not clean up a temporary cover-art file.")
                }
            }
            return destination
        } finally {
            connection.disconnect()
        }
    }

    private fun isSupportedImage(bytes: ByteArray): Boolean =
        bytes.size >= 12 && (
            bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() ||
                bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte() ||
                String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
            )

    private companion object {
        const val BASE_URL = "https://coverartarchive.org/release"
        const val USER_AGENT = "SonicFlow/1.0 (https://github.com/akramkazmi71/music-player)"
        const val MIN_REQUEST_INTERVAL_MS = 1_100L
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 10_000
        const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_SERVICE_UNAVAILABLE = 503
        val RELEASE_MBID_PATTERN = Regex("[0-9a-fA-F-]{36}")
    }
}
