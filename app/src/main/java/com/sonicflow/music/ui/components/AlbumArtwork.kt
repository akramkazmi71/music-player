package com.sonicflow.music.ui.components

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

@Composable
fun AlbumArtwork(
    albumId: Long?,
    label: String,
    modifier: Modifier = Modifier,
    artworkRevision: Int = 0,
    showPlaceholderMark: Boolean = true,
) {
    val context = LocalContext.current
    val artwork = produceState<Bitmap?>(initialValue = null, albumId, artworkRevision) {
        value = albumId?.let { id ->
            withContext(Dispatchers.IO) { loadAlbumArtwork(context, id) }
        }
    }.value

    val palette = rememberArtworkPalette(albumId, label)
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = "$label album artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(palette.stops)))
            Canvas(Modifier.fillMaxSize()) {
                val shortSide = size.minDimension
                // Oversized translucent discs create a soft, sleeve-like focal point.
                drawCircle(palette.glow.copy(alpha = .42f), radius = shortSide * .43f, center = androidx.compose.ui.geometry.Offset(size.width * .83f, size.height * .18f))
                drawCircle(palette.highlight.copy(alpha = .30f), radius = shortSide * .30f, center = androidx.compose.ui.geometry.Offset(size.width * .16f, size.height * .82f))
                drawCircle(Color.White.copy(alpha = .18f), radius = shortSide * .31f, center = androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * .68f), style = Stroke(width = shortSide * .012f))
                drawCircle(Color.White.copy(alpha = .11f), radius = shortSide * .39f, center = androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * .68f), style = Stroke(width = shortSide * .008f))
                rotate(degrees = -24f, pivot = androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * .68f)) {
                    for (index in 0..6) {
                        val barHeight = shortSide * (.10f + ((index * 7 + palette.seed) % 11) * .018f)
                        drawLine(Color.White.copy(alpha = .48f), androidx.compose.ui.geometry.Offset(size.width * (.58f + index * .045f), size.height * .68f - barHeight / 2), androidx.compose.ui.geometry.Offset(size.width * (.58f + index * .045f), size.height * .68f + barHeight / 2), strokeWidth = shortSide * .018f)
                    }
                }
                drawCircle(Color.White.copy(alpha = .48f), radius = shortSide * .018f, center = androidx.compose.ui.geometry.Offset(size.width * .20f, size.height * .22f))
            }
            if (showPlaceholderMark) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val markSize = (maxWidth.value * .40f).coerceIn(14f, 64f).sp
                    Text(
                        label.trim().firstOrNull()?.uppercase() ?: "♪",
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                        color = Color.White.copy(alpha = .92f),
                        fontSize = markSize,
                        lineHeight = (markSize.value * 1.05f).sp,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
            }
        }
    }
}

/**
 * Representative accent color for a track's art, used to tint immersive surfaces (Now Playing).
 * Uses the real embedded/album artwork when available (saturation-weighted average), and falls
 * back to the deterministic placeholder palette so there is always a sensible color.
 */
@Composable
fun rememberArtworkAccent(albumId: Long?, label: String, artworkRevision: Int = 0): Color {
    val context = LocalContext.current
    val palette = rememberArtworkPalette(albumId, label)
    val fallback = palette.stops.getOrElse(1) { palette.glow }
    return produceState(fallback, albumId, artworkRevision, fallback) {
        value = albumId?.let { id ->
            withContext(Dispatchers.IO) { loadAlbumArtwork(context, id)?.let(::dominantAccent) }
        } ?: fallback
    }.value
}

/** The decoded artwork bitmap for a track, for immersive backgrounds (blurred Now Playing). */
@Composable
fun rememberArtworkBitmap(albumId: Long?, artworkRevision: Int = 0): Bitmap? {
    val context = LocalContext.current
    return produceState<Bitmap?>(null, albumId, artworkRevision) {
        value = albumId?.let { id -> withContext(Dispatchers.IO) { loadAlbumArtwork(context, id) } }
    }.value
}

