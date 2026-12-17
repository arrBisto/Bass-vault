package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.PlaylistSummary
import com.example.data.model.SongSortOrder
import com.example.data.model.Track
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonScreenHeader
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun SongsScreen(
    tracks: List<Track>,
    currentTrackUri: String?,
    searchQuery: String,
    sortOrder: SongSortOrder,
    playlists: List<PlaylistSummary>,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (SongSortOrder) -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSendToDjBooth: (Track, Boolean) -> Unit,
    onAddToPlaylist: (Long, Track) -> Unit,
    onEditTags: (Track) -> Unit,
    bottomMiniPlayer: @Composable () -> Unit
) {
    val accent = LocalNeonPalette.current.songsColor
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    OledCyberBackground(topLeftGlow = accent, bottomRightGlow = LocalNeonPalette.current.albumsColor) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            NeonScreenHeader(
                title = "Songs",
                subtitle = "${tracks.size} High-Res & Compressed Tracks",
                accentColor = accent,
                onBack = onBack,
                trailing = {
                    if (tracks.isNotEmpty()) {
                        IconButton(
                            onClick = { onPlayTrack(tracks.shuffled(), 0) },
                            modifier = Modifier.testTag("songs_shuffle_all")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle all", tint = accent)
                        }
                    }
                }
            )

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search title, artist, album, genre...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = accent) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = accent.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = GlassBase,
                    unfocusedContainerColor = GlassBase
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("songs_search_input")
            )

            // Sort Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SongSortOrder.entries) { order ->
                    val selected = order == sortOrder
                    FilterChip(
                        selected = selected,
                        onClick = { onSortOrderChange(order) },
                        label = { Text(order.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent,
                            containerColor = GlassBase,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = accent.copy(alpha = 0.25f),
                            selectedBorderColor = accent
                        )
                    )
                }
            }

            if (tracks.isEmpty()) {
                EmptyLibraryState(
                    icon = Icons.Rounded.MusicNote,
                    title = "No Audio Tracks Found",
                    message = "Select music folders in Settings or grant storage permission on the home screen to scan MP3, FLAC, WAV, and M4A files.",
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(tracks, key = { _, t -> t.uriString }) { index, track ->
                        TrackRowCard(
                            track = track,
                            isCurrent = track.uriString == currentTrackUri,
                            accent = accent,
                            onClick = { onPlayTrack(tracks, index) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onSendDeckA = { onSendToDjBooth(track, true) },
                            onSendDeckB = { onSendToDjBooth(track, false) },
                            onOpenPlaylistPicker = { playlistPickerTrack = track },
                            onEditTags = { onEditTags(track) }
                        )
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }

            bottomMiniPlayer()
        }
    }

    playlistPickerTrack?.let { targetTrack ->
        PlaylistPickerDialog(
            playlists = playlists,
            accent = LocalNeonPalette.current.playlistsColor,
            onDismiss = { playlistPickerTrack = null },
            onSelectPlaylist = { plId ->
                onAddToPlaylist(plId, targetTrack)
                playlistPickerTrack = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRowCard(
    track: Track,
    isCurrent: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onSendDeckA: () -> Unit,
    onSendDeckB: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
    onEditTags: () -> Unit,
    extraTrailingAction: (@Composable () -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }

    NeonGlassCard(
        glowColor = if (isCurrent) accent else accent.copy(alpha = 0.45f),
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onEditTags
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassSurface)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!track.artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = track.artworkUri,
                        contentDescription = track.album,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) accent else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.format.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    if (track.bpm > 0) {
                        Text(
                            text = "${track.bpm} BPM",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = formatDurationMs(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            if (extraTrailingAction != null) {
                extraTrailingAction()
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Color(0xFF101622)
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = accent) },
                        onClick = { menuExpanded = false; onPlayNext() }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, tint = accent) },
                        onClick = { menuExpanded = false; onAddToQueue() }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = accent) },
                        onClick = { menuExpanded = false; onOpenPlaylistPicker() }
                    )
                    DropdownMenuItem(
                        text = { Text("Send to DJ Deck A", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.DiscFull, null, tint = Color(0xFFFFAE00)) },
                        onClick = { menuExpanded = false; onSendDeckA() }
                    )
                    DropdownMenuItem(
                        text = { Text("Send to DJ Deck B", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.DiscFull, null, tint = Color(0xFFFF1E8A)) },
                        onClick = { menuExpanded = false; onSendDeckB() }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Tags & Artwork", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = Color.White) },
                        onClick = { menuExpanded = false; onEditTags() }
                    )
                }
            }
        }
    }
}

