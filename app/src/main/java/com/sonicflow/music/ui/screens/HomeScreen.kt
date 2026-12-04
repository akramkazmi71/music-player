package com.sonicflow.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.domain.library.ForgottenMusicSelector
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.ui.components.AlbumArtwork

@Composable
fun HomeScreen(
    songs: List<Song>,
    favoriteSongIds: Set<Long>,
    recentlyPlayedSongIds: List<Long>,
    listeningStatistics: List<ListeningStatisticsEntity>,
    onToggleFavorite: (Long) -> Unit,
    loading: Boolean,
    error: String?,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    onPlayAll: () -> Unit,
    currentSongId: Long?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onPlayPause: () -> Unit,
    artworkRevision: Int,
    onOpenLibrary: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenFolders: () -> Unit,
) {
    val recentlyAdded = remember(songs) { songs.sortedByDescending(Song::dateAdded) }
    val recentlyPlayed = remember(songs, recentlyPlayedSongIds) {
        val byId = songs.associateBy(Song::id)
        recentlyPlayedSongIds.mapNotNull(byId::get)
    }
    val favorites = remember(songs, favoriteSongIds) { songs.filter { it.id in favoriteSongIds } }
    val forgottenSongs = remember(songs, listeningStatistics) {
        ForgottenMusicSelector.select(songs, listeningStatistics, System.currentTimeMillis())
    }
    val featured = recentlyAdded.firstOrNull()
    val heroMotion = rememberInfiniteTransition(label = "home artwork motion")
    val heroArtworkScale by heroMotion.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(tween(8_000, easing = FastOutSlowInEasing), AnimationRepeatMode.Reverse),
        label = "home artwork drift",
    )
    val totalPlays = listeningStatistics.sumOf(ListeningStatisticsEntity::playCount)
    val totalListeningMs = listeningStatistics.sumOf(ListeningStatisticsEntity::listenedDurationMs)
    val listeningHours = totalListeningMs / 3_600_000L
    val listeningMinutes = (totalListeningMs % 3_600_000L) / 60_000L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("S O N I C F L O W", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Good music,\nclose at hand.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, lineHeight = MaterialTheme.typography.headlineLarge.lineHeight)
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${songs.size}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text("TRACKS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Box(Modifier.fillMaxWidth().height(236.dp).clip(RoundedCornerShape(28.dp))) {
                if (featured != null) {
                    AlbumArtwork(featured.albumId, featured.title, Modifier.fillMaxSize().graphicsLayer { scaleX = heroArtworkScale; scaleY = heroArtworkScale }, artworkRevision, showPlaceholderMark = false)
                } else {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = .78f), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.background))))
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black.copy(alpha = .18f), androidx.compose.ui.graphics.Color.Black.copy(alpha = .88f)))))
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(if (featured == null) "YOUR MUSIC, YOURS ALONE" else "FRESH FROM YOUR LIBRARY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(featured?.title ?: "Bring your music\ninto the room.", style = MaterialTheme.typography.headlineSmall, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(featured?.artist ?: "Offline listening begins here.", style = MaterialTheme.typography.bodyMedium, color = androidx.compose.ui.graphics.Color.White.copy(alpha = .76f), maxLines = 1)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                if (featured == null) onRequestAudioPermission()
                                else if (featured.id == currentSongId) onPlayPause()
                                else onPlaySong(featured)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        ) {
                            if (featured != null) Icon(if (featured.id == currentSongId && isPlaying) androidx.compose.material.icons.Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                            Text(if (featured == null) "Find my music" else if (featured.id == currentSongId && isPlaying) "Pause" else "Listen now")
                        }
                        if (songs.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onPlayAll,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = androidx.compose.ui.graphics.Color.White),
                            ) { Text("Play all") }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccess(Icons.Filled.LibraryMusic, "Library", "All your tracks", onOpenLibrary, Modifier.weight(1f))
                QuickAccess(Icons.AutoMirrored.Filled.PlaylistPlay, "Playlists", "Made by you", onOpenPlaylists, Modifier.weight(1f))
                QuickAccess(Icons.Filled.FolderOpen, "Folders", "Browse files", onOpenFolders, Modifier.weight(1f))
            }
        }

        if (error != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Library needs attention", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer)
                        OutlinedButton(onClick = onRefresh) { Text("Try again") }
                    }
                }
            }
        }

        if (loading) {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("  Finding your music…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (songs.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(if (hasAudioPermission) "A little quiet in here" else "Your library is waiting", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (hasAudioPermission) "No supported audio files were found. Add music to your device, then scan again."
                            else "Allow audio access to find music stored on this device. Your collection stays private and offline.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = if (hasAudioPermission) onRefresh else onRequestAudioPermission) {
                            Text(if (hasAudioPermission) "Scan again" else "Allow music access")
                        }
                    }
                }
            }
        }

        if (recentlyAdded.isNotEmpty()) {
            item { SectionHeading("Recently added", "See library", onOpenLibrary) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyAdded.take(12), key = { "added-${it.id}" }) { song ->
                        ArtworkPickCard(song, artworkRevision, onPlay = { onPlaySong(song) })
                    }
                }
            }
        }

        if (favorites.isNotEmpty()) {
            item { SectionHeading("The ones you love", "${favorites.size} saved") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favorites.take(12), key = { "fav-${it.id}" }) { song ->
                        ArtworkPickCard(song, artworkRevision, onPlay = { onPlaySong(song) })
                    }
                }
            }
        }

        if (recentlyPlayed.isNotEmpty()) {
            item { SectionHeading("Pick up where you left off", "Recently played") }
            items(recentlyPlayed.take(6), key = { "recent-${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isFavorite = song.id in favoriteSongIds,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onTogglePlayback = onPlayPause,
                    artworkRevision = artworkRevision,
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onClick = { onPlaySong(song) },
                )
            }
        }

        if (totalPlays > 0L || totalListeningMs > 0L) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("YOUR LISTENING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("$totalPlays plays · ${listeningHours}h ${listeningMinutes}m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text("↗", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }

        if (forgottenSongs.isNotEmpty()) {
            item {
                SectionHeading("A song you forgot", "90+ days away")
                Button(onClick = { onPlaySongs(forgottenSongs) }, modifier = Modifier.padding(top = 10.dp)) { Text("Revisit ${forgottenSongs.size} tracks") }
            }
        }
    }
}

@Composable
private fun QuickAccess(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun SectionHeading(title: String, hint: String, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = if (onClick != null) Modifier.clickable(onClick = onClick).padding(start = 8.dp, bottom = 3.dp) else Modifier.padding(start = 8.dp, bottom = 3.dp),
        )
    }
}

@Composable
private fun ArtworkPickCard(song: Song, artworkRevision: Int, onPlay: () -> Unit) {
    Column(Modifier.width(142.dp).clickable(onClick = onPlay), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        AlbumArtwork(song.albumId, song.title, Modifier.size(142.dp), artworkRevision)
        Text(song.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(song.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
