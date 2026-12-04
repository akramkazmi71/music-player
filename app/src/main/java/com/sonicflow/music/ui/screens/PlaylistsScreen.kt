package com.sonicflow.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import com.sonicflow.music.data.local.database.PlaylistSummary
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.ui.components.AlbumArtwork

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    songs: List<Song>,
    playlistSongIds: Map<Long, List<Long>>,
    onCreatePlaylist: (String) -> Unit,
    onAddSong: (Long, Long) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveSong: (Long, Long) -> Unit,
    onMoveSong: (Long, Long, Int) -> Unit,
    onImportPlaylist: () -> Unit,
    onExportPlaylist: (Long) -> Unit,
    operationMessage: String?,
    onPlayPlaylist: (Long) -> Unit,
    artworkRevision: Int = 0,
    simplifiedPresentation: Boolean = false,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var addingToPlaylist by remember { mutableLongStateOf(-1L) }
    var managingPlaylist by remember { mutableLongStateOf(-1L) }
    var renamingPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var menuPlaylistId by remember { mutableLongStateOf(-1L) }
    val songsById = remember(songs) { songs.associateBy(Song::id) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (simplifiedPresentation) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                Button(onClick = { showCreateDialog = true }) { Text("Create playlist") }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Your mixes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${playlists.size} playlists", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { showCreateDialog = true }) { Text("Create") }
                    TextButton(onClick = onImportPlaylist) { Text("Import") }
                }
            }
        }
        operationMessage?.let { message ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.padding(bottom = 10.dp)) {
                Text(message, color = if (message.startsWith("Import failed") || message.startsWith("Export failed")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(13.dp))
            }
        }

        if (playlists.isEmpty() && simplifiedPresentation) {
            Column(
                Modifier.fillMaxSize().padding(bottom = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No playlists yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Button(onClick = { showCreateDialog = true }, modifier = Modifier.padding(top = 10.dp)) {
                    Text("Create playlist")
                }
            }
        } else if (playlists.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A mix for every version of you.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Gather tracks for a mood, a moment, or the long way home.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showCreateDialog = true }) { Text("Create a mix") }
                        OutlinedButton(onClick = onImportPlaylist) { Text("Import M3U") }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(if (simplifiedPresentation) 0.dp else 10.dp)) {
                items(playlists, key = PlaylistSummary::id) { playlist ->
                    val playlistSongIdsForRow = playlistSongIds[playlist.id].orEmpty()
                    val availableSongCount = playlistSongIdsForRow.count(songsById::containsKey)
                    val unavailableSongCount = playlistSongIdsForRow.size - availableSongCount
                    Card(
                        onClick = { managingPlaylist = playlist.id },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (simplifiedPresentation) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val cover = playlistSongIdsForRow.firstNotNullOfOrNull(songsById::get)
                            AlbumArtwork(cover?.albumId, playlist.name, Modifier.size(76.dp), artworkRevision)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(playlist.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    if (simplifiedPresentation) "$availableSongCount tracks" else buildString {
                                        append("$availableSongCount available ")
                                        append(if (availableSongCount == 1) "song" else "songs")
                                        if (unavailableSongCount > 0) append(" · $unavailableSongCount unavailable")
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(onClick = { onPlayPlaylist(playlist.id) }, enabled = availableSongCount > 0, shape = MaterialTheme.shapes.extraLarge) { Icon(Icons.Filled.PlayArrow, "Play ${playlist.name}") }
                            androidx.compose.foundation.layout.Box {
                                IconButton(onClick = { menuPlaylistId = playlist.id }) { Icon(Icons.Filled.MoreVert, "Playlist actions", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                DropdownMenu(expanded = menuPlaylistId == playlist.id, onDismissRequest = { menuPlaylistId = -1L }) {
                                    DropdownMenuItem(text = { Text("Add songs") }, onClick = { addingToPlaylist = playlist.id; menuPlaylistId = -1L })
                                    DropdownMenuItem(text = { Text("Manage tracks") }, onClick = { managingPlaylist = playlist.id; menuPlaylistId = -1L })
                                    DropdownMenuItem(text = { Text("Rename") }, onClick = { renamingPlaylist = playlist; menuPlaylistId = -1L })
                                    DropdownMenuItem(text = { Text("Export M3U") }, onClick = { onExportPlaylist(playlist.id); menuPlaylistId = -1L }, enabled = playlist.songCount > 0)
                                    DropdownMenuItem(text = { Text("Delete playlist") }, onClick = { deletingPlaylist = playlist; menuPlaylistId = -1L })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreatePlaylist(name)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    val managedPlaylist = playlists.firstOrNull { it.id == managingPlaylist }
    if (managedPlaylist != null) {
        val playlistSongIdsForSelection = playlistSongIds[managedPlaylist.id].orEmpty()
        AlertDialog(
            onDismissRequest = { managingPlaylist = -1L },
            title = { Text(managedPlaylist.name) },
            text = {
                if (playlistSongIdsForSelection.isEmpty()) {
                    Text("This playlist has no songs.")
                } else {
                    LazyColumn {
                        items(playlistSongIdsForSelection, key = { it }) { songId ->
                            val song = songsById[songId]
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    if (song == null) {
                                        Text("Unavailable track", maxLines = 1)
                                        Text(
                                            "MediaStore ID $songId",
                                            maxLines = 1,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    } else {
                                        Text(song.title, maxLines = 1)
                                        Text(song.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (song != null) {
                                    val position = playlistSongIdsForSelection.indexOf(songId)
                                    IconButton(
                                        onClick = { onMoveSong(managedPlaylist.id, songId, -1) },
                                        enabled = position > 0,
                                    ) { Text("↑") }
                                    IconButton(
                                        onClick = { onMoveSong(managedPlaylist.id, songId, 1) },
                                        enabled = position < playlistSongIdsForSelection.lastIndex,
                                    ) { Text("↓") }
                                }
                                TextButton(
                                    onClick = { onRemoveSong(managedPlaylist.id, songId) },
                                ) { Text("Remove") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { managingPlaylist = -1L }) { Text("Done") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        addingToPlaylist = managedPlaylist.id
                        managingPlaylist = -1L
                    },
                ) { Text("Add songs") }
            },
        )
    }

    renamingPlaylist?.let { playlist ->
        var name by remember(playlist.id) { mutableStateOf(playlist.name) }
        AlertDialog(
            onDismissRequest = { renamingPlaylist = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenamePlaylist(playlist.id, name)
                        renamingPlaylist = null
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPlaylist = null }) { Text("Cancel") }
            },
        )
    }

    deletingPlaylist?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text("Delete playlist?") },
            text = { Text("“${playlist.name}” and its song list will be deleted. Your music files will not be affected.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlist.id)
                        deletingPlaylist = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) { Text("Cancel") }
            },
        )
    }

    val selectedPlaylist = playlists.firstOrNull { it.id == addingToPlaylist }
    if (selectedPlaylist != null) {
        AlertDialog(
            onDismissRequest = { addingToPlaylist = -1L },
            title = { Text("Add to ${selectedPlaylist.name}") },
            text = {
                if (songs.isEmpty()) {
                    Text("Scan your library before adding songs.")
                } else {
                    LazyColumn {
                        items(songs, key = Song::id) { song ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, maxLines = 1)
                                    Text(song.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(
                                    onClick = { onAddSong(selectedPlaylist.id, song.id) },
                                ) { Text("Add") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addingToPlaylist = -1L }) { Text("Done") }
            },
        )
    }
}