private fun dominantAccent(bitmap: Bitmap): Color {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return Color(0xFF444444)
    val step = maxOf(1, maxOf(w, h) / 44)
    var rSum = 0.0; var gSum = 0.0; var bSum = 0.0; var weightSum = 0.0
    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val p = bitmap.getPixel(x, y)
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val mx = maxOf(r, maxOf(g, b))
            val mn = minOf(r, minOf(g, b))
            val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx
            // Favor saturated, mid-bright pixels so the accent reads as the art's "color".
            val weight = (0.12f + sat) * (if (mx in 40..235) 1.0f else 0.4f)
            rSum += r * weight; gSum += g * weight; bSum += b * weight; weightSum += weight
            x += step
        }
        y += step
    }
    if (weightSum == 0.0) return Color(0xFF444444)
    return Color((rSum / weightSum).toInt(), (gSum / weightSum).toInt(), (bSum / weightSum).toInt())
}

private data class ArtworkPalette(
    val stops: List<Color>,
    val glow: Color,
    val highlight: Color,
    val seed: Int,
)

@androidx.compose.runtime.Composable
private fun rememberArtworkPalette(albumId: Long?, label: String): ArtworkPalette {
    return remember(albumId, label) {
        val seed = (albumId?.hashCode() ?: label.trim().lowercase().hashCode()) and Int.MAX_VALUE
        val palettes = listOf(
            listOf(Color(0xFF35133E), Color(0xFFB52C68), Color(0xFFFF8A62)),
            listOf(Color(0xFF082B43), Color(0xFF087E8B), Color(0xFF62D5C7)),
            listOf(Color(0xFF4A2113), Color(0xFFC35B24), Color(0xFFF5B94C)),
            listOf(Color(0xFF142C27), Color(0xFF42764F), Color(0xFFC5D978)),
            listOf(Color(0xFF281C58), Color(0xFF764FC1), Color(0xFFE178B1)),
            listOf(Color(0xFF172748), Color(0xFF3B69B4), Color(0xFF76BDEB)),
            listOf(Color(0xFF4D172D), Color(0xFFC23E53), Color(0xFFFF9B76)),
            listOf(Color(0xFF153B3B), Color(0xFF318C83), Color(0xFFA7D99B)),
        )
        val colors = palettes[seed % palettes.size]
        ArtworkPalette(colors, colors.last(), colors.first(), seed)
    }
}

private fun loadAlbumArtwork(context: Context, albumId: Long): Bitmap? {
    AlbumArtworkCache.bitmaps.get(albumId)?.let { return it }
    val manualFile = manualAlbumArtworkFile(context, albumId)
    if (manualFile.isFile) {
        decodeDownsampledBitmap(manualFile)?.let {
            return it.also { bitmap -> AlbumArtworkCache.bitmaps.put(albumId, bitmap) }
        }
    }
    val releaseId = context.getSharedPreferences(REMOTE_ALBUM_ARTWORK_PREFERENCES, Context.MODE_PRIVATE)
        .getString("$REMOTE_ALBUM_ARTWORK_KEY_PREFIX$albumId", null)
    if (releaseId != null) {
        val remoteFile = File(File(context.filesDir, REMOTE_ALBUM_ARTWORK_DIRECTORY), "$releaseId.img")
        val remoteBitmap = decodeDownsampledBitmap(remoteFile)
        if (remoteBitmap != null) return remoteBitmap.also { AlbumArtworkCache.bitmaps.put(albumId, it) }
    }
    val artworkUri = ContentUris.withAppendedId(
        Uri.parse("content://media/external/audio/albumart"),
        albumId,
    )
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = try {
        context.contentResolver.openInputStream(artworkUri)
    } catch (_: FileNotFoundException) {
        return null
    } ?: return null
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val bitmap = decodeDownsampledBitmap(context, artworkUri, bounds)
    return bitmap?.also { AlbumArtworkCache.bitmaps.put(albumId, it) }
}

