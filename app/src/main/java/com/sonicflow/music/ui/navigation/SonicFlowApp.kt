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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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

private fun navItemSelected(route: String, current: String?): Boolean = when (route) {
    "library" -> current == "library" || current == "library/albums" || current == "library/artists"
    "settings" -> current == "settings" || current?.startsWith("settings/") == true
    else -> current == route
}

@Composable
private fun FloatingNavBar(
    destinations: List<Destination>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(32.dp),
        tonalElevation = 3.dp,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { dest ->
                val selected = navItemSelected(dest.route, currentRoute)
                val weight by animateFloatAsState(if (selected) 1.7f else 1f, tween(320), label = "navWeight")
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    tween(260), label = "navBg",
                )
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(260), label = "navFg",
                )
                Row(
                    Modifier
                        .weight(weight)
                        .clip(RoundedCornerShape(22.dp))
                        .background(bg)
                        .selectable(selected = selected, role = Role.Tab) { onNavigate(dest.route) }
                        .padding(vertical = 13.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(dest.icon, dest.label, tint = fg, modifier = Modifier.size(22.dp))
                    AnimatedVisibility(visible = selected) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.size(7.dp))
                            Text(
                                dest.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
        if (route != currentRoute) {
            // If the destination is already on the back stack (e.g. the start destination
            // "library", or "home"), return to it directly. popUpTo+restoreState does NOT
            // reliably return to the graph's start destination, which left the Library tab
            // unresponsive. Otherwise navigate fresh, collapsing onto the start destination.
            val poppedToExisting = navController.popBackStack(route, inclusive = false)
            if (!poppedToExisting) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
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
                        Text("Music", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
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
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        libraryTabs.forEachIndexed { index, tab ->
                            val selected = index == selectedLibraryTab
                            val pillBg by animateColorAsState(
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                tween(240), label = "tabBg",
                            )
                            val pillFg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(pillBg)
                                    .selectable(selected = selected, role = Role.Tab) { navigateTo(tab.route) }
                                    .padding(horizontal = 18.dp, vertical = 11.dp),
                            ) {
                                Text(
                                    tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = pillFg,
                                )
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
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 3.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Column {
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtwork(currentAlbumId, currentTitle, Modifier.size(48.dp), artworkRevision)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(currentTitle, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(currentArtist, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(onClick = onPlayPause, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBuffering) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        else Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "Pause" else "Play", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                                    }
                                }
                                IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) { Icon(Icons.Filled.SkipNext, "Next track", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp)) }
                            }
                            }
                            val progress = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                            Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .20f)))
                                Box(Modifier.fillMaxWidth(progress).height(3.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }
                if (!expandedLayout && currentRoute != "now-playing" && currentRoute != "lyrics") {
                    FloatingNavBar(
                        destinations = destinations,
                        currentRoute = currentRoute,
                        onNavigate = navigateTo,
                    )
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
