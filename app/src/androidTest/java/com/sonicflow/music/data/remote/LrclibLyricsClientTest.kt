package com.sonicflow.music.data.remote

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonicflow.music.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

@RunWith(AndroidJUnit4::class)
class LrclibLyricsClientTest {
    @Test
    fun usesEncodedTrackSignatureAndPrefersSyncedLyrics() {
        lateinit var requestUrl: URL
        val client = LrclibLyricsClient(
            connectionFactory = { url ->
                requestUrl = url
                FakeConnection(
                    url = url,
                    status = 200,
                    body = """
                        {
                          "id": 824,
                          "plainLyrics": "Plain",
                          "syncedLyrics": "[00:01.00]Timed"
                        }
                    """.trimIndent(),
                )
            },
            nowMs = { 10_000L },
            wait = {},
        )

        val result = client.findLyrics(testSong())

        assertTrue(requestUrl.query.contains("track_name=Love+%26+Light"))
        assertTrue(requestUrl.query.contains("artist_name=The+Artist"))
        assertTrue(requestUrl.query.contains("album_name=First+%2B+Last"))
        assertEquals("SonicFlow/1.0 (https://github.com/akramkazmi71/music-player)", lastUserAgent)
        assertEquals(RemoteLyrics("[00:01.00]Timed", 824L, true), result)
    }

    @Test
    fun returnsNullForNotFoundAndUsesPlainLyricsWhenNoTimedTextExists() {
        var status = 404
        val client = LrclibLyricsClient(
            connectionFactory = { url ->
                if (status == 404) FakeConnection(url, 404, "")
                else FakeConnection(url, 200, """{"id": 1, "plainLyrics": "Plain"}""")
            },
            nowMs = { 10_000L },
            wait = {},
        )
        assertNull(client.findLyrics(testSong()))

        status = 200
        val result = client.findLyrics(testSong())
        assertEquals(RemoteLyrics("Plain", 1L, false), result)
    }

    @Test
    fun honorsRetryAfterAndDoesNotIssueAnotherRequestDuringBackoff() {
        var requestCount = 0
        var now = 10_000L
        val client = LrclibLyricsClient(
            connectionFactory = { url ->
                requestCount += 1
                FakeConnection(url, 429, """{"statusCode":429}""", retryAfter = "15")
            },
            nowMs = { now },
            wait = {},
        )

        val firstError = runCatching { client.findLyrics(testSong()) }.exceptionOrNull()
        assertTrue(firstError is LyricsRateLimitException)
        assertEquals(15L, (firstError as LyricsRateLimitException).retryAfterSeconds)

        now += 1_000L
        val secondError = runCatching { client.findLyrics(testSong()) }.exceptionOrNull()
        assertTrue(secondError is LyricsRateLimitException)
        assertEquals(14L, (secondError as LyricsRateLimitException).retryAfterSeconds)
        assertEquals(1, requestCount)
    }

    private fun testSong() = Song(
        id = 42L,
        title = "Love & Light",
        artist = "The Artist",
        album = "First + Last",
        durationMs = 183_500L,
        uri = Uri.parse("content://media/external/audio/media/42"),
        albumId = 8L,
        dateAdded = 1L,
    )

    private class FakeConnection(
        url: URL,
        private val status: Int,
        private val body: String,
        private val retryAfter: String? = null,
    ) : HttpURLConnection(url) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getContentType() = "application/json; charset=utf-8"
        override fun getHeaderField(name: String): String? =
            if (name.equals("Retry-After", ignoreCase = true)) retryAfter else null

        override fun getInputStream() =
            ByteArrayInputStream(body.toByteArray(StandardCharsets.UTF_8))

        override fun setRequestProperty(key: String, value: String) {
            if (key.equals("User-Agent", ignoreCase = true)) lastUserAgent = value
        }
    }

    private companion object {
        var lastUserAgent: String? = null
    }
}
