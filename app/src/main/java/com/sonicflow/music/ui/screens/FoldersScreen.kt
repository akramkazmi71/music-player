package com.sonicflow.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.data.local.database.FolderPreferenceEntity

@Composable
fun FoldersScreen(
    songs: List<Song>,
    folderPreferences: Map<String, FolderPreferenceEntity>,
    onUpdateFolderPreference: (String, Boolean?, Boolean?, Boolean?) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    onPlaySong: (Song) -> Unit,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onPlayPause: () -> Unit = {},
    simplifiedPresentation: Boolean = false,
) {
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var showFolderOptions by remember { mutableStateOf(false) }
    var includeBookmarkedOnly by remember { mutableStateOf(false) }
    val folders = songs.map(Song::folderPath).filter(String::isNotBlank).distinct()
        .sortedWith(
            compareByDescending<String> { folderPreferences[it]?.isBookmarked == true }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it },
        )
    val visibleFolders = folders.filter { folder ->
        (!includeBookmarkedOnly || folderPreferences[folder]?.isBookmarked == true) &&
            folders.none { parent ->
                parent != folder && folder.startsWith("$parent/") && folderPreferences[parent]?.isExcluded == true
            }
    }
    val selectedPreference = selectedFolder?.let { folderPreferences[it] ?: FolderPreferenceEntity(it) }
    val selectedSongs = selectedFolder?.let { folder ->
        if (selectedPreference?.isExcluded == true) emptyList() else
        songs.filter { song ->
            song.folderPath == folder ||
                (selectedPreference?.includeSubfolders == true && song.folderPath.startsWith("$folder/"))
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }.orEmpty()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (selectedFolder == null) {
            if (!simplifiedPresentation) {
                Text(
                    "Folders",
                    Modifier.padding(top = 4.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${visibleFolders.size} locations", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!simplifiedPresentation) {
                    FilterChip(selected = includeBookmarkedOnly, onClick = { includeBookmarkedOnly = !includeBookmarkedOnly }, label = { Text(if (includeBookmarkedOnly) "★ Saved only" else "☆ Saved") })
                }
            }
            if (folders.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No folders to show", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Folder information is unavailable. Rescan your library or check audio access.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (includeBookmarkedOnly && visibleFolders.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text("Nothing saved yet. Bookmark a folder to keep it close.", Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(if (simplifiedPresentation) 0.dp else 10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp),
                ) {
                    items(visibleFolders, key = { it }) { folder ->
                        Card(
                            onClick = { selectedFolder = folder },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (simplifiedPresentation) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
                            ),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primary.copy(alpha = .13f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.FolderOpen, "Folder", tint = MaterialTheme.colorScheme.primary)
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(folder.substringAfterLast('/'), maxLines = 1, fontWeight = FontWeight.SemiBold)
                                    Text("${folder.trimEnd('/')} · ${songs.count { it.folderPath == folder }} tracks", maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!simplifiedPresentation) {
                                    IconButton(
                                        onClick = {
                                            onUpdateFolderPreference(folder, null, folderPreferences[folder]?.isBookmarked != true, null)
                                        },
                                    ) { Icon(if (folderPreferences[folder]?.isBookmarked == true) Icons.Filled.Star else Icons.Filled.StarBorder, if (folderPreferences[folder]?.isBookmarked == true) "Remove bookmark" else "Bookmark", tint = MaterialTheme.colorScheme.primary) }
                                    IconButton(
                                        onClick = {
                                            onUpdateFolderPreference(folder, null, null, folderPreferences[folder]?.isExcluded != true)
                                        },
                                    ) { Icon(Icons.Filled.Block, if (folderPreferences[folder]?.isExcluded == true) "Include folder" else "Exclude folder", tint = if (folderPreferences[folder]?.isExcluded == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedFolder = null }) { Text("‹ Folders") }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(selectedFolder.orEmpty().substringAfterLast('/'), maxLines = 1, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${selectedSongs.size} tracks · ${selectedFolder.orEmpty()}", maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { onPlaySongs(selectedSongs) }, enabled = selectedSongs.isNotEmpty()) {
                    Icon(Icons.Filled.PlayArrow, null); Text(if (simplifiedPresentation) "Play all" else "Play folder")
                }
                OutlinedButton(onClick = { showCreatePlaylist = true }, enabled = selectedSongs.isNotEmpty()) { Text("＋ Mix") }
                if (!simplifiedPresentation) {
                    IconButton(onClick = { showFolderOptions = true }) { Icon(Icons.Filled.Tune, "Folder options") }
                }
                if (!simplifiedPresentation && selectedPreference?.isExcluded == true) {
                    Text("Excluded", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp),
            ) {
                items(selectedSongs, key = Song::id) { song ->
                    SongRow(
                        song = song,
                        showFavorite = false,
                        isCurrent = song.id == currentSongId,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        onTogglePlayback = onPlayPause,
                        onClick = { onPlaySong(song) },
                    )
                }
            }

            if (showFolderOptions) {
                AlertDialog(
                    onDismissRequest = { showFolderOptions = false },
                    title = { Text("Folder options") },
                    text = {
                        Column {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text("Save folder", fontWeight = FontWeight.SemiBold)
                                    Text("Keep it near the top of Folders", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = selectedPreference?.isBookmarked == true, onCheckedChange = { onUpdateFolderPreference(selectedFolder.orEmpty(), null, it, null) })
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text("Include subfolders", fontWeight = FontWeight.SemiBold)
                                    Text("Add nested tracks to playback", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = selectedPreference?.includeSubfolders == true, onCheckedChange = { onUpdateFolderPreference(selectedFolder.orEmpty(), it, null, null) }, enabled = selectedPreference?.isExcluded != true)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text("Exclude from library", fontWeight = FontWeight.SemiBold)
                                    Text("Hide this folder and its descendants", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = selectedPreference?.isExcluded == true, onCheckedChange = { onUpdateFolderPreference(selectedFolder.orEmpty(), null, null, it) })
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showFolderOptions = false }) { Text("Done") } },
                )
            }

            if (showCreatePlaylist) {
                var name by remember(selectedFolder) { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showCreatePlaylist = false },
                    title = { Text("Create folder playlist") },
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
                                onCreatePlaylist(name, selectedSongs.map(Song::id))
                                showCreatePlaylist = false
                            },
                            enabled = name.isNotBlank() && selectedSongs.isNotEmpty(),
                        ) { Text("Create") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
                    },
                )
            }
        }
    }
}
