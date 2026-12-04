package com.sonicflow.music.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import com.sonicflow.music.ui.components.AlbumArtwork
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sonicflow.music.domain.model.Song
import com.sonicflow.music.domain.shuffle.RepeatMode
import com.sonicflow.music.domain.shuffle.ShuffleMode
import com.sonicflow.music.data.local.database.PlaylistSummary
import com.sonicflow.music.data.local.database.ListeningStatisticsEntity
import com.sonicflow.music.data.local.database.FolderPreferenceEntity
import com.sonicflow.music.ui.screens.HomeScreen
import com.sonicflow.music.ui.screens.LibraryScreen
import com.sonicflow.music.ui.screens.NowPlayingScreen
import com.sonicflow.music.ui.screens.PlaylistsScreen
import com.sonicflow.music.ui.screens.FoldersScreen
import com.sonicflow.music.ui.screens.QueueScreen
import com.sonicflow.music.ui.screens.SettingsScreen
import com.sonicflow.music.ui.screens.LyricsScreen
import com.sonicflow.music.ui.theme.AccentColor
import com.sonicflow.music.ui.theme.AppThemeMode
import com.sonicflow.music.ui.theme.ThemeOptions
import com.sonicflow.music.data.remote.RemoteLyrics
import com.sonicflow.music.data.remote.MusicBrainzRecording
import com.sonicflow.music.domain.library.Id3TagMetadata
import com.sonicflow.music.playback.AudioEffectsSettings

private data class Destination(val route: String, val label: String, val icon: ImageVector)

