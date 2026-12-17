package com.example.ui.viewmodel

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BassVaultApp
import com.example.audio.AudioVisualFrame
import com.example.audio.PlaybackUiState
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.model.AlbumGroup
import com.example.data.model.AppSettings
import com.example.data.model.ArtistGroup
import com.example.data.model.AudioOutputDeviceType
import com.example.data.model.AudioTagDraft
import com.example.data.model.BackupPlaylistEntry
import com.example.data.model.BassVaultBackup
import com.example.data.model.EqProfile
import com.example.data.model.PlaylistSummary
import com.example.data.model.SongSortOrder
import com.example.data.model.TabColorSettings
import com.example.data.model.Track
import com.example.data.model.VisualiserPalette
import com.example.data.model.VisualiserStyle
import com.example.data.tags.AudioTagEditor
import com.example.data.tags.TagWriteResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BassVaultViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BassVaultApp
    private val settingsRepo = app.settingsRepository
    private val scannerRepo = app.scannerRepository
    private val playlistDao = app.database.playlistDao()
    private val eqPresetDao = app.database.eqPresetDao()
    private val dspEngine = app.dspEngine
    val playbackCoordinator = app.playbackCoordinator
    val fftVisualFrame: StateFlow<AudioVisualFrame> = app.fftAudioProcessor.visualFrame

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val backupAdapter = moshi.adapter(BassVaultBackup::class.java)

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val playbackState: StateFlow<PlaybackUiState> = playbackCoordinator.state

    val activeOutputDevice: StateFlow<AudioOutputDeviceType> = dspEngine.activeDeviceType

    val allTracks: StateFlow<List<Track>> = scannerRepo.tracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SongSortOrder.TITLE)
    val sortOrder: StateFlow<SongSortOrder> = _sortOrder.asStateFlow()

    val filteredSongs: StateFlow<List<Track>> = combine(allTracks, _searchQuery, _sortOrder) { tracks, query, sort ->
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) tracks else {
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.genre.lowercase().contains(q)
            }
        }
        when (sort) {
            SongSortOrder.TITLE -> matched.sortedBy { it.title.lowercase() }
            SongSortOrder.ARTIST -> matched.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.trackNumber }))
            SongSortOrder.ALBUM -> matched.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }))
            SongSortOrder.BPM -> matched.sortedByDescending { it.bpm }
            SongSortOrder.DURATION -> matched.sortedByDescending { it.durationMs }
            SongSortOrder.RECENT -> matched.sortedByDescending { it.dateAddedSec }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = allTracks.map { tracks ->
        tracks.groupBy { it.album }
            .map { (albumName, albumTracks) ->
                val sorted = albumTracks.sortedBy { it.trackNumber }
                AlbumGroup(
                    id = albumName,
                    name = albumName,
                    artist = sorted.firstOrNull()?.artist ?: "Unknown Artist",
                    artworkUri = sorted.firstNotNullOfOrNull { it.artworkUri },
                    tracks = sorted
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = allTracks.map { tracks ->
        tracks.groupBy { it.artist }
            .map { (artistName, artistTracks) ->
                ArtistGroup(
                    name = artistName,
                    albumCount = artistTracks.map { it.album }.distinct().size,
                    artworkUri = artistTracks.firstNotNullOfOrNull { it.artworkUri },
                    tracks = artistTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = playlistDao.observePlaylists().map { relations ->
        relations.map { rel ->
            PlaylistSummary(
                id = rel.playlist.playlistId,
                name = rel.playlist.name,
                tracks = rel.tracks.map { it.toDomain() }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customEqPresets: StateFlow<List<EqProfile>> = eqPresetDao.observePresets().map { list ->
        list.map { it.toDomain() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    private val _pendingWritePermission = MutableStateFlow<Pair<IntentSender, Pair<Track, AudioTagDraft>>?>(null)
    val pendingWritePermission: StateFlow<Pair<IntentSender, Pair<Track, AudioTagDraft>>?> = _pendingWritePermission.asStateFlow()

    init {
        playbackCoordinator.connect()
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setSortOrder(order: SongSortOrder) {
        _sortOrder.value = order
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val folders = settings.value.selectedFolderUris
                val count = scannerRepo.scanLibrary(folders)
                _statusMessage.tryEmit("Indexed $count audio tracks")
                // Analyze waveform & BPM for unanalyzed tracks in background
                launch { scannerRepo.analyzeUnprocessedTracks(limit = 40) }
            } catch (t: Throwable) {
                _statusMessage.tryEmit("Scan error: ${t.message ?: "Unknown"}")
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun addMusicFolderUri(uriString: String) {
        viewModelScope.launch {
            settingsRepo.addMusicFolderUri(uriString)
            scanLibrary()
        }
    }

    fun removeMusicFolderUri(uriString: String) {
        viewModelScope.launch {
            settingsRepo.removeMusicFolderUri(uriString)
            scanLibrary()
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        playbackCoordinator.playTracks(tracks, startIndex)
    }

    fun playNextInQueue(track: Track) {
        playbackCoordinator.playNextInQueue(track)
        _statusMessage.tryEmit("Queued next: ${track.title}")
    }

    fun addToQueue(track: Track) {
        playbackCoordinator.addToQueue(track)
        _statusMessage.tryEmit("Added to queue: ${track.title}")
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = playlistDao.insertPlaylist(PlaylistEntity(name = clean))
            if (initialTrack != null) {
                playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(id, initialTrack.uriString, 0))
            }
            _statusMessage.tryEmit("Playlist \"$clean\" created")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            val nextPos = playlistDao.nextPosition(playlistId)
            playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId, track.uriString, nextPos))
            _statusMessage.tryEmit("Added to playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, uriString: String) {
        viewModelScope.launch {
            playlistDao.removeTrackFromPlaylist(playlistId, uriString)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    fun saveTrackTags(track: Track, draft: AudioTagDraft) {
        viewModelScope.launch {
            when (val result = AudioTagEditor.writeTags(app, track, draft)) {
                is TagWriteResult.Success -> {
                    scannerRepo.updateTrackMetadataInCache(track, draft, result.updatedArtworkPath)
                    val updatedTrack = track.copy(
                        title = draft.title.ifBlank { track.title },
                        artist = draft.artist.ifBlank { track.artist },
                        album = draft.album.ifBlank { track.album },
                        trackNumber = draft.trackNumber.toIntOrNull() ?: track.trackNumber,
                        genre = draft.genre.ifBlank { track.genre },
                        artworkUri = result.updatedArtworkPath ?: track.artworkUri
                    )
                    playbackCoordinator.refreshTrackInQueue(updatedTrack)
                    _statusMessage.tryEmit("Tags & artwork saved to ${track.format.label}")
                }
                is TagWriteResult.NeedsWritePermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pi = MediaStore.createWriteRequest(app.contentResolver, listOf(result.uri))
                        _pendingWritePermission.value = pi.intentSender to (track to draft)
                    } else {
                        _statusMessage.tryEmit("Write permission denied for ${track.displayName}")
                    }
                }
                is TagWriteResult.Failure -> {
                    _statusMessage.tryEmit(result.reason)
                }
            }
        }
    }

    fun completePendingTagWrite(granted: Boolean) {
        val pending = _pendingWritePermission.value
        _pendingWritePermission.value = null
        if (granted && pending != null) {
            saveTrackTags(pending.second.first, pending.second.second)
        } else if (!granted) {
            _statusMessage.tryEmit("File write permission cancelled")
        }
    }

    // EQ & DSP Controls
    fun activeEqProfile(appSettings: AppSettings, deviceType: AudioOutputDeviceType): EqProfile =
        when (deviceType) {
            AudioOutputDeviceType.SPEAKER -> appSettings.speakerProfile
            AudioOutputDeviceType.WIRED_DAC -> appSettings.wiredProfile
            AudioOutputDeviceType.BLUETOOTH -> appSettings.bluetoothProfile
        }

    fun updateActiveEqProfile(deviceType: AudioOutputDeviceType, profile: EqProfile) {
        dspEngine.applyProfile(profile)
        viewModelScope.launch {
            settingsRepo.updateEqProfile(deviceType, profile)
        }
    }

    fun saveCustomEqPreset(profile: EqProfile) {
        viewModelScope.launch {
            eqPresetDao.upsertPreset(CustomEqPresetEntity.fromDomain(profile))
            _statusMessage.tryEmit("Preset \"${profile.name}\" saved")
        }
    }

    fun deleteCustomEqPreset(name: String) {
        viewModelScope.launch {
            eqPresetDao.deletePreset(name)
        }
    }

    // Settings & Customisation Controls
    fun setActiveVisualiser(style: VisualiserStyle) {
        viewModelScope.launch { settingsRepo.setActiveVisualiser(style) }
    }

    fun setFrameRateHz(hz: Int) {
        viewModelScope.launch { settingsRepo.setFrameRateHz(hz) }
    }

    fun setStrobeIntensity(intensity: Float) {
        viewModelScope.launch { settingsRepo.setStrobeIntensity(intensity) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.setCrossfadeSeconds(seconds) }
    }

    fun setBpmSyncSensitivity(value: Float) {
        viewModelScope.launch { settingsRepo.setBpmSyncSensitivity(value) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGaplessPlayback(enabled) }
    }

    fun updateTabColors(tabColors: TabColorSettings) {
        viewModelScope.launch { settingsRepo.updateTabColors(tabColors) }
    }

    fun setTabGlowPulsating(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setTabGlowPulsating(enabled) }
    }

    fun updateVisualiserPalette(style: VisualiserStyle, palette: VisualiserPalette) {
        viewModelScope.launch { settingsRepo.updateVisualiserPalette(style, palette) }
    }

    fun exportBackup(destinationUri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val currentSettings = settings.value
                    val presets = eqPresetDao.getPresetsOnce().map { it.toDomain() }
                    val pls = playlistDao.getPlaylistsOnce().map { rel ->
                        BackupPlaylistEntry(
                            name = rel.playlist.name,
                            trackUris = rel.tracks.map { it.uriString }
                        )
                    }
                    val payload = BassVaultBackup(
                        settings = currentSettings,
                        customPresets = presets,
                        playlists = pls
                    )
                    val json = backupAdapter.toJson(payload)
                    app.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open destination file")
                }
            }.onSuccess {
                _statusMessage.tryEmit("Bass-Vault config & playlists exported")
            }.onFailure {
                _statusMessage.tryEmit("Export failed: ${it.message}")
            }
        }
    }

    fun importBackup(sourceUri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val json = app.contentResolver.openInputStream(sourceUri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Cannot read backup file")
                    val backup = backupAdapter.fromJson(json) ?: error("Invalid backup JSON")
                    settingsRepo.replaceSettings(backup.settings)
                    backup.customPresets.forEach { eqPresetDao.upsertPreset(CustomEqPresetEntity.fromDomain(it)) }
                    val existingNames = playlistDao.getPlaylistsOnce().associate { it.playlist.name to it.playlist.playlistId }
                    backup.playlists.forEach { entry ->
                        val plId = existingNames[entry.name]
                            ?: playlistDao.insertPlaylist(PlaylistEntity(name = entry.name))
                        playlistDao.clearPlaylistTracks(plId)
                        entry.trackUris.forEachIndexed { idx, trackUri ->
                            playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(plId, trackUri, idx))
                        }
                    }
                }
            }.onSuccess {
                _statusMessage.tryEmit("Bass-Vault config & playlists restored")
            }.onFailure {
                _statusMessage.tryEmit("Import failed: ${it.message}")
            }
        }
    }
}
