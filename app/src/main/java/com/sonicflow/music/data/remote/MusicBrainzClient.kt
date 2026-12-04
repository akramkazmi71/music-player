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
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

data class MusicBrainzRecording(
    val recordingMbid: String,
    val title: String,
    val artist: String,
    val album: String?,
    val releaseDate: String?,
    val releaseMbid: String?,
    val score: Int,
)

class MusicBrainzHttpException(
    val statusCode: Int,
    val retryAfterMs: Long?,
) : IOException("MusicBrainz request failed with HTTP $statusCode.")

class MusicBrainzClient(
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val wait: (Long) -> Unit = Thread::sleep,
) {
    private val cache = ConcurrentHashMap<String, List<MusicBrainzRecording>>()

    @Synchronized
    fun search(song: Song): List<MusicBrainzRecording> {
        val normalizedSong = song.copy(
            title = TrackTitleNormalizer.normalize(song.title),
            artist = song.artist.trim().takeUnless { it.equals("unknown", true) || it.equals("unknown artist", true) }.orEmpty(),
        )
        require(normalizedSong.title.isNotBlank()) { "A usable track title is required for MusicBrainz search." }
        val queryKey = "${normalizedSong.title.lowercase()}\u0000${normalizedSong.artist.lowercase()}"
        cache[queryKey]?.let { return it }

        val url = URL(buildSearchUrl(normalizedSong))
        var lastError: IOException? = null
        for (attempt in 0 until MAX_ATTEMPTS) {
            waitForRateLimit()
            try {
                val connection = connectionFactory(url)
                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = CONNECT_TIMEOUT_MS
                    connection.readTimeout = READ_TIMEOUT_MS
                    connection.setRequestProperty("Accept", "application/json")
                    connection.setRequestProperty("User-Agent", USER_AGENT)
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        throw MusicBrainzHttpException(status, connection.retryAfterMillis())
                    }
                    if (!connection.contentType.orEmpty().contains("application/json", ignoreCase = true)) {
                        throw IOException("MusicBrainz returned an unexpected response type.")
                    }
                    val body = connection.inputStream.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8_192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (output.size() + count > MAX_RESPONSE_BYTES) {
                                throw IOException("MusicBrainz response exceeded the size limit.")
                            }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray().toString(StandardCharsets.UTF_8)
                    }
                    return parseResponse(body).also { cache[queryKey] = it }
                } finally {
                    connection.disconnect()
                }
            } catch (error: MusicBrainzHttpException) {
                if (!error.isTransient() || attempt == MAX_ATTEMPTS - 1) throw error
                lastError = error
                wait(retryDelay(attempt, error.retryAfterMs))
            } catch (error: IOException) {
                if (attempt == MAX_ATTEMPTS - 1) throw error
                lastError = error
                wait(retryDelay(attempt, null))
            }
        }
        throw lastError ?: IOException("MusicBrainz request failed after retries.")
    }

    internal fun buildSearchUrl(song: Song): String {
        return buildSearchUrl(song.title, song.artist)
    }

    internal fun buildSearchUrl(rawTitle: String, rawArtist: String): String {
        val title = TrackTitleNormalizer.normalize(rawTitle)
        val artist = rawArtist.trim().takeUnless { it.equals("unknown", true) || it.equals("unknown artist", true) }
        val query = buildString {
            append("recording:\"").append(title.escapeLucenePhrase()).append('\"')
            if (!artist.isNullOrBlank()) append(" AND artist:\"").append(artist.escapeLucenePhrase()).append('\"')
        }
        return "https://musicbrainz.org/ws/2/recording/?query=${query.urlEncoded()}&fmt=json&limit=5"
    }

    internal fun parseResponse(body: String): List<MusicBrainzRecording> {
        try {
            val recordings = JSONObject(body).optJSONArray("recordings") ?: return emptyList()
            return (0 until recordings.length()).mapNotNull { index ->
                val recording = recordings.optJSONObject(index) ?: return@mapNotNull null
                val artistCredit = recording.optJSONArray("artist-credit")
                val artist = buildString {
                    if (artistCredit != null) {
                        for (creditIndex in 0 until artistCredit.length()) {
                            val credit = artistCredit.optJSONObject(creditIndex) ?: continue
                            append(credit.optJSONObject("artist")?.optString("name").orEmpty())
                            append(credit.optString("joinphrase"))
                        }
                    }
                }.trim()
                val release = recording.optJSONArray("releases")?.optJSONObject(0)
                val date = release?.optString("date")?.takeIf(String::isNotBlank)
                val year = date?.take(4)?.toIntOrNull()
                val recordingId = recording.optString("id")
                val title = recording.optString("title").trim()
                if (recordingId.isBlank() || title.isBlank() || artist.isBlank()) return@mapNotNull null
                MusicBrainzRecording(
                    recordingMbid = recordingId,
                    title = title,
                    artist = artist,
                    album = release?.optString("title")?.takeIf(String::isNotBlank),
                    releaseDate = date,
                    releaseMbid = release?.optString("id")?.takeIf(String::isNotBlank),
                    score = recording.optInt("score", 0).coerceIn(0, 100),
                ).takeIf { year == null || year in 1000..9999 }
            }.sortedWith(compareByDescending(MusicBrainzRecording::score).thenBy { it.title.lowercase() })
        } catch (error: JSONException) {
            throw IOException("MusicBrainz returned invalid recording data.", error)
        }
    }

    private fun String.urlEncoded(): String = URLEncoder.encode(this, StandardCharsets.UTF_8.name())

    private fun String.escapeLucenePhrase(): String = replace("\\", "\\\\").replace("\"", "\\\"")

    private fun HttpURLConnection.retryAfterMillis(): Long? {
        val value = getHeaderField("Retry-After")?.trim() ?: return null
        val seconds = value.toLongOrNull()
        if (seconds != null) return (seconds.coerceAtLeast(0L) * 1_000L)
        return runCatching {
            (ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - nowMs())
                .coerceAtLeast(0L)
        }.getOrNull()
    }

    private fun MusicBrainzHttpException.isTransient(): Boolean = statusCode == 408 || statusCode == 429 || statusCode in 500..599

    private fun retryDelay(attempt: Int, retryAfterMs: Long?): Long =
        maxOf(retryAfterMs ?: 0L, RETRY_BASE_DELAY_MS * (1L shl attempt))

    private fun waitForRateLimit() {
        synchronized(rateLimitLock) {
            val spacingMs = (MIN_REQUEST_INTERVAL_MS - (nowMs() - lastRequestAtMs)).coerceAtLeast(0L)
            if (spacingMs > 0) wait(spacingMs)
            lastRequestAtMs = nowMs()
        }
    }

    private companion object {
        val rateLimitLock = Any()
        @Volatile var lastRequestAtMs = 0L
        const val USER_AGENT = "SonicFlow/1.0 (https://github.com/akramkazmi71/music-player)"
        const val MIN_REQUEST_INTERVAL_MS = 1_100L
        const val MAX_ATTEMPTS = 5
        const val RETRY_BASE_DELAY_MS = 2_000L
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 8_000
        const val MAX_RESPONSE_BYTES = 1_048_576
    }
}
