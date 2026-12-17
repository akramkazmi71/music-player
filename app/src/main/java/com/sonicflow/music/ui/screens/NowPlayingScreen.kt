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
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Surface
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
    val artAccent = com.sonicflow.music.ui.components.rememberArtworkAccent(albumId, title, artworkRevision)
    val backdropTint by animateColorAsState(artAccent, tween(650, easing = FastOutSlowInEasing), label = "track atmosphere")
    val artMotion = rememberInfiniteTransition(label = "artwork breathing")
    val artworkScale by artMotion.animateFloat(
        initialValue = 1f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), AnimationRepeatMode.Reverse),
        label = "artwork breathing scale",
    )
    val artBitmap = com.sonicflow.music.ui.components.rememberArtworkBitmap(albumId, artworkRevision)
    Box(Modifier.fillMaxSize()) {
        // Immersive background: the cover art, blurred and bled to the screen edges.
        if (artBitmap != null) {
            Image(
                bitmap = artBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(64.dp),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = .28f),
                            backdropTint.copy(alpha = .26f),
                            MaterialTheme.colorScheme.background.copy(alpha = .84f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(backdropTint.copy(alpha = .46f), backdropTint.copy(alpha = .12f), MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))))
        }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Back", modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.weight(1f))
            Text("NOW PLAYING", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showMoreControls = true }) { Icon(Icons.Filled.Tune, "Playback tools") }
        }

        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = albumId to title,
                transitionSpec = { (fadeIn(tween(420)) + scaleIn(initialScale = .92f, animationSpec = tween(500))) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 1.04f, animationSpec = tween(220))) },
                label = "album art transition",
            ) { (trackAlbumId, trackTitle) ->
                AlbumArtwork(
                    trackAlbumId,
                    trackTitle,
                    Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
                        val breathing = if (isPlaying) artworkScale else 1f
                        scaleX = breathing
                        scaleY = breathing
                    }.shadow(36.dp, RoundedCornerShape(30.dp)),
                    artworkRevision,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = title to artist,
                modifier = Modifier.weight(1f),
                transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .97f)) togetherWith fadeOut(tween(150)) },
                label = "track metadata transition",
            ) { (trackTitle, trackArtist) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        trackTitle.ifBlank { "Nothing playing" },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2_000),
                    )
                    Text(trackArtist.ifBlank { "Choose a song from your library" }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Spacer(Modifier.size(12.dp))
            Surface(
                onClick = onToggleFavorite,
                shape = CircleShape,
                color = if (isFavorite) MaterialTheme.colorScheme.primary.copy(alpha = .20f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .6f),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Scrubber(currentPositionMs, durationMs, enabled = durationMs > 0, onSeek = onSeek)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(currentPositionMs.asTime(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(durationMs.asTime(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .55f),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onCycleShuffleMode, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Shuffle,
                    "Shuffle ${shuffleMode.name.lowercase().replaceFirstChar(Char::uppercase)}",
                    tint = if (shuffleMode == ShuffleMode.SEQUENTIAL) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.SkipPrevious, "Previous track", modifier = Modifier.size(30.dp)) }
            Button(onClick = onPlayPause, modifier = Modifier.size(74.dp).graphicsLayer { scaleX = playButtonScale; scaleY = playButtonScale }, shape = MaterialTheme.shapes.extraLarge) {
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
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onOpenLyrics, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large) {
                Icon(Icons.Filled.MusicNote, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(7.dp))
                Text("Lyrics")
            }
            OutlinedButton(onClick = onOpenQueue, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(7.dp))
                Text("Queue")
            }
        }
        if (shuffleProgress.isNotBlank()) {
            Text(
                shuffleProgress,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f),
                textAlign = TextAlign.Center,
            )
        }
    }
    }

    if (showMoreControls) ModalBottomSheet(onDismissRequest = { showMoreControls = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Playback controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("LISTENING TOOLS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeDown, "Lower volume", tint = MaterialTheme.colorScheme.primary)
                    SlimSlider(
                        value = volume.coerceIn(0f, maxVolume.toFloat()),
                        valueRange = 0f..maxVolume.toFloat(),
                        onValueChange = {
                            volume = it
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, "Raise volume", tint = MaterialTheme.colorScheme.primary)
                }
                Text("Speed · ${"%.2f".format(playbackSpeed)}×", style = MaterialTheme.typography.labelLarge)
                SlimSlider(value = playbackSpeed, valueRange = .5f..2f, onValueChange = onPlaybackSpeedChange, onValueChangeFinished = onPlaybackParametersChangeFinished)
                Text("Pitch · ${"%.2f".format(playbackPitch)}×", style = MaterialTheme.typography.labelLarge)
                SlimSlider(value = playbackPitch, valueRange = .5f..2f, onValueChange = onPlaybackPitchChange, onValueChangeFinished = onPlaybackParametersChangeFinished)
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

/** Slim, premium seek bar: thin rounded track + small round thumb, tap or drag to seek. */
@Composable
private fun Scrubber(position: Long, duration: Long, enabled: Boolean, onSeek: (Long) -> Unit) {
    val maximum = duration.coerceAtLeast(1L)
    var drag by remember { mutableStateOf<Float?>(null) }
    val fraction = (drag ?: (position.toFloat() / maximum)).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .22f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(22.dp)
            .then(
                if (!enabled) Modifier
                else Modifier
                    .pointerInput(duration) {
                        detectTapGestures { offset -> onSeek(((offset.x / size.width).coerceIn(0f, 1f) * maximum).toLong()) }
                    }
                    .pointerInput(duration) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset -> drag = (offset.x / size.width).coerceIn(0f, 1f) },
                            onHorizontalDrag = { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) },
                            onDragEnd = { drag?.let { onSeek((it * maximum).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        )
                    },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 13.dp
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(inactive))
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape).background(primary))
        Box(Modifier.offset(x = (maxWidth - thumb) * fraction).size(thumb).clip(CircleShape).background(primary))
    }
}

/** Slim value slider matching the scrubber, for the playback-tools sheet. */
@Composable
private fun SlimSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    var drag by remember { mutableStateOf<Float?>(null) }
    val fraction = (((drag ?: value) - valueRange.start) / span).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .22f)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(22.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f * span)
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val f = (offset.x / size.width).coerceIn(0f, 1f)
                        drag = f; onValueChange(valueRange.start + f * span)
                    },
                    onHorizontalDrag = { change, _ ->
                        val f = (change.position.x / size.width).coerceIn(0f, 1f)
                        drag = f; onValueChange(valueRange.start + f * span)
                    },
                    onDragEnd = { drag = null; onValueChangeFinished?.invoke() },
                    onDragCancel = { drag = null },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 13.dp
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(inactive))
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape).background(primary))
        Box(Modifier.offset(x = (maxWidth - thumb) * fraction).size(thumb).clip(CircleShape).background(primary))
    }
}

private fun Long.asTime(): String {
    val seconds = coerceAtLeast(0) / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
