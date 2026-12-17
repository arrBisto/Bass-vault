package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.audio.DjBoothEngine
import com.example.data.model.Track
import com.example.ui.components.FrostedMiniPlayerBar
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.DjBoothScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.MainHubScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.screens.TagEditorDialog
import com.example.ui.theme.BassVaultTheme
import com.example.ui.theme.NeonThemePalette
import com.example.ui.theme.OledBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.BassVaultViewModel

object BassVaultRoutes {
    const val HUB = "hub"
    const val SONGS = "songs"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val PLAYLISTS = "playlists"
    const val NOW_PLAYING = "now_playing"
    const val EQUALIZER = "equalizer"
    const val DJ_BOOTH = "dj_booth"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {

    private lateinit var djBoothEngine: DjBoothEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        val app = application as BassVaultApp
        djBoothEngine = DjBoothEngine(this) {
            app.playbackCoordinator.pauseIfPlaying()
        }

        setContent {
            BassVaultRoot(djBoothEngine = djBoothEngine)
        }
    }

    override fun onDestroy() {
        djBoothEngine.release()
        super.onDestroy()
    }
}

@Composable
private fun BassVaultRoot(
    djBoothEngine: DjBoothEngine,
    viewModel: BassVaultViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val visualFrame by viewModel.fftVisualFrame.collectAsStateWithLifecycle()
    val activeDevice by viewModel.activeOutputDevice.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val filteredSongs by viewModel.filteredSongs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val customPresets by viewModel.customEqPresets.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val djState by djBoothEngine.state.collectAsStateWithLifecycle()
    val pendingWritePerm by viewModel.pendingWritePermission.collectAsStateWithLifecycle()

    var editingTrack by remember { mutableStateOf<Track?>(null) }

    // Keep DJ engine synced with crossfade & sensitivity settings
    LaunchedEffect(settings.crossfadeSeconds, settings.bpmSyncSensitivity) {
        djBoothEngine.updatePreferences(settings.crossfadeSeconds, settings.bpmSyncSensitivity)
    }

    // Audio Storage Permission State
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasAudioPermission = grants[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            viewModel.scanLibrary()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.addMusicFolderUri(treeUri.toString())
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val mediaWriteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completePendingTagWrite(result.resultCode == android.app.Activity.RESULT_OK)
    }

    LaunchedEffect(pendingWritePerm) {
        pendingWritePerm?.let { (sender, _) ->
            mediaWriteRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    LaunchedEffect(Unit) {
        if (hasAudioPermission || settings.selectedFolderUris.isNotEmpty()) {
            viewModel.scanLibrary()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.statusMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val neonPalette = remember(settings.tabColors) {
        NeonThemePalette(
            songsColor = Color(settings.tabColors.songsArgb),
            albumsColor = Color(settings.tabColors.albumsArgb),
            artistsColor = Color(settings.tabColors.artistsArgb),
            playlistsColor = Color(settings.tabColors.playlistsArgb),
            djBoothColor = Color(settings.tabColors.djBoothArgb),
            settingsColor = Color(settings.tabColors.settingsArgb)
        )
    }

    val requestAudioPerms: () -> Unit = {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    val persistentMiniPlayer: @Composable () -> Unit = {
        val cur = playbackState.currentTrack
        FrostedMiniPlayerBar(
            title = cur?.title ?: if (allTracks.isNotEmpty()) allTracks.first().title else "Tap Songs to Play",
            artistAndFormat = cur?.let { "${it.artist} • ${it.format.label}" } ?: "High-Res 144Hz Engine",
            bpm = cur?.bpm ?: 0,
            isPlaying = playbackState.isPlaying,
            artworkUri = cur?.artworkUri,
            leftGlow = neonPalette.songsColor,
            rightGlow = neonPalette.albumsColor,
            pulsate = settings.tabGlowPulsating,
            onOpenNowPlaying = {
                if (cur == null && allTracks.isNotEmpty()) {
                    viewModel.playTracks(allTracks, 0)
                }
                navController.navigate(BassVaultRoutes.NOW_PLAYING)
            },
            onTogglePlayPause = {
                if (cur == null && allTracks.isNotEmpty()) {
                    viewModel.playTracks(allTracks, 0)
                } else {
                    viewModel.playbackCoordinator.togglePlayPause()
                }
            },
            onNext = { viewModel.playbackCoordinator.skipNext() },
            onOpenEq = { navController.navigate(BassVaultRoutes.EQUALIZER) }
        )
    }

    BassVaultTheme(palette = neonPalette) {
        Scaffold(
            containerColor = OledBlack,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Color(0xFF141B29),
                        contentColor = TextPrimary,
                        actionColor = neonPalette.songsColor
                    )
                }
            }
        ) { _ ->
            // Screens handle statusBarsPadding & navigationBarsPadding edge-to-edge cleanly
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = BassVaultRoutes.HUB,
                    enterTransition = {
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up, tween(240))
                    },
                    exitTransition = {
                        slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Down, tween(220))
                    }
                ) {
                    composable(BassVaultRoutes.HUB) {
                        MainHubScreen(
                            songsCount = allTracks.size,
                            albumsCount = albums.size,
                            artistsCount = artists.size,
                            playlistsCount = playlists.size,
                            frameRateHz = settings.frameRateHz,
                            pulsatingGlow = settings.tabGlowPulsating,
                            hasAudioPermission = hasAudioPermission || settings.selectedFolderUris.isNotEmpty(),
                            isScanning = isScanning,
                            onRequestPermission = requestAudioPerms,
                            onPickFolder = { folderPickerLauncher.launch(null) },
                            onRescan = { viewModel.scanLibrary() },
                            onOpenSongs = { navController.navigate(BassVaultRoutes.SONGS) },
                            onOpenAlbums = { navController.navigate(BassVaultRoutes.ALBUMS) },
                            onOpenArtists = { navController.navigate(BassVaultRoutes.ARTISTS) },
                            onOpenPlaylists = { navController.navigate(BassVaultRoutes.PLAYLISTS) },
                            onOpenDjBooth = {
                                if (djState.djQueue.isEmpty() && allTracks.isNotEmpty()) {
                                    djBoothEngine.setDjQueue(allTracks.take(12))
                                }
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onOpenSettings = { navController.navigate(BassVaultRoutes.SETTINGS) },
                            bottomMiniPlayer = persistentMiniPlayer
                        )
                    }

                    composable(BassVaultRoutes.SONGS) {
                        SongsScreen(
                            tracks = filteredSongs,
                            currentTrackUri = playbackState.currentTrack?.uriString,
                            searchQuery = searchQuery,
                            sortOrder = sortOrder,
                            playlists = playlists,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onSortOrderChange = viewModel::setSortOrder,
                            onBack = { navController.popBackStack() },
                            onPlayTrack = { list, idx -> viewModel.playTracks(list, idx) },
                            onPlayNext = viewModel::playNextInQueue,
                            onAddToQueue = viewModel::addToQueue,
                            onSendToDjBooth = { track, isDeckA ->
                                djBoothEngine.loadTrackToDeck(track, isDeckA)
                                djBoothEngine.addToDjQueue(track)
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onEditTags = { editingTrack = it },
                            bottomMiniPlayer = persistentMiniPlayer
                        )
                    }

                    composable(BassVaultRoutes.ALBUMS) {
                        AlbumsScreen(
                            albums = albums,
                            currentTrackUri = playbackState.currentTrack?.uriString,
                            playlists = playlists,
                            onBack = { navController.popBackStack() },
                            onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                            onPlayNext = viewModel::playNextInQueue,
                            onAddToQueue = viewModel::addToQueue,
                            onSendToDjBooth = { track, isDeckA ->
                                djBoothEngine.loadTrackToDeck(track, isDeckA)
                                djBoothEngine.addToDjQueue(track)
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onEditTags = { editingTrack = it },
                            bottomMiniPlayer = persistentMiniPlayer
                        )
                    }

                    composable(BassVaultRoutes.ARTISTS) {
                        ArtistsScreen(
                            artists = artists,
                            currentTrackUri = playbackState.currentTrack?.uriString,
                            playlists = playlists,
                            onBack = { navController.popBackStack() },
                            onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                            onPlayNext = viewModel::playNextInQueue,
                            onAddToQueue = viewModel::addToQueue,
                            onSendToDjBooth = { track, isDeckA ->
                                djBoothEngine.loadTrackToDeck(track, isDeckA)
                                djBoothEngine.addToDjQueue(track)
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onEditTags = { editingTrack = it },
                            bottomMiniPlayer = persistentMiniPlayer
                        )
                    }

                    composable(BassVaultRoutes.PLAYLISTS) {
                        PlaylistsScreen(
                            playlists = playlists,
                            currentTrackUri = playbackState.currentTrack?.uriString,
                            onBack = { navController.popBackStack() },
                            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                            onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                            onPlayNext = viewModel::playNextInQueue,
                            onAddToQueue = viewModel::addToQueue,
                            onSendToDjBooth = { track, isDeckA ->
                                djBoothEngine.loadTrackToDeck(track, isDeckA)
                                djBoothEngine.addToDjQueue(track)
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onSendPlaylistToDjQueue = { list ->
                                djBoothEngine.setDjQueue(list)
                                navController.navigate(BassVaultRoutes.DJ_BOOTH)
                            },
                            onEditTags = { editingTrack = it },
                            bottomMiniPlayer = persistentMiniPlayer
                        )
                    }

                    composable(BassVaultRoutes.NOW_PLAYING) {
                        NowPlayingScreen(
                            playbackState = playbackState,
                            visualFrame = visualFrame,
                            settings = settings,
                            onCollapse = { navController.popBackStack() },
                            onTogglePlayPause = { viewModel.playbackCoordinator.togglePlayPause() },
                            onNext = { viewModel.playbackCoordinator.skipNext() },
                            onPrevious = { viewModel.playbackCoordinator.skipPrevious() },
                            onSeekTo = { pos -> viewModel.playbackCoordinator.seekTo(pos) },
                            onToggleShuffle = { viewModel.playbackCoordinator.toggleShuffle() },
                            onCycleRepeat = { viewModel.playbackCoordinator.cycleRepeatMode() },
                            onSelectVisualiser = viewModel::setActiveVisualiser,
                            onOpenEq = { navController.navigate(BassVaultRoutes.EQUALIZER) },
                            onEditTags = { editingTrack = it }
                        )
                    }

                    composable(BassVaultRoutes.EQUALIZER) {
                        EqualizerScreen(
                            activeDeviceType = activeDevice,
                            profile = viewModel.activeEqProfile(settings, activeDevice),
                            customPresets = customPresets,
                            onBack = { navController.popBackStack() },
                            onProfileChange = { updated -> viewModel.updateActiveEqProfile(activeDevice, updated) },
                            onSaveCustomPreset = viewModel::saveCustomEqPreset
                        )
                    }

                    composable(BassVaultRoutes.DJ_BOOTH) {
                        DjBoothScreen(
                            djState = djState,
                            libraryTracks = allTracks,
                            crossfadeSeconds = settings.crossfadeSeconds,
                            frameRateHz = settings.frameRateHz,
                            onBack = { navController.popBackStack() },
                            onToggleDeckPlay = djBoothEngine::toggleDeckPlay,
                            onLoadTrackToDeck = djBoothEngine::loadTrackToDeck,
                            onAddToDjQueue = djBoothEngine::addToDjQueue,
                            onCrossfaderChange = djBoothEngine::setCrossfader,
                            onTempoChange = djBoothEngine::setDeckTempo,
                            onSyncBpm = djBoothEngine::syncDeckBpm,
                            onToggleAutoMix = djBoothEngine::setAutoMixEnabled,
                            onTriggerAutoMixNow = djBoothEngine::triggerManualAutoMixTransition,
                            onMagicSort = djBoothEngine::magicSortQueue,
                            onToggleEqKill = djBoothEngine::toggleEqKill,
                            onNudgeBeatGrid = djBoothEngine::nudgeBeatGrid,
                            onSetCuePoint = djBoothEngine::setCuePoint,
                            onJumpToCue = djBoothEngine::jumpToCueAndPreview
                        )
                    }

                    composable(BassVaultRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onOpenEq = { navController.navigate(BassVaultRoutes.EQUALIZER) },
                            onAddFolder = { folderPickerLauncher.launch(null) },
                            onRemoveFolder = viewModel::removeMusicFolderUri,
                            onRescanLibrary = viewModel::scanLibrary,
                            onUpdateTabColors = viewModel::updateTabColors,
                            onSetTabGlowPulsating = viewModel::setTabGlowPulsating,
                            onUpdateVisualiserPalette = viewModel::updateVisualiserPalette,
                            onSetFrameRateHz = viewModel::setFrameRateHz,
                            onSetStrobeIntensity = viewModel::setStrobeIntensity,
                            onSetCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                            onSetBpmSyncSensitivity = viewModel::setBpmSyncSensitivity,
                            onSetGaplessPlayback = viewModel::setGaplessPlayback,
                            onExportBackup = { exportBackupLauncher.launch("bass_vault_backup.json") },
                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                        )
                    }
                }
            }
        }
    }

    editingTrack?.let { target ->
        TagEditorDialog(
            track = target,
            accent = neonPalette.songsColor,
            onDismiss = { editingTrack = null },
            onSave = { draft ->
                viewModel.saveTrackTags(target, draft)
                editingTrack = null
            }
        )
    }
}
