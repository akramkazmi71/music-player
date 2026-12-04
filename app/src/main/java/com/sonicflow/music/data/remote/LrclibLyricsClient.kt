package com.sonicflow.music.data.remote

import com.sonicflow.music.domain.model.Song
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class RemoteLyrics(
    val text: String,
    val recordId: Long,
    val isSynced: Boolean,
)

class LyricsRateLimitException(
    val retryAfterSeconds: Long,
) : IOException("LRCLIB rate limit reached. Try again in about $retryAfterSeconds seconds.")

class LrclibLyricsClient(
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val wait: (Long) -> Unit = Thread::sleep,
) {
    @Volatile
    private var blockedUntilEpochMs = 0L
    private var lastRequestAtMs = 0L

    @Synchronized
    fun findLyrics(song: Song): RemoteLyrics? {
        require(song.title.isNotBlank()) { "A track title is required to search LRCLIB." }
        require(song.artist.isNotBlank()) { "An artist is required to search LRCLIB." }

        val now = nowMs()
        if (now < blockedUntilEpochMs) {
            throw LyricsRateLimitException((blockedUntilEpochMs - now + 999) / 1_000)
        }
        val backoffMs = (blockedUntilEpochMs - now).coerceAtLeast(0L)
        val spacingMs = (MIN_REQUEST_INTERVAL_MS - (now - lastRequestAtMs)).coerceAtLeast(0L)
        val delayMs = maxOf(backoffMs, spacingMs)
        if (delayMs > 0) wait(delayMs)

        val requestAt = nowMs()
        if (requestAt < blockedUntilEpochMs) {
            throw LyricsRateLimitException((blockedUntilEpochMs - requestAt + 999) / 1_000)
        }
        lastRequestAtMs = requestAt

        val connection = connectionFactory(URL(buildLookupUrl(song)))
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)

            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status == HTTP_TOO_MANY_REQUESTS) {
                val retryAfter = connection.getHeaderField("Retry-After")
                    ?.toLongOrNull()
                    ?.coerceAtLeast(1L)
                    ?: DEFAULT_RATE_LIMIT_WAIT_SECONDS
                blockedUntilEpochMs = nowMs() + retryAfter * 1_000
                throw LyricsRateLimitException(retryAfter)
            }
            if (status == HTTP_SERVICE_UNAVAILABLE) {
                val retryAfter = connection.getHeaderField("Retry-After")
                    ?.toLongOrNull()
                    ?.coerceAtLeast(1L)
                    ?: 1L
                blockedUntilEpochMs = maxOf(blockedUntilEpochMs, nowMs() + retryAfter * 1_000)
                throw IOException("LRCLIB is temporarily unavailable. Try again in $retryAfter seconds.")
            }
            if (status !in 200..299) {
                throw IOException("LRCLIB request failed with HTTP $status.")
            }

            val contentType = connection.contentType.orEmpty()
            if (!contentType.contains("application/json", ignoreCase = true)) {
                throw IOException("LRCLIB returned an unexpected response type.")
            }
            val body = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > MAX_RESPONSE_BYTES) {
                        throw IOException("LRCLIB response exceeded the size limit.")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray().toString(StandardCharsets.UTF_8)
            }
            return parseResponse(body)
        } finally {
            connection.disconnect()
        }
    }

    internal fun buildLookupUrl(song: Song): String {
        val parameters = buildList {
            add("track_name" to song.title)
            add("artist_name" to song.artist)
            song.album.takeIf(String::isNotBlank)?.let { add("album_name" to it) }
            (song.durationMs / 1_000).takeIf { it in 1..3_600 }?.let {
                add("duration" to it.toString())
            }
        }
        return "https://lrclib.net/api/get?" + parameters.joinToString("&") { (key, value) ->
            "${key}=${value.urlEncoded()}"
        }
    }

    internal fun parseResponse(body: String): RemoteLyrics {
        try {
            val json = JSONObject(body)
            val synced = json.optString("syncedLyrics").trim().takeIf(String::isNotEmpty)
            val plain = json.optString("plainLyrics").trim().takeIf(String::isNotEmpty)
            val lyrics = synced ?: plain
                ?: throw IOException("LRCLIB found a record without usable lyrics.")
            return RemoteLyrics(
                text = lyrics,
                recordId = json.getLong("id"),
                isSynced = synced != null,
            )
        } catch (error: JSONException) {
            throw IOException("LRCLIB returned invalid lyrics data.", error)
        }
    }

    private fun String.urlEncoded(): String =
        URLEncoder.encode(this, StandardCharsets.UTF_8.name())

    private companion object {
        const val USER_AGENT = "SonicFlow/1.0 (https://github.com/akramkazmi71/music-player)"
        const val MIN_REQUEST_INTERVAL_MS = 350L
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 8_000
        const val MAX_RESPONSE_BYTES = 1_048_576
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_SERVICE_UNAVAILABLE = 503
        const val DEFAULT_RATE_LIMIT_WAIT_SECONDS = 60L
    }
}
