package com.sonicflow.music.data.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@RunWith(AndroidJUnit4::class)
class CoverArtArchiveClientTest {
    @Test
    fun downloadsAndCachesValidatedFrontArtwork() {
        val directory = File(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "cover-art-archive-test",
        )
        val releaseId = "12345678-1234-1234-1234-123456789abc"
        val body = PNG_1X1
        var requests = 0
        lateinit var requestUrl: String
        val client = CoverArtArchiveClient(connectionFactory = { url ->
            requests++
            requestUrl = url.toString()
            FakeCoverArtConnection(url, body)
        })

        try {
            val artwork = client.downloadFrontArtwork(releaseId, directory)
            val cached = client.downloadFrontArtwork(releaseId, directory)

            assertEquals(1, requests)
            assertTrue(requestUrl.endsWith("/$releaseId/front-250"))
            assertEquals(File(directory, "$releaseId.img"), artwork)
            assertEquals(artwork, cached)
            assertTrue(artwork!!.readBytes().contentEquals(body))
        } finally {
            directory.listFiles()?.forEach(File::delete)
            directory.delete()
        }
    }

    @Test
    fun treatsMissingCoverAsOptionalAndRejectsBadIdsAndNonImageResponses() {
        val directory = File(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "cover-art-archive-missing-test",
        )
        val releaseId = "12345678-1234-1234-1234-123456789abc"
        try {
            val missing = CoverArtArchiveClient(
                connectionFactory = { url -> FakeCoverArtConnection(url, ByteArray(0), status = 404) },
            )
            assertEquals(null, missing.downloadFrontArtwork(releaseId, directory))
            assertFalse(directory.exists())
            try {
                missing.downloadFrontArtwork("../invalid", directory)
                error("Expected invalid MusicBrainz release ID.")
            } catch (error: IllegalArgumentException) {
                assertTrue(error.message.orEmpty().contains("release ID"))
            }

            val invalidResponse = CoverArtArchiveClient(
                connectionFactory = { url ->
                    FakeCoverArtConnection(url, "not an image".toByteArray(), contentType = "text/html")
                },
            )
            try {
                invalidResponse.downloadFrontArtwork(releaseId, directory)
                error("Expected non-image response to be rejected.")
            } catch (error: java.io.IOException) {
                assertTrue(error.message.orEmpty().contains("non-image"))
            }
        } finally {
            directory.listFiles()?.forEach(File::delete)
            directory.delete()
        }
    }

    private class FakeCoverArtConnection(
        url: URL,
        private val body: ByteArray,
        private val status: Int = 200,
        private val contentType: String = "image/png",
    ) : HttpURLConnection(url) {
        override fun disconnect() = Unit
        override fun usingProxy(): Boolean = false
        override fun connect() = Unit
        override fun getResponseCode(): Int = status
        override fun getContentType(): String = contentType
        override fun getInputStream() = ByteArrayInputStream(body)
    }

    private companion object {
        val PNG_1X1 = byteArrayOf(
            0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
            0, 0, 0, 0,
        )
    }
}