fun importAlbumArtwork(context: Context, albumId: Long, source: Uri): File {
    require(albumId > 0L) { "A valid album is required to change its artwork." }
    val directory = File(context.filesDir, MANUAL_ALBUM_ARTWORK_DIRECTORY)
    if (!directory.exists() && !directory.mkdirs()) {
        error("The album artwork directory could not be created.")
    }
    val temporaryFile = File.createTempFile("album-$albumId-", ".tmp", directory)
    try {
        val input = context.contentResolver.openInputStream(source)
            ?: error("The selected artwork could not be opened.")
        input.use { inputStream ->
            temporaryFile.outputStream().use { outputStream ->
                val buffer = ByteArray(8 * 1024)
                var totalBytes = 0L
                while (true) {
                    val count = inputStream.read(buffer)
                    if (count < 0) break
                    totalBytes += count
                    require(totalBytes <= MAX_MANUAL_ARTWORK_BYTES) {
                        "Artwork images must be no larger than 20 MB."
                    }
                    outputStream.write(buffer, 0, count)
                }
            }
        }
        require(temporaryFile.length() > 0L) { "The selected artwork file is empty." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(temporaryFile.absolutePath, bounds)
        require(
            bounds.outWidth > 0 &&
                bounds.outHeight > 0 &&
                bounds.outWidth.toLong() * bounds.outHeight <= MAX_MANUAL_ARTWORK_PIXELS,
        ) { "The selected file is not a supported image or its dimensions are too large." }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
        }
        val decoded = BitmapFactory.decodeFile(temporaryFile.absolutePath, options)
            ?: error("The selected artwork image could not be decoded.")
        decoded.recycle()

        val destination = manualAlbumArtworkFile(context, albumId)
        if (!temporaryFile.renameTo(destination)) {
            error("The selected artwork could not be saved.")
        }
        clearRemoteAlbumArtwork(context, albumId)
        AlbumArtworkCache.bitmaps.remove(albumId)
        return destination
    } finally {
        if (temporaryFile.exists() && !temporaryFile.delete()) {
            throw IllegalStateException("Temporary album artwork could not be cleaned up.")
        }
    }
}

fun storeRemoteAlbumArtwork(context: Context, albumId: Long, releaseMbid: String) {
    require(albumId > 0L)
    require(releaseMbid.matches(Regex("[0-9a-fA-F-]{36}")))
    context.getSharedPreferences(REMOTE_ALBUM_ARTWORK_PREFERENCES, Context.MODE_PRIVATE)
        .edit()
        .putString("$REMOTE_ALBUM_ARTWORK_KEY_PREFIX$albumId", releaseMbid)
        .apply()
    AlbumArtworkCache.bitmaps.remove(albumId)
}

fun clearRemoteAlbumArtwork(context: Context, albumId: Long) {
    context.getSharedPreferences(REMOTE_ALBUM_ARTWORK_PREFERENCES, Context.MODE_PRIVATE)
        .edit()
        .remove("$REMOTE_ALBUM_ARTWORK_KEY_PREFIX$albumId")
        .apply()
    AlbumArtworkCache.bitmaps.remove(albumId)
}

private fun decodeDownsampledBitmap(file: File): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}

private fun manualAlbumArtworkFile(context: Context, albumId: Long): File =
    File(File(context.filesDir, MANUAL_ALBUM_ARTWORK_DIRECTORY), "$albumId.img")

private fun decodeDownsampledBitmap(
    context: Context,
    uri: Uri,
    bounds: BitmapFactory.Options,
): Bitmap? {
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
    return try {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (_: FileNotFoundException) {
        null
    }
}

private fun sampleSize(width: Int, height: Int): Int {
    var sampleSize = 1
    while (width / sampleSize > MAX_ARTWORK_DIMENSION || height / sampleSize > MAX_ARTWORK_DIMENSION) {
        sampleSize *= 2
    }
    return sampleSize
}

private const val MAX_ARTWORK_DIMENSION = 512
private const val ARTWORK_CACHE_SIZE_BYTES = 8 * 1024 * 1024
private const val REMOTE_ALBUM_ARTWORK_PREFERENCES = "remote_album_artwork"
private const val REMOTE_ALBUM_ARTWORK_KEY_PREFIX = "release_mbid_"
private const val REMOTE_ALBUM_ARTWORK_DIRECTORY = "cover-art"
private const val MANUAL_ALBUM_ARTWORK_DIRECTORY = "manual-album-artwork"
private const val MAX_MANUAL_ARTWORK_BYTES = 20L * 1024 * 1024
private const val MAX_MANUAL_ARTWORK_PIXELS = 100_000_000L

private object AlbumArtworkCache {
    val bitmaps = object : LruCache<Long, Bitmap>(ARTWORK_CACHE_SIZE_BYTES) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }
}
