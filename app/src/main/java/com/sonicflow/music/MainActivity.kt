package com.sonicflow.music

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.common.util.concurrent.ListenableFuture
import com.sonicflow.music.data.backup.LibraryBackupCodec
import com.sonicflow.music.data.local.database.LibraryBackupData
import com.sonicflow.music.data.remote.LrclibLyricsClient
import com.sonicflow.music.data.remote.LyricsRateLimitException
import com.sonicflow.music.data.remote.CoverArtArchiveClient
import com.sonicflow.music.data.remote.TrackTitleNormalizer
import com.sonicflow.music.data.remote.LibraryMetadataEnrichment
import com.sonicflow.music.data.remote.MusicBrainzClient
import com.sonicflow.music.data.remote.MusicBrainzRecording
import com.sonicflow.music.data.remote.RemoteLyrics
import com.sonicflow.music.domain.library.Id3TagMetadata
import com.sonicflow.music.domain.library.Id3TagWriter
import com.sonicflow.music.data.repository.UserLibraryRepository
import com.sonicflow.music.domain.lyrics.EmbeddedId3LyricsParser
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.domain.lyrics.LrcLyricsParser
import com.sonicflow.music.domain.playlist.M3uPlaylistCodec
import com.sonicflow.music.domain.shuffle.RepeatMode
import com.sonicflow.music.domain.shuffle.ShuffleEngine
import com.sonicflow.music.domain.shuffle.ShuffleMode
import com.sonicflow.music.playback.MusicPlaybackService
import com.sonicflow.music.playback.AudioEffectsCommand
import com.sonicflow.music.playback.AudioEffectsSettings
import com.sonicflow.music.playback.PlaybackSessionStore
import com.sonicflow.music.playback.PlaybackPreferences
import com.sonicflow.music.playback.PlaybackParameterSettings
import com.sonicflow.music.playback.SavedPlaybackSession
import com.sonicflow.music.playback.SleepTimerCommand
import com.sonicflow.music.playback.ChannelBalanceCommand
import com.sonicflow.music.ui.library.MusicLibraryViewModel
import com.sonicflow.music.ui.navigation.SonicFlowApp
import com.sonicflow.music.ui.components.clearRemoteAlbumArtwork
import com.sonicflow.music.ui.components.importAlbumArtwork
import com.sonicflow.music.ui.components.storeRemoteAlbumArtwork
import com.sonicflow.music.ui.theme.SonicFlowTheme
import com.sonicflow.music.ui.theme.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
    private val shuffleEngine = ShuffleEngine()
    private var currentLibrarySongs: List<Song> = emptyList()
    private val sessionStore by lazy { PlaybackSessionStore(applicationContext) }
    private val themePreferences by lazy { ThemePreferences(applicationContext) }
    private val playbackPreferences by lazy { PlaybackPreferences(applicationContext) }
    private val lrclibLyricsClient = LrclibLyricsClient()
    private val musicBrainzClient = MusicBrainzClient()
    private val coverArtArchiveClient = CoverArtArchiveClient()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController by mutableStateOf<MediaController?>(null)
    private var startupError by mutableStateOf<String?>(null)
    private var playbackError by mutableStateOf<String?>(null)

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val requestAudioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionResult = granted
        }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private var requestedNotificationsThisRun = false

    private var permissionResult by mutableStateOf<Boolean?>(null)
    private var openNowPlayingRequest by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == "com.sonicflow.music.OPEN_NOW_PLAYING") {
            openNowPlayingRequest += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == "com.sonicflow.music.OPEN_NOW_PLAYING") {
            openNowPlayingRequest += 1
        }
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener(
                {
                    try {
                        mediaController = future.get()
                    } catch (error: Exception) {
                        startupError = "Playback service could not start: ${error.message ?: "unknown error"}"
                    }
                },
                ContextCompat.getMainExecutor(this),
            )
        }

        setContent {
            val libraryViewModel: MusicLibraryViewModel = viewModel()
            val songs by libraryViewModel.songs.collectAsState()
            val allScannedSongs by libraryViewModel.allScannedSongs.collectAsState()
            val folderPreferences by libraryViewModel.folderPreferences.collectAsState()
            val favoriteSongIds by libraryViewModel.favoriteSongIds.collectAsState()
            val recentlyPlayedSongIds by libraryViewModel.recentlyPlayedSongIds.collectAsState()
            val mostPlayedSongIds by libraryViewModel.mostPlayedSongIds.collectAsState()
            val playlists by libraryViewModel.playlists.collectAsState()
            val playlistSongIds by libraryViewModel.playlistSongs.collectAsState()
            val lyricsBySongId by libraryViewModel.songLyrics.collectAsState()
            val listeningStatistics by libraryViewModel.listeningStatistics.collectAsState()
            val themeOptions by themePreferences.options.collectAsState(
                initial = com.sonicflow.music.ui.theme.ThemeOptions(),
            )
            val smartShuffleDays by playbackPreferences.smartShuffleDays.collectAsState(
                initial = PlaybackPreferences.DEFAULT_SMART_SHUFFLE_DAYS,
            )
            val audioEffects by playbackPreferences.audioEffects.collectAsState(
                initial = AudioEffectsSettings(),
            )
            val channelBalance by playbackPreferences.channelBalance.collectAsState(initial = 0f)
            val playbackParameterSettings by playbackPreferences.playbackParameters.collectAsState(
                initial = PlaybackParameterSettings(),
            )
            val loading by libraryViewModel.loading.collectAsState()
            val scanError by libraryViewModel.error.collectAsState()
            val hasScanned by libraryViewModel.hasScanned.collectAsState()
            val metadataWorkInfos by produceState(initialValue = emptyList<WorkInfo>()) {
                WorkManager.getInstance(this@MainActivity)
                    .getWorkInfosForUniqueWorkFlow(LibraryMetadataEnrichment.UNIQUE_WORK_NAME)
                    .collect { value = it }
            }
            val metadataWorkInfo = metadataWorkInfos.firstOrNull()
            val metadataChecked = metadataWorkInfo?.progress?.getInt(LibraryMetadataEnrichment.PROGRESS_CHECKED, 0) ?: 0
            val metadataTotal = metadataWorkInfo?.progress?.getInt(LibraryMetadataEnrichment.PROGRESS_TOTAL, 0) ?: 0
            val metadataEnriched = metadataWorkInfo?.progress?.getInt(LibraryMetadataEnrichment.PROGRESS_ENRICHED, 0) ?: 0
            val metadataEnrichmentStatus = when (metadataWorkInfo?.state) {
                WorkInfo.State.RUNNING -> "Finding details · $metadataChecked of $metadataTotal checked · $metadataEnriched updated"
                WorkInfo.State.ENQUEUED -> if (metadataWorkInfo.runAttemptCount == 0) {
                    "Song details lookup is waiting for an internet connection."
                } else {
                    "Song details lookup will continue · $metadataChecked of $metadataTotal checked"
                }
                WorkInfo.State.SUCCEEDED -> {
                    val completedAt = metadataWorkInfo.outputData.getLong(LibraryMetadataEnrichment.OUTPUT_COMPLETED_AT, 0L)
                    if (System.currentTimeMillis() - completedAt < 24 * 60 * 60 * 1_000L) {
                        val count = metadataWorkInfo.outputData.getInt(LibraryMetadataEnrichment.OUTPUT_ENRICHED, 0)
                        if (count > 0) "Saved song details for $count tracks." else "Song details lookup complete; no high-confidence matches were found."
                    } else null
                }
                else -> null
            }
            LaunchedEffect(allScannedSongs) {
                if (allScannedSongs.isNotEmpty()) {
                    LibraryMetadataEnrichment.enqueueIfNeeded(this@MainActivity, allScannedSongs)
                }
            }
            LaunchedEffect(metadataWorkInfo?.state, metadataChecked) {
                if (metadataWorkInfo?.state == WorkInfo.State.SUCCEEDED ||
                    metadataWorkInfo?.state == WorkInfo.State.RUNNING && metadataChecked > 0 && metadataChecked % 100 == 0
                ) {
                    libraryViewModel.refresh()
                }
            }
            var playbackSpeed by remember { mutableStateOf(1f) }
            var playbackPitch by remember { mutableStateOf(1f) }
            var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
            var playlistOperationMessage by remember { mutableStateOf<String?>(null) }
            var lyricsOperationMessage by remember { mutableStateOf<String?>(null) }
            var pendingLyricsSongId by remember { mutableStateOf<Long?>(null) }
            var remoteLyricsPreview by remember { mutableStateOf<Pair<Long, RemoteLyrics>?>(null) }
            var lyricsLookupInProgress by remember { mutableStateOf(false) }
            var musicBrainzLookupSongId by remember { mutableStateOf<Long?>(null) }
            var musicBrainzMatch by remember { mutableStateOf<Pair<Long, MusicBrainzRecording>?>(null) }
            var musicBrainzMessage by remember { mutableStateOf<String?>(null) }
            var pendingAlbumArtworkId by remember { mutableLongStateOf(0L) }
            var artworkRevision by remember { mutableIntStateOf(0) }
            var embeddedLyricsPreview by remember { mutableStateOf<Pair<Long, String>?>(null) }
            var embeddedLyricsReadInProgress by remember { mutableStateOf(false) }
            var pendingPlaylistExport by remember { mutableStateOf<Pair<String, String>?>(null) }
            var pendingMp3Export by remember { mutableStateOf<Pair<Song, Id3TagMetadata>?>(null) }
            var backupOperationMessage by remember { mutableStateOf<String?>(null) }
            var pendingBackupRestore by remember { mutableStateOf<LibraryBackupData?>(null) }
            var repeatMode by remember { mutableStateOf(shuffleEngine.repeatMode) }
            var restoredSession by remember { mutableStateOf(false) }
            var sessionError by remember { mutableStateOf<String?>(null) }
            var audioEffectsStatus by remember { mutableStateOf<String?>(null) }
            val controller = mediaController
            var activeMediaItem by remember(controller) { mutableStateOf(controller?.currentMediaItem) }
            var playerIsPlaying by remember(controller) { mutableStateOf(controller?.isPlaying == true) }
            var playerPlaybackState by remember(controller) {
                mutableIntStateOf(controller?.playbackState ?: Player.STATE_IDLE)
            }
            var playbackPosition by remember(controller) {
                mutableLongStateOf(controller?.currentPosition?.coerceAtLeast(0L) ?: 0L)
            }
            var playbackDuration by remember(controller) {
                mutableLongStateOf(controller?.duration?.takeIf { it > 0L } ?: 0L)
            }
            var timelineItemCount by remember(controller) { mutableIntStateOf(controller?.mediaItemCount ?: 0) }
            val exportMp3Launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("audio/mpeg"),
            ) { destination ->
                val export = pendingMp3Export
                pendingMp3Export = null
                if (destination == null || export == null) return@rememberLauncherForActivityResult
                lifecycleScope.launch {
                    try {
                        require(destination != export.first.uri) {
                            "Choose a new file so the original MP3 remains unchanged."
                        }
                        withContext(Dispatchers.IO) {
                            val source = contentResolver.openInputStream(export.first.uri)
                                ?: error("The selected MP3 could not be opened for reading.")
                            val target = contentResolver.openOutputStream(destination)
                                ?: error("The selected document could not be opened for writing.")
                            source.use { input ->
                                target.use { output ->
                                    Id3TagWriter.write(input, output, export.second)
                                }
                            }
                        }
                        libraryViewModel.updateSongMetadata(
                            export.first.id,
                            export.second.title,
                            export.second.artist,
                            export.second.album,
                            export.second.year,
                            export.second.trackNumber,
                        )
                        playbackError = "Edited MP3 copy exported; the original file was not changed."
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        playbackError = "MP3 export failed: ${error.message ?: "could not write the file."}"
                    }
                }
            }
            val chooseAlbumArtworkLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { source ->
                val albumId = pendingAlbumArtworkId
                pendingAlbumArtworkId = 0L
                if (source == null) return@rememberLauncherForActivityResult
                if (albumId <= 0L) {
                    playbackError = "A valid album is required to save artwork."
                    return@rememberLauncherForActivityResult
                }
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            importAlbumArtwork(applicationContext, albumId, source)
                        }
                        artworkRevision++
                        playbackError = null
                    } catch (error: Exception) {
                        playbackError = "Album artwork could not be saved: ${error.message ?: "unsupported image."}"
                    }
                }
            }
            val exportBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { destination ->
                if (destination == null) return@rememberLauncherForActivityResult
                lifecycleScope.launch {
                    try {
                        val contents = withContext(Dispatchers.IO) {
                            val repository = UserLibraryRepository(applicationContext)
                            LibraryBackupCodec.encode(repository.createLibraryBackup())
                        }
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(destination)?.use { stream ->
                                stream.write(contents.toByteArray(StandardCharsets.UTF_8))
                            } ?: error("The selected document could not be opened for writing.")
                        }
                        backupOperationMessage = "Library backup exported."
                    } catch (error: Exception) {
                        backupOperationMessage = "Backup export failed: ${error.message ?: "could not write the file."}"
                    }
                }
            }
            val importBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { source ->
                if (source == null) return@rememberLauncherForActivityResult
                lifecycleScope.launch {
                    try {
                        val backup = withContext(Dispatchers.IO) {
                            LibraryBackupCodec.decode(readLibraryBackup(source))
                        }
                        pendingBackupRestore = backup
                        backupOperationMessage = "Backup validated. Review the replacement details before continuing."
                    } catch (error: Exception) {
                        backupOperationMessage = "Backup import failed: ${error.message ?: "could not read the file."}"
                    }
                }
            }
            val exportPlaylistLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/vnd.apple.mpegurl"),
            ) { destination ->
                val export = pendingPlaylistExport
                pendingPlaylistExport = null
                if (destination == null || export == null) return@rememberLauncherForActivityResult
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(destination)?.use { stream ->
                                stream.write(export.second.toByteArray(StandardCharsets.UTF_8))
                            } ?: error("The selected document could not be opened for writing.")
                        }
                        playlistOperationMessage = "Exported ${export.first}."
                    } catch (error: Exception) {
                        playlistOperationMessage = "Export failed: ${error.message ?: "could not write the file."}"
                    }
                }
            }
            val importPlaylistLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { source ->
                if (source == null) return@rememberLauncherForActivityResult
                lifecycleScope.launch {
                    try {
                        val fileName = withContext(Dispatchers.IO) {
                            contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { cursor ->
                                    if (cursor.moveToFirst()) {
                                        cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                                    } else {
                                        null
                                    }
                                }
                        }.orEmpty().ifBlank { "Imported playlist.m3u8" }
                        val contents = withContext(Dispatchers.IO) {
                            readPlaylistFile(source)
                        }
                        val entries = M3uPlaylistCodec.parse(contents)
                        val playlistName = fileName.substringBeforeLast('.', fileName).ifBlank { "Imported playlist" }
                        val result = libraryViewModel.importM3uPlaylist(playlistName, entries)
                        playlistOperationMessage = "Imported ${result.importedSongs} tracks; skipped ${result.skippedEntries} unresolved or duplicate entries."
                    } catch (error: Exception) {
                        playlistOperationMessage = "Import failed: ${error.message ?: "could not read the file."}"
                    }
                }
            }
            val importLyricsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { source ->
                val songId = pendingLyricsSongId
                pendingLyricsSongId = null
                if (source == null) return@rememberLauncherForActivityResult
                if (songId == null) {
                    lyricsOperationMessage = "Select a song before importing lyrics."
                    return@rememberLauncherForActivityResult
                }
                lifecycleScope.launch {
                    try {
                        val contents = withContext(Dispatchers.IO) { readLyricsFile(source) }
                        val hasReadableLyrics = withContext(Dispatchers.Default) {
                            LrcLyricsParser.parse(contents).isNotEmpty()
                        }
                        require(hasReadableLyrics) {
                            "The selected file contains no readable lyrics."
                        }
                        libraryViewModel.saveLyrics(songId, contents)
                        lyricsOperationMessage = "Lyrics saved for the current song."
                    } catch (error: Exception) {
                        lyricsOperationMessage = "Lyrics import failed: ${error.message ?: "could not read the file."}"
                    }
                }
            }
            var permissionGranted by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED,
                )
            }
            permissionResult?.let { permissionGranted = it }

            LaunchedEffect(permissionGranted) {
                if (permissionGranted) libraryViewModel.refresh()
            }
            LaunchedEffect(smartShuffleDays) {
                shuffleEngine.setSmartExclusionPeriodMs(
                    smartShuffleDays * PlaybackPreferences.MILLIS_PER_DAY,
                )
            }

            LaunchedEffect(controller, playbackParameterSettings) {
                playbackSpeed = playbackParameterSettings.speed
                playbackPitch = playbackParameterSettings.pitch
                controller?.setPlaybackParameters(
                    PlaybackParameters(playbackParameterSettings.speed, playbackParameterSettings.pitch),
                )
            }

            LaunchedEffect(controller, audioEffects) {
                if (controller == null) return@LaunchedEffect
                val args = Bundle().apply {
                    putBoolean(AudioEffectsCommand.ENABLED, audioEffects.enabled)
                    putIntArray(
                        AudioEffectsCommand.EQUALIZER_BANDS,
                        audioEffects.equalizerBandsMillibels.toIntArray(),
                    )
                    putInt(AudioEffectsCommand.BASS_BOOST, audioEffects.bassBoostStrength)
                    putInt(AudioEffectsCommand.VIRTUALIZER, audioEffects.virtualizerStrength)
                }
                val future = controller.sendCustomCommand(AudioEffectsCommand.command, args)
                future.addListener(
                    {
                        try {
                            audioEffectsStatus = if (future.get().resultCode == SessionResult.RESULT_SUCCESS) {
                                if (audioEffects.enabled) "Audio effects applied to playback." else "Audio effects are off."
                            } else {
                                "This device does not support one or more requested audio effects."
                            }
                        } catch (error: Exception) {
                            audioEffectsStatus = "Audio effects could not be applied: ${error.message}"
                        }
                    },
                    ContextCompat.getMainExecutor(this@MainActivity),
                )
            }

            LaunchedEffect(permissionGranted, hasScanned, controller, allScannedSongs) {
                if (!permissionGranted || !hasScanned || controller == null || restoredSession) return@LaunchedEffect
                try {
                    val saved = sessionStore.load()
                    if (saved != null) {
                        restoreSession(saved, allScannedSongs, controller)
                        repeatMode = saved.snapshot.repeatMode
                    }
                    restoredSession = true
                } catch (error: Exception) {
                    sessionError = "The saved playback session could not be restored: ${error.message}"
                    restoredSession = true
                }
            }

            LaunchedEffect(hasScanned, restoredSession, controller, allScannedSongs) {
                if (!hasScanned || !restoredSession || controller == null) return@LaunchedEffect
                val availableSongIds = allScannedSongs.mapTo(mutableSetOf(), Song::id)
                val removedSongIds = shuffleEngine.snapshot().originalPlaylist.filterNot(availableSongIds::contains)
                if (removedSongIds.isEmpty()) return@LaunchedEffect

                removedSongIds.forEach(shuffleEngine::remove)
                if (shuffleEngine.totalSongs == 0) {
                    controller.clearMediaItems()
                    sessionStore.clear()
                } else {
                    replacePlayerQueue(
                        controller = controller,
                        songs = allScannedSongs,
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        useEngineIndex = true,
                    )
                    persistPlaybackSession(controller)
                }
            }

            DisposableEffect(controller) {
                val listener = object : Player.Listener {
                    private fun syncPlaybackUi() {
                        activeMediaItem = controller?.currentMediaItem
                        playerIsPlaying = controller?.isPlaying == true
                        playerPlaybackState = controller?.playbackState ?: Player.STATE_IDLE
                        playbackPosition = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                        playbackDuration = controller?.duration?.takeIf { it > 0L } ?: 0L
                        timelineItemCount = controller?.mediaItemCount ?: 0
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        lyricsOperationMessage = null
                        embeddedLyricsPreview = null
                        remoteLyricsPreview = null
                        mediaItem?.mediaId?.toLongOrNull()?.let { songId ->
                            shuffleEngine.moveTo(
                                songId = songId,
                                markPreviousPlayed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                            )
                        }
                        syncPlaybackUi()
                        persistPlaybackSession(controller)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        syncPlaybackUi()
                        persistPlaybackSession(controller)
                    }

                    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                        playbackSpeed = playbackParameters.speed
                        playbackPitch = playbackParameters.pitch
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        syncPlaybackUi()
                        if (playbackState == Player.STATE_ENDED &&
                            (shuffleEngine.repeatMode == RepeatMode.ALL || shuffleEngine.mode != ShuffleMode.SEQUENTIAL)
                        ) {
                            if (shuffleEngine.next() != null) {
                                replacePlayerQueue(controller, currentLibrarySongs, 0L, useEngineIndex = true)
                                persistPlaybackSession(controller)
                            }
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        syncPlaybackUi()
                        val failedTitle = controller?.currentMediaItem?.mediaMetadata?.title?.toString()
                            ?.takeIf(String::isNotBlank)
                            ?: "This track"
                        val failedSongId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
                        if (failedSongId != null) {
                            shuffleEngine.remove(failedSongId)
                            playbackError = "$failedTitle could not be played and was removed from the current queue."
                            if (shuffleEngine.totalSongs == 0) {
                                controller?.clearMediaItems()
                                lifecycleScope.launch { sessionStore.clear() }
                            } else {
                                replacePlayerQueue(
                                    controller = controller,
                                    songs = currentLibrarySongs,
                                    positionMs = 0L,
                                    useEngineIndex = true,
                                )
                                persistPlaybackSession(controller)
                            }
                        } else {
                            playbackError = "$failedTitle could not be played: ${error.message ?: error.errorCodeName}"
                        }
                    }

                    override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                        syncPlaybackUi()
                    }

                    override fun onEvents(player: Player, events: Player.Events) {
                        syncPlaybackUi()
                    }
                }
                controller?.addListener(listener)
                onDispose {
                    controller?.removeListener(listener)
                }
            }

            LaunchedEffect(controller) {
                var secondsSinceSave = 0
                while (controller != null) {
                    delay(1_000)
                    playbackPosition = controller.currentPosition.coerceAtLeast(0)
                    playbackDuration = controller.duration.takeIf { it > 0 } ?: 0L
                    playerIsPlaying = controller.isPlaying
                    playerPlaybackState = controller.playbackState
                    activeMediaItem = controller.currentMediaItem
                    timelineItemCount = controller.mediaItemCount
                    secondsSinceSave += 1
                    if (controller.isPlaying && secondsSinceSave >= 5) {
                        persistPlaybackSession(controller)
                        secondsSinceSave = 0
                    }
                }
            }

            val currentItem = activeMediaItem
            val currentTitle = currentItem?.mediaMetadata?.title?.toString().orEmpty()
            val currentArtist = currentItem?.mediaMetadata?.artist?.toString().orEmpty()
            val currentSongId = currentItem?.mediaId?.toLongOrNull()
            val currentLyrics = currentSongId?.let(lyricsBySongId::get)
            val isPlaying = playerIsPlaying
            val isBuffering = playerPlaybackState == Player.STATE_BUFFERING
            SideEffect { currentLibrarySongs = allScannedSongs }
            val songsById = allScannedSongs.associateBy(Song::id)
            val queueSongs = (0 until timelineItemCount).mapNotNull { index ->
                controller?.getMediaItemAt(index)?.mediaId?.toLongOrNull()?.let(songsById::get)
            }
            val progress = if (shuffleEngine.totalSongs == 0) {
                "No queue"
            } else {
                "${shuffleEngine.completedSongsInCycle} / ${shuffleEngine.totalSongs} played · " +
                    "${shuffleEngine.remainingSongs} remaining · cycle ${shuffleEngine.cycleNumber}"
            }
            val updatePlaybackParameters: (Float, Float) -> Unit = { speed, pitch ->
                val settings = PlaybackParameterSettings(speed, pitch)
                playbackSpeed = settings.speed
                playbackPitch = settings.pitch
                controller?.setPlaybackParameters(PlaybackParameters(settings.speed, settings.pitch))
            }
            val persistPlaybackParameters: () -> Unit = {
                val settings = PlaybackParameterSettings(playbackSpeed, playbackPitch)
                lifecycleScope.launch {
                    try {
                        playbackPreferences.setPlaybackParameters(settings)
                    } catch (error: Exception) {
                        playbackError = "Playback speed or pitch could not be saved: ${error.message}"
                    }
                }
            }

            SonicFlowTheme(mode = themeOptions.mode, accent = themeOptions.accent) {
                val lightSurfaces = MaterialTheme.colorScheme.background.luminance() > 0.55f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightSurfaces
                        isAppearanceLightNavigationBars = lightSurfaces
                    }
                }
                SonicFlowApp(
                    openNowPlayingRequest = openNowPlayingRequest,
                    songs = songs,
                    allScannedSongs = allScannedSongs,
                    folderPreferences = folderPreferences,
                    favoriteSongIds = favoriteSongIds,
                    recentlyPlayedSongIds = recentlyPlayedSongIds,
                    mostPlayedSongIds = mostPlayedSongIds,
                    playlists = playlists,
                    playlistSongIds = playlistSongIds,
                    listeningStatistics = listeningStatistics,
                    queueSongs = queueSongs,
                    currentQueueIndex = controller?.currentMediaItemIndex ?: -1,
                    artworkRevision = artworkRevision,
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onQueueSong = { song, playNext ->
                        if (playNext) shuffleEngine.playNext(song.id) else shuffleEngine.addToQueue(song.id)
                        replacePlayerQueue(
                            controller = controller,
                            songs = allScannedSongs,
                            positionMs = controller?.currentPosition ?: 0L,
                        )
                        persistPlaybackSession(controller)
                    },
                    onSelectQueueItem = { songId ->
                        val queueIndex = shuffleEngine.snapshot().playbackQueue.indexOf(songId)
                        if (controller != null && queueIndex >= 0 && queueIndex < controller.mediaItemCount) {
                            shuffleEngine.moveTo(songId, markPreviousPlayed = true)
                            controller.seekTo(queueIndex, 0L)
                            controller.play()
                            persistPlaybackSession(controller)
                        }
                    },
                    onMoveQueueItem = { fromIndex, toIndex ->
                        shuffleEngine.moveInQueue(fromIndex, toIndex)
                        controller?.moveMediaItem(fromIndex, toIndex)
                        persistPlaybackSession(controller)
                    },
                    onRemoveQueueItem = { songId ->
                        shuffleEngine.remove(songId)
                        replacePlayerQueue(
                            controller = controller,
                            songs = allScannedSongs,
                            positionMs = controller?.currentPosition ?: 0L,
                            useEngineIndex = true,
                        )
                        persistPlaybackSession(controller)
                    },
                    onCreatePlaylist = libraryViewModel::createPlaylist,
                    onCreatePlaylistWithSongs = libraryViewModel::createPlaylist,
                    onUpdateFolderPreference = libraryViewModel::updateFolderPreference,
                    onAddSongToPlaylist = libraryViewModel::addSongToPlaylist,
                    onRenamePlaylist = libraryViewModel::renamePlaylist,
                    onDeletePlaylist = libraryViewModel::deletePlaylist,
                    onRemoveSongFromPlaylist = libraryViewModel::removeSongFromPlaylist,
                    onMoveSongInPlaylist = libraryViewModel::moveSongInPlaylist,
                    onImportPlaylist = {
                        playlistOperationMessage = null
                        importPlaylistLauncher.launch(
                            arrayOf(
                                "audio/x-mpegurl",
                                "application/vnd.apple.mpegurl",
                                "application/x-mpegURL",
                                "text/plain",
                            ),
                        )
                    },
                    onExportPlaylist = { playlistId ->
                        lifecycleScope.launch {
                            try {
                                val contents = libraryViewModel.exportM3uPlaylist(playlistId)
                                val playlistName = playlists.firstOrNull { it.id == playlistId }?.name ?: "playlist"
                                val safeName = playlistName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                                val fileName = "${safeName.ifBlank { "playlist" }}.m3u8"
                                pendingPlaylistExport = fileName to contents
                                exportPlaylistLauncher.launch(fileName)
                            } catch (error: Exception) {
                                playlistOperationMessage = "Export failed: ${error.message ?: "could not prepare playlist."}"
                            }
                        }
                    },
                    playlistOperationMessage = playlistOperationMessage,
                    onUpdateSongMetadata = libraryViewModel::updateSongMetadata,
                    onExportMp3Copy = { song, metadata ->
                        pendingMp3Export = song to metadata
                        val baseName = song.displayName.substringBeforeLast('.', song.displayName)
                            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
                            .ifBlank { "song" }
                        exportMp3Launcher.launch("${baseName}_edited.mp3")
                    },
                    onChooseAlbumArtwork = { albumId ->
                        if (albumId <= 0L) {
                            playbackError = "This song does not have a valid album artwork target."
                        } else {
                            pendingAlbumArtworkId = albumId
                            chooseAlbumArtworkLauncher.launch(arrayOf("image/*"))
                        }
                    },
                    musicBrainzLookupSongId = musicBrainzLookupSongId,
                    musicBrainzMatch = musicBrainzMatch,
                    musicBrainzMessage = musicBrainzMessage,
                    onSearchMusicBrainz = { song ->
                        if (musicBrainzLookupSongId == null) {
                            musicBrainzLookupSongId = song.id
                            musicBrainzMatch = null
                            musicBrainzMessage = null
                            lifecycleScope.launch {
                                try {
                                    val matches = withContext(Dispatchers.IO) { musicBrainzClient.search(song) }
                                    val bestMatch = matches.firstOrNull()
                                    if (bestMatch == null) {
                                        musicBrainzMessage = "MusicBrainz found no recording matches."
                                    } else {
                                        musicBrainzMatch = song.id to bestMatch
                                        musicBrainzMessage = "Review the MusicBrainz match before applying it."
                                    }
                                } catch (error: Exception) {
                                    musicBrainzMessage =
                                        "MusicBrainz lookup failed: ${error.message ?: "network error."}"
                                } finally {
                                    musicBrainzLookupSongId = null
                                }
                            }
                        }
                    },
                    onApplyMusicBrainzMatch = { songId, match ->
                        val existing = allScannedSongs.firstOrNull { it.id == songId }
                        val updatedSong = existing?.copy(
                            title = match.title.ifBlank { existing.title },
                            artist = match.artist.ifBlank { existing.artist },
                            album = match.album?.takeIf(String::isNotBlank) ?: existing.album,
                            year = match.releaseDate?.take(4)?.toIntOrNull()?.takeIf { it in 1000..9999 } ?: existing.year,
                        )
                        val year = match.releaseDate?.take(4)?.toIntOrNull()
                            ?.takeIf { it in 1000..9999 }
                            ?: existing?.year
                        libraryViewModel.updateSongMetadata(
                            songId,
                            match.title.ifBlank { existing?.title.orEmpty() },
                            match.artist.ifBlank { existing?.artist.orEmpty() },
                            match.album?.takeIf(String::isNotBlank) ?: existing?.album.orEmpty(),
                            year,
                            existing?.trackNumber,
                        )
                        if (updatedSong != null && controller?.currentMediaItem?.mediaId == songId.toString()) {
                            controller.replaceMediaItem(controller.currentMediaItemIndex, updatedSong.toMediaItem())
                        }
                        musicBrainzMatch = null
                        if (match.releaseMbid != null && existing != null) {
                            clearRemoteAlbumArtwork(applicationContext, existing.albumId)
                            artworkRevision++
                            musicBrainzMessage = "Metadata saved. Checking Cover Art Archive…"
                            lifecycleScope.launch {
                                try {
                                    val artwork = withContext(Dispatchers.IO) {
                                        coverArtArchiveClient.downloadFrontArtwork(
                                            match.releaseMbid,
                                            File(filesDir, "cover-art"),
                                        )
                                    }
                                    if (artwork == null) {
                                        musicBrainzMessage = "Metadata saved from MusicBrainz; no front cover was available."
                                    } else {
                                        storeRemoteAlbumArtwork(applicationContext, existing.albumId, match.releaseMbid)
                                        artworkRevision++
                                        musicBrainzMessage = "Metadata and album artwork saved from MusicBrainz and Cover Art Archive."
                                    }
                                } catch (error: Exception) {
                                    musicBrainzMessage =
                                        "Metadata saved, but cover artwork could not be retrieved: ${error.message}"
                                }
                            }
                        } else {
                            musicBrainzMessage = "Metadata applied from MusicBrainz and saved locally."
                        }
                    },
                    onDismissMusicBrainzMatch = {
                        musicBrainzMatch = null
                        musicBrainzMessage = "MusicBrainz match discarded."
                    },
                    onPlayPlaylist = { playlistId ->
                        lifecycleScope.launch {
                            try {
                                val playlistSongIds = UserLibraryRepository(applicationContext)
                                    .getPlaylistSongIds(playlistId)
                                val songsById = allScannedSongs.associateBy(Song::id)
                                val playlistSongs = playlistSongIds.mapNotNull(songsById::get)
                                if (playlistSongs.isNotEmpty()) {
                                    playSongs(controller, playlistSongs)
                                }
                            } catch (error: Exception) {
                                playbackError = "The playlist could not be played: ${error.message}"
                            }
                        }
                    },
                    loading = loading,
                    metadataEnrichmentStatus = metadataEnrichmentStatus,
                    error = scanError ?: sessionError ?: startupError ?: playbackError,
                    hasAudioPermission = permissionGranted,
                    onRequestAudioPermission = { requestAudioPermission.launch(audioPermission) },
                    onRefresh = libraryViewModel::refresh,
                    onPlaySong = { song -> playSongs(controller, songs, song) },
                    onPlaySongs = { selectedSongs -> playSongs(controller, selectedSongs) },
                    onPlayAll = { playSongs(controller, songs) },
                    onPlayPause = {
                        if (controller?.isPlaying == true) controller.pause() else controller?.play()
                    },
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    currentTitle = currentTitle,
                    currentArtist = currentArtist,
                    currentAlbumId = currentItem?.mediaId?.toLongOrNull()?.let { songId ->
                        allScannedSongs.firstOrNull { it.id == songId }?.albumId
                    },
                    currentSongId = currentSongId,
                    currentLyricsText = currentLyrics?.lyricsText.orEmpty(),
                    currentLyricsSource = currentLyrics?.source ?: "Local",
                    currentLyricsSyncOffsetMs = currentLyrics?.syncOffsetMs ?: 0L,
                    lyricsOperationMessage = lyricsOperationMessage,
                    isLyricsLookupInProgress = lyricsLookupInProgress,
                    isEmbeddedLyricsReadInProgress = embeddedLyricsReadInProgress,
                    remoteLyricsPreview = remoteLyricsPreview
                        ?.takeIf { it.first == currentSongId }
                        ?.second,
                    embeddedLyricsPreview = embeddedLyricsPreview
                        ?.takeIf { it.first == currentSongId }
                        ?.second,
                    onFindOnlineLyrics = {
                        val song = allScannedSongs.firstOrNull { it.id == currentSongId }
                        if (song == null) {
                            lyricsOperationMessage = "Select a library song before searching LRCLIB."
                        } else if (!lyricsLookupInProgress) {
                            lyricsLookupInProgress = true
                            remoteLyricsPreview = null
                            embeddedLyricsPreview = null
                            lyricsOperationMessage = "Searching LRCLIB…"
                            lifecycleScope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        lrclibLyricsClient.findLyrics(song)
                                    }
                                    if (result == null) {
                                        lyricsOperationMessage = "LRCLIB has no matching lyrics for this track."
                                    } else {
                                        remoteLyricsPreview = song.id to result
                                        lyricsOperationMessage = "Review the LRCLIB match before saving."
                                    }
                                } catch (error: LyricsRateLimitException) {
                                    lyricsOperationMessage = error.message
                                        ?: "LRCLIB rate limit reached. Please try again later."
                                } catch (error: Exception) {
                                    lyricsOperationMessage = "LRCLIB lookup failed: ${error.message ?: "network error."}"
                                } finally {
                                    lyricsLookupInProgress = false
                                }
                            }
                        }
                    },
                    onImportLyrics = {
                        pendingLyricsSongId = currentSongId
                        lyricsOperationMessage = null
                        importLyricsLauncher.launch(arrayOf("text/*", "application/octet-stream"))
                    },
                    onReadEmbeddedLyrics = {
                        val songId = currentSongId
                        val song = songId?.let(songsById::get)
                        if (songId == null || song == null) {
                            lyricsOperationMessage = "Select a library song before reading embedded lyrics."
                        } else {
                            embeddedLyricsReadInProgress = true
                            remoteLyricsPreview = null
                            embeddedLyricsPreview = null
                            lyricsOperationMessage = null
                            lifecycleScope.launch {
                                try {
                                    val lyrics = withContext(Dispatchers.IO) {
                                        readEmbeddedId3Lyrics(song.uri)
                                    }
                                    if (lyrics == null) {
                                        lyricsOperationMessage = "No supported embedded ID3 lyrics were found."
                                    } else {
                                        require(LrcLyricsParser.parse(lyrics).isNotEmpty()) {
                                            "Embedded lyrics contain no readable lines."
                                        }
                                        embeddedLyricsPreview = songId to lyrics
                                    }
                                } catch (error: Exception) {
                                    lyricsOperationMessage =
                                        "Embedded lyrics could not be read: ${error.message ?: "invalid metadata."}"
                                } finally {
                                    embeddedLyricsReadInProgress = false
                                }
                            }
                        }
                    },
                    onSaveLyrics = { songId, text, source ->
                        lifecycleScope.launch {
                            try {
                                val hasReadableLyrics = withContext(Dispatchers.Default) {
                                    LrcLyricsParser.parse(text).isNotEmpty()
                                }
                                require(hasReadableLyrics) { "Lyrics must contain at least one readable line." }
                                libraryViewModel.saveLyrics(songId, text, source)
                                remoteLyricsPreview = null
                                embeddedLyricsPreview = null
                                lyricsOperationMessage = "Lyrics saved."
                            } catch (error: Exception) {
                                lyricsOperationMessage = "Lyrics could not be saved: ${error.message}"
                            }
                        }
                    },
                    onSetLyricsSyncOffset = { songId, syncOffsetMs ->
                        lifecycleScope.launch {
                            try {
                                libraryViewModel.setLyricsSyncOffset(songId, syncOffsetMs)
                                lyricsOperationMessage = "Lyrics timing adjusted."
                            } catch (error: Exception) {
                                lyricsOperationMessage = "Lyrics timing could not be adjusted: ${error.message}"
                            }
                        }
                    },
                    onAcceptRemoteLyrics = { songId, remote ->
                        lifecycleScope.launch {
                            try {
                                libraryViewModel.saveLyrics(songId, remote.text, "LRCLIB")
                                remoteLyricsPreview = null
                                embeddedLyricsPreview = null
                                lyricsOperationMessage = "Lyrics saved. Source: LRCLIB (record ${remote.recordId})."
                            } catch (error: Exception) {
                                lyricsOperationMessage = "Lyrics could not be saved: ${error.message}"
                            }
                        }
                    },
                    onDismissRemoteLyrics = {
                        remoteLyricsPreview = null
                        lyricsOperationMessage = "LRCLIB result discarded."
                    },
                    onAcceptEmbeddedLyrics = {
                        val preview = embeddedLyricsPreview
                        if (preview != null) {
                            lifecycleScope.launch {
                                try {
                                    libraryViewModel.saveLyrics(preview.first, preview.second, "Embedded ID3")
                                    embeddedLyricsPreview = null
                                    lyricsOperationMessage = "Embedded lyrics saved."
                                } catch (error: Exception) {
                                    lyricsOperationMessage = "Embedded lyrics could not be saved: ${error.message}"
                                }
                            }
                        }
                    },
                    onDismissEmbeddedLyrics = {
                        embeddedLyricsPreview = null
                        lyricsOperationMessage = "Embedded lyrics discarded."
                    },
                    onNext = { controller?.seekToNextMediaItem() },
                    onPrevious = { controller?.seekToPreviousMediaItem() },
                    repeatMode = repeatMode,
                    onCycleRepeatMode = {
                        repeatMode = when (repeatMode) {
                            RepeatMode.OFF -> RepeatMode.ALL
                            RepeatMode.ALL -> RepeatMode.ONE
                            RepeatMode.ONE -> RepeatMode.OFF
                        }
                        shuffleEngine.setRepeatMode(repeatMode)
                        controller?.repeatMode = repeatMode.toPlayerRepeatMode()
                        persistPlaybackSession(controller)
                    },
                    shuffleMode = shuffleEngine.mode,
                    shuffleProgress = progress,
                    onCycleShuffleMode = {
                        val nextMode = when (shuffleEngine.mode) {
                            ShuffleMode.SEQUENTIAL -> ShuffleMode.PURE
                            ShuffleMode.PURE -> ShuffleMode.SMART
                            ShuffleMode.SMART -> ShuffleMode.SEQUENTIAL
                        }
                        val position = controller?.currentPosition ?: 0L
                        shuffleEngine.setMode(nextMode)
                        replacePlayerQueue(controller, allScannedSongs, position)
                        persistPlaybackSession(controller)
                    },
                    currentPositionMs = playbackPosition,
                    durationMs = playbackDuration,
                    onSeek = { controller?.seekTo(it) },
                    playbackSpeed = playbackSpeed,
                    onPlaybackSpeedChange = { speed -> updatePlaybackParameters(speed, playbackPitch) },
                    playbackPitch = playbackPitch,
                    onPlaybackPitchChange = { pitch -> updatePlaybackParameters(playbackSpeed, pitch) },
                    onPlaybackParametersChangeFinished = persistPlaybackParameters,
                    sleepTimerMinutes = sleepTimerMinutes,
                    onSetSleepTimerMinutes = { minutes ->
                        val args = Bundle().apply {
                            putLong(
                                SleepTimerCommand.DURATION_MS,
                                minutes?.times(60_000L) ?: 0L,
                            )
                        }
                        val future = controller?.sendCustomCommand(SleepTimerCommand.command, args)
                        future?.addListener(
                            {
                                try {
                                    if (future.get().resultCode == SessionResult.RESULT_SUCCESS) {
                                        sleepTimerMinutes = minutes
                                    } else {
                                        playbackError = "The sleep timer command was rejected."
                                    }
                                } catch (error: Exception) {
                                    playbackError = "The sleep timer could not be updated: ${error.message}"
                                }
                            },
                            ContextCompat.getMainExecutor(this@MainActivity),
                        )
                    },
                    smartShuffleDays = smartShuffleDays,
                    onSmartShuffleDaysChange = { days ->
                        lifecycleScope.launch {
                            try {
                                playbackPreferences.setSmartShuffleDays(days)
                            } catch (error: Exception) {
                                sessionError = "Smart Shuffle setting could not be saved: ${error.message}"
                            }
                        }
                    },
                    audioEffects = audioEffects,
                    audioEffectsStatus = audioEffectsStatus,
                    channelBalance = channelBalance,
                    channelBalanceStatus = null,
                    onChannelBalanceChange = { balance ->
                        lifecycleScope.launch {
                            try {
                                playbackPreferences.setChannelBalance(balance)
                                val args = Bundle().apply { putFloat(ChannelBalanceCommand.BALANCE, balance) }
                                controller?.sendCustomCommand(ChannelBalanceCommand.command, args)
                            } catch (error: Exception) {
                                playbackError = "Channel balance could not be saved: ${error.message}"
                            }
                        }
                    },
                    onAudioEffectsChange = { settings ->
                        lifecycleScope.launch {
                            try {
                                playbackPreferences.setAudioEffects(settings)
                            } catch (error: Exception) {
                                audioEffectsStatus = "Audio effect settings could not be saved: ${error.message}"
                            }
                        }
                    },
                    themeOptions = themeOptions,
                    onThemeModeChange = { mode ->
                        lifecycleScope.launch { themePreferences.setMode(mode) }
                    },
                    onAccentChange = { accent ->
                        lifecycleScope.launch { themePreferences.setAccent(accent) }
                    },
                    backupOperationMessage = backupOperationMessage,
                    restoreConfirmationMessage = pendingBackupRestore?.let { backup ->
                        "This replaces SonicFlow's current favorites, playlists, listening history and statistics, folder preferences, metadata edits, and lyrics with " +
                            "${backup.favorites.size} favorites, ${backup.playlists.size} playlists, " +
                            "${backup.playbackHistory.size} play records, and ${backup.lyrics.size} lyric entries. " +
                            "Audio files and playback/appearance settings are not changed. Continue?"
                    },
                    onExportLibraryBackup = {
                        backupOperationMessage = null
                        exportBackupLauncher.launch("sonicflow-library-backup.json")
                    },
                    onImportLibraryBackup = {
                        backupOperationMessage = null
                        importBackupLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                    },
                    onConfirmLibraryRestore = {
                        val backup = pendingBackupRestore
                        if (backup != null) {
                            lifecycleScope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        UserLibraryRepository(applicationContext).restoreLibraryBackup(backup)
                                    }
                                    pendingBackupRestore = null
                                    libraryViewModel.refresh()
                                    backupOperationMessage = "Library data restored."
                                } catch (error: Exception) {
                                    backupOperationMessage = "Backup restore failed: ${error.message ?: "could not restore the file."}"
                                }
                            }
                        }
                    },
                    onCancelLibraryRestore = { pendingBackupRestore = null },
                )
            }
        }
    }

    private fun playSongs(controller: MediaController?, songs: List<Song>, selectedSong: Song? = null) {
        if (controller == null || songs.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 && !requestedNotificationsThisRun &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestedNotificationsThisRun = true
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        playbackError = null
        shuffleEngine.load(
            songIds = songs.map(Song::id),
            mode = shuffleEngine.mode,
            currentSongId = selectedSong?.id,
        )
        val queue = shuffleEngine.snapshot().playbackQueue
        val byId = songs.associateBy(Song::id)
        val items = queue.mapNotNull { byId[it]?.toMediaItem() }
        if (items.isEmpty()) return
        currentLibrarySongs = songs
        controller.setMediaItems(items, 0, 0L)
        controller.repeatMode = shuffleEngine.repeatMode.toPlayerRepeatMode()
        controller.prepare()
        controller.play()
        persistPlaybackSession(controller)
    }

    private fun replacePlayerQueue(
        controller: MediaController?,
        songs: List<Song>,
        positionMs: Long,
        useEngineIndex: Boolean = false,
    ) {
        if (controller == null) return
        val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
        val queue = shuffleEngine.snapshot().playbackQueue
        val byId = songs.associateBy(Song::id)
        val items = queue.mapNotNull { byId[it]?.toMediaItem() }
        val startIndex = if (useEngineIndex) {
            shuffleEngine.snapshot().currentIndex
        } else {
            queue.indexOf(currentId).takeIf { it >= 0 } ?: shuffleEngine.snapshot().currentIndex
        }
        if (items.isEmpty() || startIndex !in items.indices) return
        controller.setMediaItems(items, startIndex, positionMs)
        controller.repeatMode = shuffleEngine.repeatMode.toPlayerRepeatMode()
        controller.prepare()
        controller.play()
    }

    private fun restoreSession(saved: SavedPlaybackSession, songs: List<Song>, controller: MediaController) {
        val availableIds = songs.mapTo(mutableSetOf(), Song::id)
        val original = saved.snapshot.originalPlaylist.filter { it in availableIds }
        val queue = saved.snapshot.playbackQueue.filter { it in availableIds }
        val currentId = saved.snapshot.playbackQueue.getOrNull(saved.snapshot.currentIndex)
        val currentIndex = currentId?.let(queue::indexOf)?.takeIf { it >= 0 }
            ?: saved.snapshot.currentIndex.coerceAtMost(queue.lastIndex)
        val snapshot = saved.snapshot.copy(
            originalPlaylist = original,
            playbackQueue = queue,
            currentIndex = if (queue.isEmpty()) -1 else currentIndex.coerceAtLeast(0),
        )
        shuffleEngine.restore(snapshot)
        controller.repeatMode = snapshot.repeatMode.toPlayerRepeatMode()
        if (queue.isEmpty()) return

        val byId = songs.associateBy(Song::id)
        val items = queue.mapNotNull { byId[it]?.toMediaItem() }
        if (items.isEmpty()) return
        controller.setMediaItems(items, snapshot.currentIndex, saved.positionMs)
        controller.prepare()
        if (saved.wasPlaying) controller.play() else controller.pause()
    }

    private fun persistPlaybackSession(controller: MediaController?) {
        val player = controller ?: return
        if (shuffleEngine.totalSongs == 0) return
        lifecycleScope.launch {
            sessionStore.save(
                SavedPlaybackSession(
                    snapshot = shuffleEngine.snapshot(),
                    positionMs = player.currentPosition.coerceAtLeast(0),
                    wasPlaying = player.isPlaying,
                ),
            )
        }
    }

    private fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_OFF
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(TrackTitleNormalizer.normalize(title).ifBlank { title })
                .setArtist(artist)
                .setAlbumTitle(album)
                .apply {
                    if (this@toMediaItem.albumId > 0L) {
                        setArtworkUri(Uri.parse("content://media/external/audio/albumart/${this@toMediaItem.albumId}"))
                    }
                }
                .build(),
        )
        .build()

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        mediaController = null
        super.onDestroy()
    }

    private fun readPlaylistFile(uri: android.net.Uri): String {
        return readTextDocument(uri, 5 * 1024 * 1024, "Playlist file", "5 MB")
    }

    private fun readLyricsFile(uri: android.net.Uri): String =
        readTextDocument(uri, 1024 * 1024, "Lyrics file", "1 MB")

    private fun readLibraryBackup(uri: android.net.Uri): String =
        readTextDocument(
            uri,
            LibraryBackupCodec.MAX_BACKUP_SIZE_BYTES,
            "Library backup",
            "20 MB",
        )

    private fun readEmbeddedId3Lyrics(uri: android.net.Uri): String? {
        val input = contentResolver.openInputStream(uri)
            ?: error("The selected audio file could not be opened.")
        return input.use { stream ->
            val header = ByteArray(10)
            if (readInto(stream, header, 0, header.size) != header.size) return null
            if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() ||
                header[2] != '3'.code.toByte()
            ) {
                return null
            }
            require((6..9).all { header[it].toInt() and 0x80 == 0 }) {
                "The embedded ID3 size field is invalid."
            }
            val size = ((header[6].toInt() and 0x7f) shl 21) or
                ((header[7].toInt() and 0x7f) shl 14) or
                ((header[8].toInt() and 0x7f) shl 7) or
                (header[9].toInt() and 0x7f)
            require(size <= EmbeddedId3LyricsParser.MAX_TAG_SIZE_BYTES) {
                "The embedded ID3 tag is larger than 8 MB."
            }
            val tag = ByteArray(header.size + size)
            header.copyInto(tag)
            require(readInto(stream, tag, header.size, size) == size) {
                "The embedded ID3 tag is incomplete."
            }
            EmbeddedId3LyricsParser.extract(tag)
        }
    }

    private fun readInto(input: InputStream, buffer: ByteArray, offset: Int, length: Int): Int {
        var totalRead = 0
        while (totalRead < length) {
            val count = input.read(buffer, offset + totalRead, length - totalRead)
            if (count < 0) break
            if (count == 0) {
                val nextByte = input.read()
                if (nextByte < 0) break
                buffer[offset + totalRead] = nextByte.toByte()
                totalRead++
            } else {
                totalRead += count
            }
        }
        return totalRead
    }

    private fun readTextDocument(
        uri: android.net.Uri,
        maxBytes: Int,
        description: String,
        sizeLimitLabel: String,
    ): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        contentResolver.openInputStream(uri)?.use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxBytes) { "$description is larger than $sizeLimitLabel." }
                output.write(buffer, 0, count)
            }
        } ?: error("The selected $description could not be opened.")
        return output.toByteArray().toString(StandardCharsets.UTF_8)
    }
}
