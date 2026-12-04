package com.sonicflow.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.provider.MediaStore
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import android.net.Uri
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.sonicflow.music.R
import com.sonicflow.music.MainActivity
import com.sonicflow.music.data.repository.UserLibraryRepository
import com.sonicflow.music.data.repository.MusicRepository
import com.sonicflow.music.data.remote.TrackTitleNormalizer
import com.sonicflow.music.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class MusicPlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private val audioEffectsController = AudioEffectsController()
    private val channelBalanceProcessor = ChannelBalanceProcessor()
    private var pendingAudioEffectsSettings = AudioEffectsSettings()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val catalogExecutor = Executors.newSingleThreadExecutor()
    private val musicRepository by lazy { MusicRepository(applicationContext) }
    @Volatile private var cachedSongs: List<Song>? = null
    private val mediaStoreObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            cachedSongs = null
        }
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val listeningTracker = ListeningTimeTracker()
    private val libraryRepository by lazy { UserLibraryRepository(applicationContext) }
    private val sleepTimer = Runnable {
        mediaSession?.player?.pause()
    }
    private val listeningSampler = object : Runnable {
        override fun run() {
            persistDurations(listeningTracker.sample(SystemClock.elapsedRealtime()))
            mainHandler.postDelayed(this, LISTENING_SAMPLE_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            mediaStoreObserver,
        )
        val player = ExoPlayer.Builder(this, ChannelBalanceRenderersFactory(this, channelBalanceProcessor))
            .build()
            .apply {
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
            }
        player.addListener(
            object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    if (pendingAudioEffectsSettings.enabled) {
                        applyAudioEffects(audioSessionId, pendingAudioEffectsSettings)
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val nowMs = SystemClock.elapsedRealtime()
                    persistDurations(listeningTracker.onTrackChanged(mediaItem?.mediaId?.toLongOrNull(), nowMs))
                    publishWidgetState(player)
                    mediaItem?.mediaId?.toLongOrNull()?.let { songId ->
                        serviceScope.launch {
                            try {
                                libraryRepository.recordPlayback(songId)
                            } catch (error: Exception) {
                                Log.e(TAG, "Could not record playback history.", error)
                            }
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    persistDurations(
                        listeningTracker.onIsPlayingChanged(isPlaying, SystemClock.elapsedRealtime()),
                    )
                    publishWidgetState(player)
                }

                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    publishWidgetState(player)
                }
            },
        )
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(PlaybackNotificationChannel.ID)
            .setChannelName(R.string.playback_notification_channel)
            .build()
            .apply { setSmallIcon(R.drawable.ic_notification_music) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    PlaybackNotificationChannel.ID,
                    getString(R.string.playback_notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = getString(R.string.playback_notification_channel_description)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(false)
                },
            )
        }
        setMediaNotificationProvider(notificationProvider)
        mainHandler.post(listeningSampler)
        mediaSession = MediaLibrarySession.Builder(
            this,
            player,
            object : MediaLibrarySession.Callback {
                override fun onGetLibraryRoot(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<MediaItem>> =
                    Futures.immediateFuture(LibraryResult.ofItem(browsableItem(ROOT_ID, "SonicFlow"), params))

                override fun onGetChildren(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    parentId: String,
                    page: Int,
                    pageSize: Int,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                    if (page < 0 || pageSize <= 0) {
                        return Futures.immediateFuture(
                            LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params),
                        )
                    }
                    if (parentId == ROOT_ID) {
                        return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                listOf(
                                    browsableItem(SONGS_ID, "All songs"),
                                    browsableItem(ALBUMS_ID, "Albums"),
                                ),
                                params,
                            ),
                        )
                    }
                    return mapCatalog { songs ->
                        val children = when {
                            parentId == SONGS_ID -> songs.map(::playableItem)
                            parentId == ALBUMS_ID -> songs
                                .groupBy(Song::albumId)
                                .values
                                .map { albumSongs ->
                                    browsableItem(
                                        albumId(albumSongs.first().albumId),
                                        albumSongs.first().album,
                                        albumSongs.first().artist,
                                    )
                                }
                                .sortedBy { it.mediaMetadata.title.toString().lowercase() }
                            parentId.startsWith(ALBUM_PREFIX) -> {
                                val id = parentId.removePrefix(ALBUM_PREFIX).toLongOrNull()
                                songs.filter { it.albumId == id }.map(::playableItem)
                            }
                            else -> return@mapCatalog LibraryResult.ofError(
                                LibraryResult.RESULT_ERROR_BAD_VALUE,
                                params,
                            )
                        }
                        LibraryResult.ofItemList(children.page(page, pageSize), params)
                    }
                }

                override fun onGetItem(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    mediaId: String,
                ): ListenableFuture<LibraryResult<MediaItem>> {
                    val browsable = when (mediaId) {
                        ROOT_ID -> browsableItem(ROOT_ID, "SonicFlow")
                        SONGS_ID -> browsableItem(SONGS_ID, "All songs")
                        ALBUMS_ID -> browsableItem(ALBUMS_ID, "Albums")
                        else -> null
                    }
                    if (browsable != null) {
                        return Futures.immediateFuture(LibraryResult.ofItem(browsable, null))
                    }
                    return mapCatalog { songs ->
                        if (mediaId.startsWith(ALBUM_PREFIX)) {
                            val albumId = mediaId.removePrefix(ALBUM_PREFIX).toLongOrNull()
                            val album = songs.firstOrNull { it.albumId == albumId }
                            return@mapCatalog if (album == null) {
                                LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                            } else {
                                LibraryResult.ofItem(
                                    browsableItem(mediaId, album.album, album.artist),
                                    null,
                                )
                            }
                        }
                        val id = mediaId.toLongOrNull()
                        val song = songs.firstOrNull { it.id == id }
                        if (song == null) {
                            LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                        } else {
                            LibraryResult.ofItem(playableItem(song), null)
                        }
                    }
                }

                override fun onSearch(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    query: String,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<Void>> =
                    Futures.immediateFuture(LibraryResult.ofVoid(params))

                override fun onGetSearchResult(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    query: String,
                    page: Int,
                    pageSize: Int,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                    if (page < 0 || pageSize <= 0) {
                        return Futures.immediateFuture(
                            LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params),
                        )
                    }
                    val normalizedQuery = query.trim()
                    if (normalizedQuery.isEmpty()) {
                        return Futures.immediateFuture(LibraryResult.ofItemList(emptyList(), params))
                    }
                    return mapCatalog { songs ->
                        val matches = songs.filter { song ->
                            song.title.contains(normalizedQuery, ignoreCase = true) ||
                                song.artist.contains(normalizedQuery, ignoreCase = true) ||
                                song.album.contains(normalizedQuery, ignoreCase = true)
                        }.map(::playableItem)
                        LibraryResult.ofItemList(matches.page(page, pageSize), params)
                    }
                }

                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val availableCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                        .buildUpon()
                        .add(SleepTimerCommand.command)
                        .add(AudioEffectsCommand.command)
                        .add(ChannelBalanceCommand.command)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                        .setAvailableSessionCommands(availableCommands)
                        .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: androidx.media3.session.SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ChannelBalanceCommand.ACTION) {
                        val balance = args.getFloat(ChannelBalanceCommand.BALANCE, Float.NaN)
                        return try {
                            channelBalanceProcessor.setBalance(balance)
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        } catch (error: IllegalArgumentException) {
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                        }
                    }
                    if (customCommand.customAction == AudioEffectsCommand.ACTION) {
                        val bands = args.getIntArray(AudioEffectsCommand.EQUALIZER_BANDS)
                            ?: return Futures.immediateFuture(
                                SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE),
                            )
                        return try {
                            val settings = AudioEffectsSettings(
                                enabled = args.getBoolean(AudioEffectsCommand.ENABLED),
                                equalizerBandsMillibels = bands.toList(),
                                bassBoostStrength = args.getInt(AudioEffectsCommand.BASS_BOOST),
                                virtualizerStrength = args.getInt(AudioEffectsCommand.VIRTUALIZER),
                            )
                            pendingAudioEffectsSettings = settings
                            if (settings.enabled && session.player.audioSessionId > 0) {
                                applyAudioEffects(session.player.audioSessionId, settings)
                            } else {
                                audioEffectsController.apply(session.player.audioSessionId, settings)
                            }
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        } catch (error: Exception) {
                            Log.w(TAG, "Requested audio effect is unavailable.", error)
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                        }
                    }
                    if (customCommand.customAction != SleepTimerCommand.ACTION) {
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                    }
                    val durationMs = args.getLong(SleepTimerCommand.DURATION_MS, -1L)
                    if (durationMs < 0L || durationMs > MAX_SLEEP_TIMER_MS) {
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                    }
                    mainHandler.removeCallbacks(sleepTimer)
                    if (durationMs > 0L) {
                        mainHandler.postDelayed(sleepTimer, durationMs)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            },
        )
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).apply {
                        action = "com.sonicflow.music.OPEN_NOW_PLAYING"
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onDestroy() {
        mainHandler.removeCallbacks(sleepTimer)
        mainHandler.removeCallbacks(listeningSampler)
        contentResolver.unregisterContentObserver(mediaStoreObserver)
        catalogExecutor.shutdown()
        val finalDurations = listeningTracker.flush(SystemClock.elapsedRealtime())
        serviceScope.launch {
            finalDurations.forEach { duration ->
                try {
                    libraryRepository.recordListeningDuration(duration.songId, duration.durationMs)
                } catch (error: Exception) {
                    Log.e(TAG, "Could not save final listening duration.", error)
                }
            }
        }
        mediaSession?.run {
            audioEffectsController.release()
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "MusicPlaybackService"
        const val LISTENING_SAMPLE_INTERVAL_MS = 1_000L
        const val MAX_SLEEP_TIMER_MS = 24 * 60 * 60 * 1_000L
        const val ROOT_ID = "sonicflow-root"
        const val SONGS_ID = "sonicflow-songs"
        const val ALBUMS_ID = "sonicflow-albums"
        const val ALBUM_PREFIX = "album:"
    }

    private fun persistDurations(durations: List<ListeningDuration>) {
        durations.forEach { duration ->
            serviceScope.launch {
                try {
                    libraryRepository.recordListeningDuration(duration.songId, duration.durationMs)
                } catch (error: Exception) {
                    Log.e(TAG, "Could not save listening duration.", error)
                }
            }
        }
    }

    private fun applyAudioEffects(audioSessionId: Int, settings: AudioEffectsSettings) {
        try {
            audioEffectsController.apply(audioSessionId, settings)
        } catch (error: Exception) {
            Log.w(TAG, "Requested audio effect is unavailable.", error)
        }
    }

    private fun publishWidgetState(player: Player) {
        MusicPlayerWidgetProvider.publishPlaybackState(
            this,
            player.mediaMetadata.title,
            player.mediaMetadata.artist,
            player.isPlaying,
        )
    }

    private fun <T> mapCatalog(transform: (List<Song>) -> T): ListenableFuture<T> =
        Futures.transform(
            Futures.submit(
                Callable {
                    cachedSongs ?: synchronized(this) {
                        cachedSongs ?: musicRepository.scanSongs().also { cachedSongs = it }
                    }
                },
                catalogExecutor,
            ),
            transform,
            MoreExecutors.directExecutor(),
        )

    private fun browsableItem(id: String, title: String, subtitle: String? = null): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build(),
            )
            .build()

    private fun playableItem(song: Song): MediaItem =
        MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(TrackTitleNormalizer.normalize(song.title).ifBlank { song.title })
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .apply {
                        if (song.albumId > 0L) {
                            setArtworkUri(Uri.parse("content://media/external/audio/albumart/${song.albumId}"))
                        }
                    }
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build(),
            )
            .build()

    private fun <T> List<T>.page(page: Int, pageSize: Int): List<T> {
        val start = (page.toLong() * pageSize).coerceAtMost(size.toLong()).toInt()
        val end = (start.toLong() + pageSize).coerceAtMost(size.toLong()).toInt()
        return subList(start, end)
    }

    private fun albumId(albumId: Long): String = "$ALBUM_PREFIX$albumId"
}
