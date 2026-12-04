package com.sonicflow.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import com.sonicflow.music.domain.shuffle.RepeatMode
import com.sonicflow.music.domain.shuffle.ShuffleMode
import com.sonicflow.music.ui.components.AlbumArtwork
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.ui.text.style.TextAlign

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun NowPlayingScreen(
    title: String,
    artist: String,
    albumId: Long?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenQueue: () -> Unit,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    repeatMode: RepeatMode,
    onCycleRepeatMode: () -> Unit,
    onCycleShuffleMode: () -> Unit,
    shuffleMode: ShuffleMode,
    shuffleProgress: String,
    currentPositionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    playbackSpeed: Float,
    onPlaybackSpeedChange: (Float) -> Unit,
    playbackPitch: Float,
    onPlaybackPitchChange: (Float) -> Unit,
    onPlaybackParametersChangeFinished: () -> Unit,
    sleepTimerMinutes: Int?,
    onSetSleepTimerMinutes: (Int?) -> Unit,
    onOpenLyrics: () -> Unit,
    onBack: () -> Unit,
    artworkRevision: Int,
) {
    val audioManager = LocalContext.current.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val maxVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember(audioManager) { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var showMoreControls by remember { mutableStateOf(false) }
    val playButtonScale by animateFloatAsState(if (isPlaying) 1f else .94f, spring(dampingRatio = .48f, stiffness = 420f), label = "play button pulse")
    val artworkTones = remember(albumId, title) {
        listOf(Color(0xFFB85478), Color(0xFF328E9C), Color(0xFFB77A38), Color(0xFF718E56), Color(0xFF7B62B5), Color(0xFF4B79B9))
    }
    val tintIndex = Math.floorMod((albumId ?: title.hashCode().toLong()).toInt(), artworkTones.size)
    val backdropTint by animateColorAsState(artworkTones[tintIndex], tween(650, easing = FastOutSlowInEasing), label = "track atmosphere")
    val artMotion = rememberInfiniteTransition(label = "artwork breathing")
    val artworkScale by artMotion.animateFloat(
        initialValue = 1f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), AnimationRepeatMode.Reverse),
        label = "artwork breathing scale",
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(backdropTint.copy(alpha = .26f), MaterialTheme.colorScheme.background.copy(alpha = .98f), MaterialTheme.colorScheme.background)))) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOW PLAYING", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("From your library", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                IconButton(onClick = onOpenQueue) { Icon(Icons.AutoMirrored.Filled.QueueMusic, "Open queue", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = onOpenLyrics) { Icon(Icons.Filled.MusicNote, "Open lyrics", tint = MaterialTheme.colorScheme.primary) }
                IconButton(onClick = { showMoreControls = true }) { Icon(Icons.Filled.Tune, "Playback tools", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }

        Box(
            Modifier.fillMaxWidth().height(294.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(286.dp)) {
                drawCircle(Brush.radialGradient(listOf(backdropTint.copy(alpha = .28f), backdropTint.copy(alpha = .04f), Color.Transparent)), radius = size.minDimension * .5f)
                drawCircle(backdropTint.copy(alpha = .14f), radius = size.minDimension * .49f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
            }
            AnimatedContent(
                targetState = albumId to title,
                transitionSpec = { (fadeIn(tween(420)) + scaleIn(initialScale = .92f, animationSpec = tween(500))) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 1.04f, animationSpec = tween(220))) },
                label = "album art transition",
            ) { (trackAlbumId, trackTitle) ->
                AlbumArtwork(
                    trackAlbumId,
                    trackTitle,
                    Modifier.size(256.dp).graphicsLayer {
                        val breathing = if (isPlaying) artworkScale else 1f
                        scaleX = breathing
                        scaleY = breathing
                    }.shadow(26.dp, RoundedCornerShape(28.dp)),
                    artworkRevision,
                )
            }
        }

        Box(Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = title to artist,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 46.dp),
                transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .97f)) togetherWith fadeOut(tween(150)) },
                label = "track metadata transition",
            ) { (trackTitle, trackArtist) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trackTitle.ifBlank { "Nothing playing" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
                    Text(trackArtist.ifBlank { "Choose a song from your library" }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (isFavorite) "Remove from favorites" else "Add to favorites", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val maximum = durationMs.coerceAtLeast(1L).toFloat()
            Slider(
                value = currentPositionMs.toFloat().coerceIn(0f, maximum),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..maximum,
                enabled = durationMs > 0,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(currentPositionMs.asTime(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(durationMs.asTime(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onCycleShuffleMode, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Shuffle,
                    "Shuffle ${shuffleMode.name.lowercase().replaceFirstChar(Char::uppercase)}",
                    tint = if (shuffleMode == ShuffleMode.SEQUENTIAL) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.SkipPrevious, "Previous track", modifier = Modifier.size(30.dp)) }
            Button(onClick = onPlayPause, modifier = Modifier.size(70.dp).graphicsLayer { scaleX = playButtonScale; scaleY = playButtonScale }, shape = MaterialTheme.shapes.extraLarge) {
                if (isBuffering) CircularProgressIndicator(
                    Modifier.size(26.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                else AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = { (scaleIn(spring(dampingRatio = .55f)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                    label = "play pause icon",
                ) { playing -> Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", modifier = Modifier.size(34.dp)) }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.SkipNext, "Next track", modifier = Modifier.size(30.dp)) }
            IconButton(onClick = onCycleRepeatMode, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Repeat ${repeatMode.name.lowercase().replaceFirstChar(Char::uppercase)}",
                    tint = if (repeatMode == RepeatMode.OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            shuffleProgress,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
    }

    if (showMoreControls) ModalBottomSheet(onDismissRequest = { showMoreControls = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Playback controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("LISTENING TOOLS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.VolumeDown, "Lower volume", tint = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = volume.coerceIn(0f, maxVolume.toFloat()),
                        onValueChange = {
                            volume = it
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0)
                        },
                        valueRange = 0f..maxVolume.toFloat(),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, "Raise volume", tint = MaterialTheme.colorScheme.primary)
                }
                Text("Speed · ${"%.2f".format(playbackSpeed)}×", style = MaterialTheme.typography.labelLarge)
                Slider(value = playbackSpeed, onValueChange = onPlaybackSpeedChange, onValueChangeFinished = onPlaybackParametersChangeFinished, valueRange = .5f..2f, steps = 5)
                Text("Pitch · ${"%.2f".format(playbackPitch)}×", style = MaterialTheme.typography.labelLarge)
                Slider(value = playbackPitch, onValueChange = onPlaybackPitchChange, onValueChangeFinished = onPlaybackParametersChangeFinished, valueRange = .5f..2f, steps = 5)
                Spacer(Modifier.height(2.dp))
                Text(sleepTimerMinutes?.let { "Sleep timer · ${it} minutes" } ?: "Sleep timer · Off", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { minutes ->
                        OutlinedButton(onClick = { onSetSleepTimerMinutes(minutes) }, modifier = Modifier.weight(1f)) { Text("${minutes}m", maxLines = 1) }
                    }
                }
                if (sleepTimerMinutes != null) OutlinedButton(onClick = { onSetSleepTimerMinutes(null) }, modifier = Modifier.fillMaxWidth()) { Text("Turn timer off") }
            }
        }
    }
    }
}

private fun Long.asTime(): String {
    val seconds = coerceAtLeast(0) / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