@Composable
fun SonicFlowApp(
    openNowPlayingRequest: Int,
    songs: List<Song>,
    allScannedSongs: List<Song>,
    folderPreferences: Map<String, FolderPreferenceEntity>,
    favoriteSongIds: Set<Long>,
    recentlyPlayedSongIds: List<Long>,
    mostPlayedSongIds: List<Long>,
    playlists: List<PlaylistSummary>,
    playlistSongIds: Map<Long, List<Long>>,
    listeningStatistics: List<ListeningStatisticsEntity>,
    queueSongs: List<Song>,
    currentQueueIndex: Int,
    artworkRevision: Int,
    onToggleFavorite: (Long) -> Unit,
    onQueueSong: (Song, Boolean) -> Unit,
    onSelectQueueItem: (Long) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onCreatePlaylistWithSongs: (String, List<Long>) -> Unit,
    onUpdateFolderPreference: (String, Boolean?, Boolean?, Boolean?) -> Unit,
    onAddSongToPlaylist: (Long, Long) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onMoveSongInPlaylist: (Long, Long, Int) -> Unit,
    onImportPlaylist: () -> Unit,
    onExportPlaylist: (Long) -> Unit,
    playlistOperationMessage: String?,
    onUpdateSongMetadata: (Long, String, String, String, Int?, Int?) -> Unit,
    onExportMp3Copy: (Song, Id3TagMetadata) -> Unit,
    onChooseAlbumArtwork: (Long) -> Unit,
    musicBrainzLookupSongId: Long?,
    musicBrainzMatch: Pair<Long, MusicBrainzRecording>?,
    musicBrainzMessage: String?,
    onSearchMusicBrainz: (Song) -> Unit,
    onApplyMusicBrainzMatch: (Long, MusicBrainzRecording) -> Unit,
    onDismissMusicBrainzMatch: () -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    loading: Boolean,
    metadataEnrichmentStatus: String?,
    error: String?,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    onPlayAll: () -> Unit,
    onPlayPause: () -> Unit,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentTitle: String,
    currentArtist: String,
    currentAlbumId: Long?,
    currentSongId: Long?,
    currentLyricsText: String,
    currentLyricsSource: String,
    currentLyricsSyncOffsetMs: Long,
    lyricsOperationMessage: String?,
    isLyricsLookupInProgress: Boolean,
    isEmbeddedLyricsReadInProgress: Boolean,
    remoteLyricsPreview: RemoteLyrics?,
    embeddedLyricsPreview: String?,
    onFindOnlineLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onReadEmbeddedLyrics: () -> Unit,
    onSaveLyrics: (Long, String, String) -> Unit,
    onSetLyricsSyncOffset: (Long, Long) -> Unit,
    onAcceptRemoteLyrics: (Long, RemoteLyrics) -> Unit,
    onDismissRemoteLyrics: () -> Unit,
    onAcceptEmbeddedLyrics: () -> Unit,
    onDismissEmbeddedLyrics: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    repeatMode: RepeatMode,
    onCycleRepeatMode: () -> Unit,
    shuffleMode: ShuffleMode,
    shuffleProgress: String,
    onCycleShuffleMode: () -> Unit,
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
    smartShuffleDays: Int,
    onSmartShuffleDaysChange: (Int) -> Unit,
    audioEffects: AudioEffectsSettings,
    audioEffectsStatus: String?,
    channelBalance: Float,
    channelBalanceStatus: String?,
    onAudioEffectsChange: (AudioEffectsSettings) -> Unit,
    onChannelBalanceChange: (Float) -> Unit,
    themeOptions: ThemeOptions,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentChange: (AccentColor) -> Unit,
    backupOperationMessage: String?,
    restoreConfirmationMessage: String?,
    onExportLibraryBackup: () -> Unit,
    onImportLibraryBackup: () -> Unit,
    onConfirmLibraryRestore: () -> Unit,
    onCancelLibraryRestore: () -> Unit,
) {
    val navController = rememberNavController()
    val destinations = listOf(
        Destination("home", "Listen", Icons.Filled.Home),
        Destination("library", "Library", Icons.Filled.LibraryMusic),
        Destination("playlists", "Mixes", Icons.AutoMirrored.Filled.PlaylistPlay),
        Destination("folders", "Folders", Icons.Filled.FolderOpen),
        Destination("settings", "You", Icons.Filled.Settings),
    )
    val libraryTabs = listOf(
        Destination("playlists", "Playlists", Icons.AutoMirrored.Filled.PlaylistPlay),
        Destination("library", "Tracks", Icons.Filled.LibraryMusic),
        Destination("library/albums", "Albums", Icons.Filled.LibraryMusic),
        Destination("library/artists", "Artists", Icons.Filled.LibraryMusic),
        Destination("folders", "Folders", Icons.Filled.FolderOpen),
    )
    val backStack = navController.currentBackStackEntryAsState()
    val currentRoute = backStack.value?.destination?.route
    val selectedLibraryTab = libraryTabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val showLibraryChrome = libraryTabs.any { it.route == currentRoute }
    var showAppMenu by remember { mutableStateOf(false) }
    LaunchedEffect(openNowPlayingRequest) {
        if (openNowPlayingRequest > 0) {
            navController.navigate("now-playing") { launchSingleTop = true }
        }
    }
    val navigateTo: (String) -> Unit = { route ->
        if (route == "home" && currentRoute != "home") {
            val returnedToHome = navController.popBackStack("home", inclusive = false)
            if (!returnedToHome) navController.navigate("home") { launchSingleTop = true }
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val settingsContent: @Composable (String) -> Unit = { page ->
        SettingsScreen(
            page = page,
            themeOptions = themeOptions,
            smartShuffleDays = smartShuffleDays,
            audioEffects = audioEffects,
            audioEffectsStatus = audioEffectsStatus,
            channelBalance = channelBalance,
            channelBalanceStatus = channelBalanceStatus,
            onThemeModeChange = onThemeModeChange,
            onAccentChange = onAccentChange,
            onSmartShuffleDaysChange = onSmartShuffleDaysChange,
            onAudioEffectsChange = onAudioEffectsChange,
            onChannelBalanceChange = onChannelBalanceChange,
            backupOperationMessage = backupOperationMessage,
            restoreConfirmationMessage = restoreConfirmationMessage,
            onExportLibraryBackup = onExportLibraryBackup,
            onImportLibraryBackup = onImportLibraryBackup,
            onConfirmLibraryRestore = onConfirmLibraryRestore,
            onCancelLibraryRestore = onCancelLibraryRestore,
            onNavigateCategory = { category -> navController.navigate("settings/$category") },
            onBack = { navController.popBackStack() },
        )
    }
    val libraryContent: @Composable (String) -> Unit = { section ->
        LibraryScreen(
            songs = songs,
            favoriteSongIds = favoriteSongIds,
            recentlyPlayedSongIds = recentlyPlayedSongIds,
            mostPlayedSongIds = mostPlayedSongIds,
            onToggleFavorite = onToggleFavorite,
            loading = loading,
            metadataEnrichmentStatus = metadataEnrichmentStatus,
            hasAudioPermission = hasAudioPermission,
            onRequestAudioPermission = onRequestAudioPermission,
            onRefresh = onRefresh,
            onPlaySong = onPlaySong,
            onPlaySongs = onPlaySongs,
            onQueueSong = onQueueSong,
            artworkRevision = artworkRevision,
            onUpdateSongMetadata = onUpdateSongMetadata,
            onExportMp3Copy = onExportMp3Copy,
            onChooseAlbumArtwork = onChooseAlbumArtwork,
            musicBrainzLookupSongId = musicBrainzLookupSongId,
            musicBrainzMatch = musicBrainzMatch,
            musicBrainzMessage = musicBrainzMessage,
            onSearchMusicBrainz = onSearchMusicBrainz,
            onApplyMusicBrainzMatch = onApplyMusicBrainzMatch,
            onDismissMusicBrainzMatch = onDismissMusicBrainzMatch,
            onPlayAll = onPlayAll,
            onCycleShuffleMode = onCycleShuffleMode,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            onPlayPause = onPlayPause,
            initialSection = section,
            simplifiedPresentation = true,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expandedLayout = maxWidth >= 720.dp
        Scaffold(
        topBar = {
            if (showLibraryChrome) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 22.dp, end = 8.dp, top = 7.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Music", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Box(Modifier.weight(1f))
                        IconButton(onClick = { navigateTo("library") }) {
                            Icon(Icons.Filled.Search, "Search music")
                        }
                        Box {
                            IconButton(onClick = { showAppMenu = true }) {
                                Icon(Icons.Filled.MoreVert, "More options")
                            }
                            DropdownMenu(expanded = showAppMenu, onDismissRequest = { showAppMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rescan music") },
                                    onClick = {
                                        showAppMenu = false
                                        if (hasAudioPermission) onRefresh() else onRequestAudioPermission()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = {
                                        showAppMenu = false
                                        navigateTo("settings")
                                    },
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        libraryTabs.forEachIndexed { index, tab ->
                            val selected = index == selectedLibraryTab
                            Column(
                                Modifier.selectable(selected = selected, role = Role.Tab) { navigateTo(tab.route) }
                                    .padding(horizontal = 13.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    tab.label,
                                    style = if (selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (selected) {
                                    Box(Modifier.size(width = 24.dp, height = 3.dp).background(MaterialTheme.colorScheme.primary))
                                } else {
                                    Spacer(Modifier.size(width = 24.dp, height = 3.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                AnimatedVisibility(
                    visible = currentTitle.isNotBlank() && currentRoute != "now-playing",
                    enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
                ) {
                    Surface(
                        onClick = { navController.navigate("now-playing") { launchSingleTop = true } },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Column {
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 3.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtwork(currentAlbumId, currentTitle, Modifier.size(38.dp), artworkRevision)
                                Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(1.dp)) {
                                    Text(currentTitle, maxLines = 1, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text(currentArtist, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { navController.navigate("queue") { launchSingleTop = true } }, modifier = Modifier.size(38.dp)) { Icon(Icons.AutoMirrored.Filled.QueueMusic, "Open queue", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                                IconButton(onClick = onPlayPause, modifier = Modifier.size(38.dp)) {
                                    if (isBuffering) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    else Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "Pause" else "Play", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                }
                                IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) { Icon(Icons.Filled.SkipNext, "Next track", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                            }
                            }
                            val progress = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (expandedLayout) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.background) {
                    destinations.forEach { destination ->
                        NavigationRailItem(
                            selected = currentRoute == destination.route ||
                                (destination.route == "settings" && currentRoute?.startsWith("settings/") == true),
                            onClick = { navigateTo(destination.route) },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                NavHost(
                    navController = navController,
                    startDestination = "library",
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxSize(),
                    enterTransition = { fadeIn(tween(240)) + slideInVertically(tween(280)) { it / 28 } },
                    exitTransition = { fadeOut(tween(170)) + slideOutVertically(tween(190)) { -it / 32 } },
                    popEnterTransition = { fadeIn(tween(240)) + slideInVertically(tween(280)) { -it / 28 } },
                    popExitTransition = { fadeOut(tween(170)) + slideOutVertically(tween(190)) { it / 32 } },
                ) {
            composable("home") {
                HomeScreen(
                    songs = songs,
                    favoriteSongIds = favoriteSongIds,
                    recentlyPlayedSongIds = recentlyPlayedSongIds,
                    listeningStatistics = listeningStatistics,
                    onToggleFavorite = onToggleFavorite,
                    loading = loading,
                    error = error,
                    hasAudioPermission = hasAudioPermission,
                    onRequestAudioPermission = onRequestAudioPermission,
                    onRefresh = onRefresh,
                    onPlaySong = onPlaySong,
                    onPlaySongs = onPlaySongs,
                    onPlayAll = onPlayAll,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onPlayPause = onPlayPause,
                    artworkRevision = artworkRevision,
                    onOpenLibrary = { navController.navigate("library") { launchSingleTop = true } },
                    onOpenPlaylists = { navController.navigate("playlists") { launchSingleTop = true } },
                    onOpenFolders = { navController.navigate("folders") { launchSingleTop = true } },
                )
            }
            composable("library") {
                libraryContent("Songs")
            }
            composable("library/albums") {
                libraryContent("Albums")
            }
            composable("library/artists") {
                libraryContent("Artists")
            }
            composable("settings") {
                settingsContent("overview")
            }
            composable("settings/{page}") { entry ->
                settingsContent(entry.arguments?.getString("page") ?: "about")
            }
            composable("playlists") {
                PlaylistsScreen(
                    playlists = playlists,
                    songs = allScannedSongs,
                    playlistSongIds = playlistSongIds,
                    onCreatePlaylist = onCreatePlaylist,
                    onAddSong = onAddSongToPlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onRemoveSong = onRemoveSongFromPlaylist,
                    onMoveSong = onMoveSongInPlaylist,
                    onImportPlaylist = onImportPlaylist,
                    onExportPlaylist = onExportPlaylist,
                    operationMessage = playlistOperationMessage,
                    onPlayPlaylist = onPlayPlaylist,
                    artworkRevision = artworkRevision,
                    simplifiedPresentation = true,
                )
            }
            composable("folders") {
                FoldersScreen(
                    songs = allScannedSongs,
                    folderPreferences = folderPreferences,
                    onUpdateFolderPreference = onUpdateFolderPreference,
                    onCreatePlaylist = onCreatePlaylistWithSongs,
                    onPlaySongs = onPlaySongs,
                    onPlaySong = onPlaySong,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onPlayPause = onPlayPause,
                    simplifiedPresentation = true,
                )
            }
            composable("queue") {
                QueueScreen(
                    songs = queueSongs,
                    currentIndex = currentQueueIndex,
                    onSelect = onSelectQueueItem,
                    onMove = onMoveQueueItem,
                    onRemove = onRemoveQueueItem,
                )
            }
            composable("now-playing") {
                NowPlayingScreen(
                    title = currentTitle,
                    artist = currentArtist,
                    albumId = currentAlbumId,
                    isFavorite = currentSongId?.let { it in favoriteSongIds } == true,
                    onToggleFavorite = { currentSongId?.let(onToggleFavorite) },
                    onOpenQueue = { navController.navigate("queue") },
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    repeatMode = repeatMode,
                    onCycleRepeatMode = onCycleRepeatMode,
                    onCycleShuffleMode = onCycleShuffleMode,
                    shuffleMode = shuffleMode,
                    shuffleProgress = shuffleProgress,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    onSeek = onSeek,
                    playbackSpeed = playbackSpeed,
                    onPlaybackSpeedChange = onPlaybackSpeedChange,
                    playbackPitch = playbackPitch,
                    onPlaybackPitchChange = onPlaybackPitchChange,
                    onPlaybackParametersChangeFinished = onPlaybackParametersChangeFinished,
                    sleepTimerMinutes = sleepTimerMinutes,
                    onSetSleepTimerMinutes = onSetSleepTimerMinutes,
                    onOpenLyrics = { navController.navigate("lyrics") },
                    onBack = { navController.popBackStack() },
                    artworkRevision = artworkRevision,
                )
            }
            composable("lyrics") {
                LyricsScreen(
                    title = currentTitle,
                    artist = currentArtist,
                    albumId = currentAlbumId,
                    artworkRevision = artworkRevision,
                    songId = currentSongId,
                    currentPositionMs = currentPositionMs,
                    lyricsText = currentLyricsText,
                    lyricsSource = currentLyricsSource,
                    syncOffsetMs = currentLyricsSyncOffsetMs,
                    operationMessage = lyricsOperationMessage,
                    canImport = currentSongId != null,
                    isLookingUp = isLyricsLookupInProgress,
                    isReadingEmbedded = isEmbeddedLyricsReadInProgress,
                    remoteLookup = remoteLyricsPreview,
                    embeddedLyricsPreview = embeddedLyricsPreview,
                    onFindOnline = onFindOnlineLyrics,
                    onImportLyrics = onImportLyrics,
                    onReadEmbedded = onReadEmbeddedLyrics,
                    onSaveLyrics = onSaveLyrics,
                    onSetSyncOffset = onSetLyricsSyncOffset,
                    onAcceptRemote = onAcceptRemoteLyrics,
                    onDismissRemote = onDismissRemoteLyrics,
                    onAcceptEmbedded = onAcceptEmbeddedLyrics,
                    onDismissEmbedded = onDismissEmbeddedLyrics,
                    onBack = { navController.popBackStack() },
                )
            }
                }
            }
        }
    }
}
}