@Composable
fun AlbumsScreen(
    albums: List<AlbumGroup>,
    currentTrackUri: String?,
    playlists: List<PlaylistSummary>,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSendToDjBooth: (Track, Boolean) -> Unit,
    onAddToPlaylist: (Long, Track) -> Unit,
    onEditTags: (Track) -> Unit,
    bottomMiniPlayer: @Composable () -> Unit
) {
    val accent = LocalNeonPalette.current.albumsColor
    var selectedAlbum by remember { mutableStateOf<AlbumGroup?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    if (selectedAlbum != null) {
        BackHandler { selectedAlbum = null }
    }

    OledCyberBackground(topLeftGlow = accent, bottomRightGlow = LocalNeonPalette.current.artistsColor) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            val activeAlbum = selectedAlbum
            if (activeAlbum == null) {
                NeonScreenHeader(
                    title = "Albums",
                    subtitle = "${albums.size} Records",
                    accentColor = accent,
                    onBack = onBack
                )
                if (albums.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.Album,
                        title = "No Albums Indexed",
                        message = "Scan your music directories to browse album records and embedded high-res covers.",
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(albums, key = { it.id }) { album ->
                            NeonGlassCard(
                                glowColor = accent,
                                cornerRadius = 18.dp,
                                onClick = { selectedAlbum = album }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(GlassSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!album.artworkUri.isNullOrBlank()) {
                                            AsyncImage(
                                                model = album.artworkUri,
                                                contentDescription = album.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Album, null, tint = accent, modifier = Modifier.size(44.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.artist} • ${album.tracks.size} tracks",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                NeonScreenHeader(
                    title = activeAlbum.name,
                    subtitle = "${activeAlbum.artist} • ${activeAlbum.tracks.size} Tracks",
                    accentColor = accent,
                    onBack = { selectedAlbum = null },
                    trailing = {
                        IconButton(onClick = { onPlayTracks(activeAlbum.tracks, 0) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play album", tint = accent)
                        }
                    }
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(activeAlbum.tracks, key = { _, t -> t.uriString }) { index, track ->
                        TrackRowCard(
                            track = track,
                            isCurrent = track.uriString == currentTrackUri,
                            accent = accent,
                            onClick = { onPlayTracks(activeAlbum.tracks, index) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onSendDeckA = { onSendToDjBooth(track, true) },
                            onSendDeckB = { onSendToDjBooth(track, false) },
                            onOpenPlaylistPicker = { playlistPickerTrack = track },
                            onEditTags = { onEditTags(track) }
                        )
                    }
                }
            }
            bottomMiniPlayer()
        }
    }

    playlistPickerTrack?.let { t ->
        PlaylistPickerDialog(
            playlists = playlists,
            accent = LocalNeonPalette.current.playlistsColor,
            onDismiss = { playlistPickerTrack = null },
            onSelectPlaylist = { plId -> onAddToPlaylist(plId, t); playlistPickerTrack = null }
        )
    }
}

@Composable
fun ArtistsScreen(
    artists: List<ArtistGroup>,
    currentTrackUri: String?,
    playlists: List<PlaylistSummary>,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSendToDjBooth: (Track, Boolean) -> Unit,
    onAddToPlaylist: (Long, Track) -> Unit,
    onEditTags: (Track) -> Unit,
    bottomMiniPlayer: @Composable () -> Unit
) {
    val accent = LocalNeonPalette.current.artistsColor
    var selectedArtist by remember { mutableStateOf<ArtistGroup?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    if (selectedArtist != null) {
        BackHandler { selectedArtist = null }
    }

    OledCyberBackground(topLeftGlow = accent, bottomRightGlow = LocalNeonPalette.current.songsColor) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            val activeArtist = selectedArtist
            if (activeArtist == null) {
                NeonScreenHeader(
                    title = "Artists",
                    subtitle = "${artists.size} Artists",
                    accentColor = accent,
                    onBack = onBack
                )
                if (artists.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.Person,
                        title = "No Artists Found",
                        message = "Index local music folders to browse artists and discographies.",
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(artists, key = { it.name }) { artist ->
                            NeonGlassCard(
                                glowColor = accent,
                                cornerRadius = 16.dp,
                                onClick = { selectedArtist = artist },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(GlassSurface)
                                            .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!artist.artworkUri.isNullOrBlank()) {
                                            AsyncImage(
                                                model = artist.artworkUri,
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Person, null, tint = accent, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            "${artist.albumCount} Albums • ${artist.tracks.size} Tracks",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = { onPlayTracks(artist.tracks, 0) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play artist", tint = accent)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                NeonScreenHeader(
                    title = activeArtist.name,
                    subtitle = "${activeArtist.tracks.size} Tracks",
                    accentColor = accent,
                    onBack = { selectedArtist = null },
                    trailing = {
                        IconButton(onClick = { onPlayTracks(activeArtist.tracks, 0) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = accent)
                        }
                    }
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(activeArtist.tracks, key = { _, t -> t.uriString }) { idx, track ->
                        TrackRowCard(
                            track = track,
                            isCurrent = track.uriString == currentTrackUri,
                            accent = accent,
                            onClick = { onPlayTracks(activeArtist.tracks, idx) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onSendDeckA = { onSendToDjBooth(track, true) },
                            onSendDeckB = { onSendToDjBooth(track, false) },
                            onOpenPlaylistPicker = { playlistPickerTrack = track },
                            onEditTags = { onEditTags(track) }
                        )
                    }
                }
            }
            bottomMiniPlayer()
        }
    }

    playlistPickerTrack?.let { t ->
        PlaylistPickerDialog(
            playlists = playlists,
            accent = LocalNeonPalette.current.playlistsColor,
            onDismiss = { playlistPickerTrack = null },
            onSelectPlaylist = { plId -> onAddToPlaylist(plId, t); playlistPickerTrack = null }
        )
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    currentTrackUri: String?,
    onBack: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSendToDjBooth: (Track, Boolean) -> Unit,
    onSendPlaylistToDjQueue: (List<Track>) -> Unit,
    onEditTags: (Track) -> Unit,
    bottomMiniPlayer: @Composable () -> Unit
) {
    val accent = LocalNeonPalette.current.playlistsColor
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    if (activePlaylist != null) {
        BackHandler { selectedPlaylistId = null }
    }

    OledCyberBackground(topLeftGlow = accent, bottomRightGlow = LocalNeonPalette.current.djBoothColor) {
        Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (activePlaylist == null) {
                    NeonScreenHeader(
                        title = "Playlists",
                        subtitle = "${playlists.size} Custom Mixes",
                        accentColor = accent,
                        onBack = onBack
                    )
                    if (playlists.isEmpty()) {
                        EmptyLibraryState(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            title = "No Custom Mixes Yet",
                            message = "Tap + to build a custom playlist or DJ crate, or add tracks from your Songs library.",
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(playlists, key = { it.id }) { pl ->
                                NeonGlassCard(
                                    glowColor = accent,
                                    cornerRadius = 18.dp,
                                    onClick = { selectedPlaylistId = pl.id },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = accent, modifier = Modifier.size(32.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("${pl.tracks.size} Tracks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        }
                                        if (pl.tracks.isNotEmpty()) {
                                            IconButton(onClick = { onPlayTracks(pl.tracks, 0) }) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play mix", tint = accent)
                                            }
                                        }
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    NeonScreenHeader(
                        title = activePlaylist.name,
                        subtitle = "${activePlaylist.tracks.size} Tracks",
                        accentColor = accent,
                        onBack = { selectedPlaylistId = null },
                        trailing = {
                            Row {
                                if (activePlaylist.tracks.isNotEmpty()) {
                                    TextButton(onClick = { onSendPlaylistToDjQueue(activePlaylist.tracks) }) {
                                        Text("DJ Queue", color = LocalNeonPalette.current.djBoothColor)
                                    }
                                    IconButton(onClick = { onPlayTracks(activePlaylist.tracks, 0) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = accent)
                                    }
                                }
                            }
                        }
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(activePlaylist.tracks, key = { _, t -> t.uriString }) { idx, track ->
                            TrackRowCard(
                                track = track,
                                isCurrent = track.uriString == currentTrackUri,
                                accent = accent,
                                onClick = { onPlayTracks(activePlaylist.tracks, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onSendDeckA = { onSendToDjBooth(track, true) },
                                onSendDeckB = { onSendToDjBooth(track, false) },
                                onOpenPlaylistPicker = {},
                                onEditTags = { onEditTags(track) },
                                extraTrailingAction = {
                                    IconButton(onClick = { onRemoveTrackFromPlaylist(activePlaylist.id, track.uriString) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from playlist", tint = TextMuted)
                                    }
                                }
                            )
                        }
                    }
                }
                bottomMiniPlayer()
            }

            if (activePlaylist == null) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = accent,
                    contentColor = Color.Black,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 104.dp)
                        .testTag("create_playlist_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New playlist")
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = Color(0xFF0E131E),
            title = { Text("Create Custom Mix", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Mix Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onCreatePlaylist(newName)
                        newName = ""
                        showCreateDialog = false
                    }
                }) {
                    Text("Create", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlaylistPickerDialog(
    playlists: List<PlaylistSummary>,
    accent: Color,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E131E),
        title = { Text("Add to Playlist", color = TextPrimary) },
        text = {
            if (playlists.isEmpty()) {
                Text("No playlists created yet. Open Playlists to create a new mix first.", color = TextSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassSurface)
                                .clickable { onSelectPlaylist(pl.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = accent)
                            Spacer(Modifier.width(10.dp))
                            Text(pl.name, color = TextPrimary, modifier = Modifier.weight(1f))
                            Text("${pl.tracks.size}", color = TextMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = accent) }
        }
    )
}

@Composable
fun EmptyLibraryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}
