package com.sonicflow.music.data.remote

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonicflow.music.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

@RunWith(AndroidJUnit4::class)
class MusicBrainzClientTest {
    @Test
    fun sendsIdentifyingRequestParsesReleaseDetailsAndCachesResults() {
        var requests = 0
        var requestUrl = ""
        lateinit var connection: FakeMusicBrainzConnection
        val client = MusicBrainzClient(connectionFactory = { url ->
            requests++
            requestUrl = url.toString()
            FakeMusicBrainzConnection(url, RESPONSE).also { connection = it }
        })

        val first = client.search(song())
        val cached = client.search(song())

        assertEquals(1, requests)
        assertTrue(requestUrl.contains("recording"))
        assertTrue(requestUrl.contains("%22Blue+Train%22"))
        assertTrue(connection.getRequestProperty("User-Agent").startsWith("SonicFlow/1.0"))
        assertEquals(first, cached)
        assertEquals(
            MusicBrainzRecording(
                recordingMbid = "recording-mbid",
                title = "Blue Train",
                artist = "John Coltrane",
                album = "Blue Train",
                releaseDate = "1957-09",
                releaseMbid = "release-mbid",
                score = 100,
            ),
            first.single(),
        )
    }

    @Test
    fun enforcesMusicBrainzRequestIntervalAndRejectsBadStatus() {
        var currentTime = 10_000L
        val waits = mutableListOf<Long>()
        var status = 200
        val client = MusicBrainzClient(
            connectionFactory = { url -> FakeMusicBrainzConnection(url, """{"recordings":[]}""", status) },
            nowMs = { currentTime },
            wait = { delay ->
                waits += delay
                currentTime += delay
            },
        )

        client.search(song())
        currentTime += 200
        client.search(song("Different track"))
        assertEquals(listOf(900L), waits)

        status = 503
        val failingClient = MusicBrainzClient(
            connectionFactory = { url -> FakeMusicBrainzConnection(url, "temporarily unavailable", status) },
            wait = {},
        )
        try {
            failingClient.search(song())
            error("Expected MusicBrainz HTTP failure.")
        } catch (error: java.io.IOException) {
            assertTrue(error.message.orEmpty().contains("503"))
        }
    }

    @Test
    fun retriesBusyServerWithBackoffAndSucceeds() {
        var requests = 0
        var currentTime = System.currentTimeMillis()
        val waits = mutableListOf<Long>()
        val client = MusicBrainzClient(
            connectionFactory = { url ->
                requests++
                if (requests < 3) FakeMusicBrainzConnection(url, "temporarily unavailable", 503)
                else FakeMusicBrainzConnection(url, """{"recordings":[]}""")
            },
            nowMs = { currentTime },
            wait = { delay ->
                waits += delay
                currentTime += delay
            },
        )

        assertTrue(client.search(song()).isEmpty())
        assertEquals(3, requests)
        assertEquals(listOf(2_000L, 4_000L), waits.filter { it >= 2_000L })
    }

    private fun song(title: String = "Blue Train") = Song(
        id = 1L,
        title = title,
        artist = "John Coltrane",
        album = "",
        durationMs = 1_000L,
        uri = Uri.parse("content://media/external/audio/media/1"),
        albumId = 1L,
        dateAdded = 1L,
    )

    private class FakeMusicBrainzConnection(
        url: URL,
        private val body: String,
        private val status: Int = 200,
    ) : HttpURLConnection(url) {
        override fun disconnect() = Unit
        override fun usingProxy(): Boolean = false
        override fun connect() = Unit
        override fun getResponseCode(): Int = status
        override fun getContentType(): String = "application/json"
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray(StandardCharsets.UTF_8))
    }

    private companion object {
        const val RESPONSE = """
            {
              "recordings": [{
                "id": "recording-mbid",
                "title": "Blue Train",
                "score": "100",
                "artist-credit": [{
                  "name": "John Coltrane",
                  "joinphrase": "",
                  "artist": {"name": "John Coltrane"}
                }],
                "releases": [{
                  "id": "release-mbid",
                  "title": "Blue Train",
                  "date": "1957-09"
                }]
              }]
            }
        """
    }
}
