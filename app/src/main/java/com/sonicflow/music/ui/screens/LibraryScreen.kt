package com.sonicflow.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.automirrored.filled.Sort
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.data.remote.MusicBrainzRecording
import com.sonicflow.music.domain.library.DuplicateContentVerifier
import com.sonicflow.music.domain.library.DuplicateTrack
import com.sonicflow.music.domain.library.Id3TagMetadata
import com.sonicflow.music.domain.library.PotentialDuplicateFinder
import com.sonicflow.music.ui.components.AlbumArtwork
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    songs: List<Song>,
    favoriteSongIds: Set<Long>,
    recentlyPlayedSongIds: List<Long>,
    mostPlayedSongIds: List<Long>,
    onToggleFavorite: (Long) -> Unit,
    loading: Boolean,
    metadataEnrichmentStatus: String?,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    artworkRevision: Int,
    onQueueSong: (Song, Boolean) -> Unit,
    onUpdateSongMetadata: (Long, String, String, String, Int?, Int?) -> Unit,
    onExportMp3Copy: (Song, Id3TagMetadata) -> Unit,
    onChooseAlbumArtwork: (Long) -> Unit,
    musicBrainzLookupSongId: Long?,
    musicBrainzMatch: Pair<Long, MusicBrainzRecording>?,
    musicBrainzMessage: String?,
    onSearchMusicBrainz: (Song) -> Unit,
    onApplyMusicBrainzMatch: (Long, MusicBrainzRecording) -> Unit,
    onDismissMusicBrainzMatch: () -> Unit,
    onPlayAll: () -> Unit,
    onCycleShuffleMode: () -> Unit,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onPlayPause: () -> Unit = {},
    initialSection: String = "Songs",
    simplifiedPresentation: Boolean = false,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var sortBy by remember(initialSection) { mutableStateOf("Name") }
    var showSortMenu by remember { mutableStateOf(false) }
    var editingSong by remember { mutableStateOf<Song?>(null) }
    val songsById = songs.associateBy(Song::id)
    fun matchesSearch(song: Song): Boolean =
        searchQuery.isBlank() ||
            song.title.contains(searchQuery, ignoreCase = true) ||
            song.artist.contains(searchQuery, ignoreCase = true) ||
            song.album.contains(searchQuery, ignoreCase = true) ||
            song.genre.orEmpty().contains(searchQuery, ignoreCase = true)
    val searchedSongs = songs.filter(::matchesSearch)
    val duplicateGroups = remember(songs, searchQuery) {
        PotentialDuplicateFinder.find(
            searchedSongs.map { song ->
                DuplicateTrack(song.id, song.title, song.artist, song.durationMs, song.sizeBytes)
            },
        ).map { group -> group.mapNotNull { songsById[it.songId] } }
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var verifiedDuplicates by remember(duplicateGroups) {
        mutableStateOf<Map<String, List<List<Long>>>>(emptyMap())
    }
    var verificationErrors by remember(duplicateGroups) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var verifyingGroupKey by remember(duplicateGroups) { mutableStateOf<String?>(null) }
    val visibleSongs = when (selectedSection) {
        "Favorites" -> searchedSongs.filter { it.id in favoriteSongIds }.sortedBy { it.title.lowercase() }
        "Recently Played" -> recentlyPlayedSongIds.mapNotNull(songsById::get).filter(::matchesSearch)
        "Recently Added" -> searchedSongs.sortedByDescending(Song::dateAdded)
        "Most Played" -> mostPlayedSongIds.mapNotNull(songsById::get).filter(::matchesSearch)
        "Potential duplicates" -> duplicateGroups.flatten()
        else -> searchedSongs
    }
    val sortedSongs = when (sortBy) {
        "Artist" -> visibleSongs.sortedWith(compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }.thenBy { it.title.lowercase() })
        "Album" -> visibleSongs.sortedWith(compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.album }.thenBy { it.title.lowercase() })
        "Date added" -> visibleSongs.sortedByDescending(Song::dateAdded)
        else -> visibleSongs.sortedWith(compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (!simplifiedPresentation) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(" · ${songs.size} tracks", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = if (hasAudioPermission) onRefresh else onRequestAudioPermission) {
                    if (loading) Text("…") else Icon(Icons.Filled.Refresh, "Rescan library")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                Button(onClick = onPlayAll, enabled = songs.isNotEmpty()) { Icon(Icons.Filled.PlayArrow, null); Text("Play all") }
                OutlinedButton(onClick = onCycleShuffleMode, enabled = songs.isNotEmpty()) { Icon(Icons.Filled.Shuffle, null); Text("Shuffle") }
            }
            metadataEnrichmentStatus?.let { status ->
                Text(
                    status,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            placeholder = { Text("Search songs, artists, albums") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        if (simplifiedPresentation) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Box {
                    OutlinedButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, "Sort library")
                        Text(sortBy)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        listOf("Name", "Artist", "Album", "Date added").forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    sortBy = option
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }
        if (!simplifiedPresentation) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
            ) {
                listOf(
                    "Songs",
                    "Albums",
                    "Artists",
                    "Genres",
                    "Favorites",
                    "Recently Played",
                    "Recently Added",
                    "Most Played",
                    "Potential duplicates",
                ).forEach { section ->
                    FilterChip(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        label = { Text(section) },
                    )
                }
            }
        }
        if (songs.isEmpty()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No songs yet", style = MaterialTheme.typography.titleLarge)
                Text("Allow audio access to scan music stored on your device.")
                if (!hasAudioPermission) {
                    Button(onClick = onRequestAudioPermission, modifier = Modifier.padding(top = 12.dp)) {
                        Text("Allow music access")
                    }
                }
            }
        } else if (sortedSongs.isEmpty()) {
            Text(
                if (searchQuery.isBlank()) "No songs in $selectedSection yet."
                else "No songs match your search.",
            )
        } else if (selectedSection == "Potential duplicates") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(duplicateGroups, key = { group -> group.joinToString(":") { it.id.toString() } }) { group ->
                    val groupKey = group.joinToString(":") { it.id.toString() }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "Possible duplicate · ${group.size} files",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            group.forEach { song ->
                                SongRow(
                                    song = song,
                                    isFavorite = song.id in favoriteSongIds,
                                    isCurrent = song.id == currentSongId,
                                    isPlaying = isPlaying,
                                    isBuffering = isBuffering,
                                    onTogglePlayback = onPlayPause,
                                    artworkRevision = artworkRevision,
                                    onToggleFavorite = { onToggleFavorite(song.id) },
                                    onAddToQueue = { onQueueSong(song, false) },
                                    onPlayNext = { onQueueSong(song, true) },
                                    onEditMetadata = {
                                        editingSong = song
                                        onDismissMusicBrainzMatch()
                                    },
                                    onFindMetadata = {
                                        editingSong = song
                                        onDismissMusicBrainzMatch()
                                        onSearchMusicBrainz(song)
                                    },
                                    onClick = { onPlaySong(song) },
                                )
                            }
                            OutlinedButton(
                                enabled = verifyingGroupKey == null,
                                onClick = {
                                    verifyingGroupKey = groupKey
                                    verificationErrors = verificationErrors - groupKey
                                    coroutineScope.launch {
                                        try {
                                            val hashes = withContext(Dispatchers.IO) {
                                                group.associate { song ->
                                                    val stream = context.contentResolver.openInputStream(song.uri)
                                                        ?: error("Unable to read ${song.displayName.ifBlank { song.title }}.")
                                                    song.id to stream.use(DuplicateContentVerifier::sha256)
                                                }
                                            }
                                            verifiedDuplicates =
                                                verifiedDuplicates + (groupKey to DuplicateContentVerifier.exactGroups(hashes))
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (error: Exception) {
                                            verificationErrors =
                                                verificationErrors + (groupKey to (error.message ?: "File contents could not be read."))
                                        } finally {
                                            verifyingGroupKey = null
                                        }
                                    }
                                },
                            ) {
                                Text(if (verifyingGroupKey == groupKey) "Checking file contents…" else "Verify exact copies")
                            }
                            verificationErrors[groupKey]?.let { message ->
                                Text("Verification failed: $message", color = MaterialTheme.colorScheme.error)
                            }
                            verifiedDuplicates[groupKey]?.let { exactGroups ->
                                if (exactGroups.isEmpty()) {
                                    Text("No byte-identical copies found.")
                                } else {
                                    exactGroups.forEach { exactGroup ->
                                        Text(
                                            "Identical files: " + exactGroup.joinToString(" · ") { songId ->
                                                val song = songsById[songId]
                                                song?.displayName?.takeIf(String::isNotBlank)
                                                    ?: song?.title
                                                    ?: "Song $songId"
                                            },
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedSection == "Albums") {
            val albums = sortedSongs.groupBy { it.album to it.artist }.toList().sortedBy { it.first.first.lowercase() }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(albums, key = { (album, artist) -> "$album-$artist" }) { (identity, albumSongs) ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onPlaySongs(albumSongs.sortedBy { it.title.lowercase() }) }
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        AlbumArtwork(
                            albumSongs.firstOrNull()?.albumId,
                            identity.first,
                            Modifier.fillMaxWidth().aspectRatio(1f).shadow(14.dp, RoundedCornerShape(20.dp), clip = false),
                            artworkRevision,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(identity.first, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${identity.second} · ${albumSongs.size} tracks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else if (selectedSection == "Artists") {
            val artists = sortedSongs.groupBy(Song::artist).toList().sortedBy { it.first.lowercase() }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(artists, key = { it.first }) { (artist, artistSongs) ->
                    Card(
                        onClick = { onPlaySongs(artistSongs.sortedBy { it.title.lowercase() }) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AlbumArtwork(artistSongs.firstOrNull()?.albumId, artist, Modifier.size(58.dp), artworkRevision)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(artist, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("${artistSongs.size} tracks", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("▶", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        } else if (selectedSection == "Genres") {
            val genres = sortedSongs
                .filter { !it.genre.isNullOrBlank() }
                .groupBy { it.genre!!.trim() }
                .toList()
                .sortedBy { it.first.lowercase() }
            if (genres.isEmpty()) {
                Text("No genre information is available for these songs.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genres, key = { it.first }) { (genre, genreSongs) ->
                        Card(
                            onClick = {
                                onPlaySongs(genreSongs.sortedBy { it.title.lowercase() })
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("◉", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(genre, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${genreSongs.size} songs",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(sortedSongs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isFavorite = song.id in favoriteSongIds,
                        isCurrent = song.id == currentSongId,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        onTogglePlayback = onPlayPause,
                        artworkRevision = artworkRevision,
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onAddToQueue = { onQueueSong(song, false) },
                        onPlayNext = { onQueueSong(song, true) },
                        onEditMetadata = if (simplifiedPresentation) null else ({
                            editingSong = song
                            onDismissMusicBrainzMatch()
                        }),
                        onFindMetadata = if (simplifiedPresentation) null else ({
                            editingSong = song
                            onDismissMusicBrainzMatch()
                            onSearchMusicBrainz(song)
                        }),
                        onClick = { onPlaySong(song) },
                    )
                }
            }
        }
    }

    val songToEdit = editingSong
    if (songToEdit != null) {
        var title by remember(songToEdit.id) { mutableStateOf(songToEdit.title) }
        var artist by remember(songToEdit.id) { mutableStateOf(songToEdit.artist) }
        var album by remember(songToEdit.id) { mutableStateOf(songToEdit.album) }
        var year by remember(songToEdit.id) { mutableStateOf(songToEdit.year?.toString().orEmpty()) }
        var trackNumber by remember(songToEdit.id) {
            mutableStateOf(songToEdit.trackNumber?.toString().orEmpty())
        }
        val editorScrollState = rememberScrollState()
        val parsedYear = year.toIntOrNull()
        val parsedTrackNumber = trackNumber.toIntOrNull()
        val validYear = year.isBlank() || parsedYear != null && parsedYear > 0
        val validTrackNumber = trackNumber.isBlank() || parsedTrackNumber != null && parsedTrackNumber > 0
        AlertDialog(
            onDismissRequest = { editingSong = null },
            title = { Text("Edit song details") },
            text = {
                Column(
                    Modifier.heightIn(max = 520.dp).verticalScroll(editorScrollState),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Save details in SonicFlow, or export an edited MP3 copy. The original audio file is not changed.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (songToEdit.displayName.endsWith(".mp3", ignoreCase = true)) {
                        OutlinedButton(
                            onClick = {
                                onExportMp3Copy(
                                    songToEdit,
                                    Id3TagMetadata(title, artist, album, parsedYear, parsedTrackNumber),
                                )
                                editingSong = null
                            },
                            enabled = title.isNotBlank() && validYear && validTrackNumber,
                        ) {
                            Text("Export edited MP3 copy")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onChooseAlbumArtwork(songToEdit.albumId)
                            editingSong = null
                        },
                    ) {
                        Text("Choose album artwork")
                    }
                    OutlinedButton(
                        onClick = { onSearchMusicBrainz(songToEdit) },
                        enabled = musicBrainzLookupSongId != songToEdit.id,
                    ) {
                        Text(if (musicBrainzLookupSongId == songToEdit.id) "Searching MusicBrainz…" else "Find online metadata")
                    }
                    Text(
                        "Searches MusicBrainz using a cleaned track title and the available artist tag. Review the match before saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    musicBrainzMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    musicBrainzMatch?.takeIf { it.first == songToEdit.id }?.second?.let { match ->
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("MusicBrainz match · ${match.score}%")
                                Text("${match.title} — ${match.artist}")
                                match.album?.let { Text(it) }
                                match.releaseDate?.let { Text("Release date: $it") }
                                Text("MusicBrainz recording ${match.recordingMbid}")
                                match.releaseMbid?.let { Text("Release ID $it") }
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        onApplyMusicBrainzMatch(songToEdit.id, match)
                                        editingSong = null
                                    },
                                ) { Text("Use this match") }
                                androidx.compose.material3.TextButton(onClick = onDismissMusicBrainzMatch) {
                                    Text("Discard match")
                                }
                            }
                        }
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true)
                    OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true)
                    OutlinedTextField(year, { year = it }, label = { Text("Year") }, singleLine = true)
                    OutlinedTextField(
                        trackNumber,
                        { trackNumber = it },
                        label = { Text("Track number") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onUpdateSongMetadata(
                            songToEdit.id,
                            title,
                            artist,
                            album,
                            parsedYear,
                            parsedTrackNumber,
                        )
                        editingSong = null
                    },
                    enabled = title.isNotBlank() && validYear && validTrackNumber,
                ) { Text("Save") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { editingSong = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun SongRow(
    song: Song,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onAddToQueue: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onEditMetadata: (() -> Unit)? = null,
    onFindMetadata: (() -> Unit)? = null,
    artworkRevision: Int = 0,
    showFavorite: Boolean = true,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onTogglePlayback: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    var showActions by remember(song.id) { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(22.dp)
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val titleColor = if (isCurrent) onPrimary else MaterialTheme.colorScheme.onSurface
    val subColor = if (isCurrent) onPrimary.copy(alpha = .78f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(rowShape)
            .then(
                if (isCurrent) Modifier.background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = .80f),
                        ),
                    ),
                ) else Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = .40f))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            AlbumArtwork(song.albumId, song.title, Modifier.size(56.dp), artworkRevision)
            if (isCurrent) {
                Box(
                    Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(Color.Black.copy(alpha = .40f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuffering) androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                    else if (isPlaying) EqualizerBars(Color.White)
                    else Icon(Icons.Filled.PlayArrow, "Playing", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                song.title,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2_000),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Text(
                "${song.artist} · ${song.album}",
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium,
                color = subColor,
            )
        }
        Text(
            song.durationLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = subColor,
        )
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            if (isCurrent && onTogglePlayback != null) {
                IconButton(modifier = Modifier.size(40.dp), onClick = { onTogglePlayback.invoke() }) {
                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "Pause ${song.title}" else "Play ${song.title}", modifier = Modifier.size(24.dp), tint = onPrimary)
                }
            }
            if (onAddToQueue != null || onPlayNext != null || onEditMetadata != null || onFindMetadata != null) {
                Box {
                    IconButton(modifier = Modifier.size(38.dp), onClick = { showActions = true }) { Icon(Icons.Filled.MoreVert, "Song actions", modifier = Modifier.size(20.dp), tint = subColor) }
                    DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                        if (showFavorite) {
                            DropdownMenuItem(text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") }, onClick = { showActions = false; onToggleFavorite() })
                        }
                        onPlayNext?.let { action -> DropdownMenuItem(text = { Text("Play next") }, onClick = { showActions = false; action() }) }
                        onAddToQueue?.let { action -> DropdownMenuItem(text = { Text("Add to queue") }, onClick = { showActions = false; action() }) }
                        onFindMetadata?.let { action -> DropdownMenuItem(text = { Text("Find online metadata") }, onClick = { showActions = false; action() }) }
                        onEditMetadata?.let { action -> DropdownMenuItem(text = { Text("Edit details") }, onClick = { showActions = false; action() }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualizerBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    Row(modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(4) { index ->
            val fraction by transition.animateFloat(
                initialValue = 0.28f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(durationMillis = 380 + index * 110, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "bar$index",
            )
            Box(Modifier.width(3.5.dp).fillMaxHeight(fraction).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}
