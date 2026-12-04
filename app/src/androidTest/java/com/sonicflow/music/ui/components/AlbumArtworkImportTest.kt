package com.sonicflow.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AlbumArtworkImportTest {
    @Test
    fun copiesAndStoresValidArtworkForAnAlbum() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val albumId = (UUID.randomUUID().hashCode().toLong() and 0x7fffffffL) + 1L
        val source = File(context.cacheDir, "artwork-${UUID.randomUUID()}.png")
        val bitmap = Bitmap.createBitmap(12, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.MAGENTA)
        var savedArtwork: File? = null
        try {
            source.outputStream().use { output ->
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }

            savedArtwork = importAlbumArtwork(context, albumId, Uri.fromFile(source))
            val saved = requireNotNull(savedArtwork)
            val decoded = requireNotNull(BitmapFactory.decodeFile(saved.absolutePath))
            assertTrue(saved.isFile)
            assertEquals(12, decoded.width)
            assertEquals(8, decoded.height)
            decoded.recycle()
        } finally {
            bitmap.recycle()
            source.delete()
            savedArtwork?.delete()
        }
    }

    @Test
    fun rejectsNonImageFilesWithoutSavingThem() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val albumId = (UUID.randomUUID().hashCode().toLong() and 0x7fffffffL) + 1L
        val source = File(context.cacheDir, "not-artwork-${UUID.randomUUID()}.txt")
        source.writeText("not an image")

        try {
            assertThrows(IllegalArgumentException::class.java) {
                importAlbumArtwork(context, albumId, Uri.fromFile(source))
            }
            assertTrue(!File(context.filesDir, "manual-album-artwork/$albumId.img").exists())
        } finally {
            source.delete()
        }
    }
}
