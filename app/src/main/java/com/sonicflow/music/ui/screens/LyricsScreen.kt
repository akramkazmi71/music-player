package com.sonicflow.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.sonicflow.music.data.remote.RemoteLyrics
import com.sonicflow.music.data.local.database.LYRICS_SYNC_OFFSET_LIMIT_MS
import com.sonicflow.music.domain.lyrics.LrcLyricsParser
import com.sonicflow.music.ui.components.AlbumArtwork

@Composable
fun LyricsScreen(
    title: String,
    artist: String,
    albumId: Long? = null,
    artworkRevision: Int = 0,
    songId: Long?,
    currentPositionMs: Long,
    lyricsText: String,
    lyricsSource: String,
    syncOffsetMs: Long,
    operationMessage: String?,
    canImport: Boolean,
    isLookingUp: Boolean,
    isReadingEmbedded: Boolean,
    remoteLookup: RemoteLyrics?,
    embeddedLyricsPreview: String?,
    onFindOnline: () -> Unit,
    onImportLyrics: () -> Unit,
    onReadEmbedded: () -> Unit,
    onSaveLyrics: (Long, String, String) -> Unit,
    onSetSyncOffset: (Long, Long) -> Unit,
    onAcceptRemote: (Long, RemoteLyrics) -> Unit,
    onDismissRemote: () -> Unit,
    onAcceptEmbedded: () -> Unit,
    onDismissEmbedded: () -> Unit,
    onBack: () -> Unit,
) {
    val lines = remember(lyricsText) { LrcLyricsParser.parse(lyricsText) }
    val activeLineIndex = LrcLyricsParser.activeLineIndex(lines, currentPositionMs, syncOffsetMs)
    val listState = rememberLazyListState()
    var editing by remember(songId) { mutableStateOf(false) }
    var draft by remember(songId, lyricsText) { mutableStateOf(lyricsText) }
    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0) listState.animateScrollToItem(activeLineIndex)
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            AlbumArtwork(albumId, title.ifBlank { "Lyrics" }, Modifier.size(46.dp), artworkRevision)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("LYRICS  /  NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(title.ifBlank { "Lyrics" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = false,
                onClick = onFindOnline,
                enabled = canImport && !isLookingUp && !isReadingEmbedded,
                label = { Text(if (isLookingUp) "Searching…" else "Find online") },
            )
            FilterChip(selected = false, onClick = onImportLyrics, enabled = canImport, label = { Text("Import .LRC") })
            FilterChip(
                selected = false,
                onClick = onReadEmbedded,
                enabled = canImport && !isReadingEmbedded && !isLookingUp,
                label = { Text(if (isReadingEmbedded) "Reading…" else "Read file lyrics") },
            )
            if (lyricsText.isNotBlank()) FilterChip(selected = editing, onClick = { editing = true }, label = { Text("Edit") })
        }
        if (lyricsText.isNotBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Source · $lyricsSource", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("FOLLOW ALONG", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        operationMessage?.let { Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        if (songId != null && lines.any { it.timestampMs != null }) {
            Text(
                "Lyrics timing: ${"%.1f".format(syncOffsetMs / 1_000f)}s (positive delays the lines)",
                style = MaterialTheme.typography.labelMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSetSyncOffset(
                            songId,
                            (syncOffsetMs - 500L).coerceAtLeast(-LYRICS_SYNC_OFFSET_LIMIT_MS),
                        )
                    },
                    enabled = syncOffsetMs > -LYRICS_SYNC_OFFSET_LIMIT_MS,
                ) { Text("-0.5s") }
                OutlinedButton(
                    onClick = {
                        onSetSyncOffset(
                            songId,
                            (syncOffsetMs + 500L).coerceAtMost(LYRICS_SYNC_OFFSET_LIMIT_MS),
                        )
                    },
                    enabled = syncOffsetMs < LYRICS_SYNC_OFFSET_LIMIT_MS,
                ) { Text("+0.5s") }
                TextButton(
                    onClick = { onSetSyncOffset(songId, 0L) },
                    enabled = syncOffsetMs != 0L,
                ) { Text("Reset") }
            }
        }
        if (!canImport) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Choose a song to see its words", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Open the player and let the lyrics follow along.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (lyricsText.isBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("No lyrics saved yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Find timed lyrics, import an LRC file, or read lyrics embedded in this track.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (lines.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text("These lyrics have no readable lines. Edit the saved text or import another file.", Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(lines) { index, line ->
                    Text(
                        text = line.text,
                        style = if (index == activeLineIndex) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        fontWeight = if (index == activeLineIndex) FontWeight.Bold else FontWeight.Medium,
                        color = if (index == activeLineIndex) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .68f)
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    )
                }
            }
            if (editing && songId != null) {
                AlertDialog(
                    onDismissRequest = { editing = false },
                    title = { Text("Edit lyrics") },
                    text = {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 6,
                            maxLines = 12,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                onSaveLyrics(songId, draft, "Edited locally")
                                editing = false
                            },
                            enabled = draft.isNotBlank(),
                        ) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { editing = false }) { Text("Cancel") }
                    },
                )
            }
        }
    }
    if (remoteLookup != null && songId != null) {
        AlertDialog(
            onDismissRequest = onDismissRemote,
            title = { Text("Review LRCLIB lyrics") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (lyricsText.isBlank()) {
                            "Found ${if (remoteLookup.isSynced) "timed" else "plain"} lyrics. Review before saving."
                        } else {
                            "Applying these ${if (remoteLookup.isSynced) "timed" else "plain"} lyrics will replace the current saved lyrics."
                        },
                    )
                    Text(
                        remoteLookup.text.take(1_200),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("Lyrics provided by LRCLIB (record ${remoteLookup.recordId}).")
                }
            },
            confirmButton = {
                TextButton(onClick = { onAcceptRemote(songId, remoteLookup) }) {
                    Text(if (lyricsText.isBlank()) "Save lyrics" else "Replace lyrics")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRemote) { Text("Not now") }
            },
        )
    }
    if (embeddedLyricsPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissEmbedded,
            title = { Text("Review embedded lyrics") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (lyricsText.isBlank()) {
                            "Found lyrics in this file's ID3 metadata. Review before saving."
                        } else {
                            "Applying these embedded lyrics will replace the current saved lyrics."
                        },
                    )
                    Text(embeddedLyricsPreview.take(1_200), style = MaterialTheme.typography.bodySmall)
                    Text("Embedded ID3 metadata", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = onAcceptEmbedded) {
                    Text(if (lyricsText.isBlank()) "Save lyrics" else "Replace lyrics")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissEmbedded) { Text("Not now") }
            },
        )
    }
}
