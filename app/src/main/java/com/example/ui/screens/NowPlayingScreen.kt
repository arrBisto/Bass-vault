package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.audio.AudioVisualFrame
import com.example.audio.PlaybackUiState
import com.example.data.model.AppSettings
import com.example.data.model.Track
import com.example.data.model.VisualiserPalette
import com.example.data.model.VisualiserStyle
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.visualisers.RealTimeAudioVisualiser
import kotlin.math.abs

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    visualFrame: AudioVisualFrame,
    settings: AppSettings,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectVisualiser: (VisualiserStyle) -> Unit,
    onOpenEq: () -> Unit,
    onEditTags: (Track) -> Unit
) {
    val palette = LocalNeonPalette.current
    val activeStyle = remember(settings.activeVisualiser) {
        VisualiserStyle.entries.firstOrNull { it.name == settings.activeVisualiser }
            ?: VisualiserStyle.NEON_SPECTRUM_BARS
    }
    val visPalette = settings.visualiserPalettes[activeStyle.name]
        ?: VisualiserPalette(activeStyle.defaultPrimary, activeStyle.defaultSecondary, dualTone = true)
    val primaryGlow = Color(visPalette.primaryArgb)
    val secondaryGlow = if (visPalette.dualTone) Color(visPalette.secondaryArgb) else primaryGlow

    var showVisualiserMode by remember { mutableStateOf(true) }
    val track = playbackState.currentTrack

    OledCyberBackground(topLeftGlow = primaryGlow, bottomRightGlow = secondaryGlow) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Collapse + Mode Switcher + Tag Edit + EQ
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse, modifier = Modifier.testTag("now_playing_collapse")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = TextPrimary, modifier = Modifier.size(30.dp))
                }

                // Prominent Frosted-Glass View Switcher (Album Art <-> Live Visualiser)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = GlassBase,
                    border = androidx.compose.foundation.BorderStroke(1.dp, primaryGlow.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("now_playing_view_switcher")
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        ViewSwitchPill(
                            label = "Album Art",
                            icon = Icons.Rounded.Album,
                            selected = !showVisualiserMode,
                            accent = primaryGlow,
                            onClick = { showVisualiserMode = false }
                        )
                        ViewSwitchPill(
                            label = "Visualiser",
                            icon = Icons.Rounded.AutoAwesome,
                            selected = showVisualiserMode,
                            accent = secondaryGlow,
                            onClick = { showVisualiserMode = true }
                        )
                    }
                }

                Row {
                    if (track != null) {
                        IconButton(onClick = { onEditTags(track) }, modifier = Modifier.testTag("now_playing_edit_tags")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit tags & artwork", tint = TextSecondary)
                        }
                    }
                    IconButton(onClick = onOpenEq, modifier = Modifier.testTag("now_playing_open_eq")) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = "Open Studio EQ", tint = palette.songsColor)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main Stage: High-Res Album Art OR 144Hz Live Audio Visualiser
            NeonGlassCard(
                glowColor = primaryGlow,
                cornerRadius = 26.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (showVisualiserMode) {
                    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        RealTimeAudioVisualiser(
                            style = activeStyle,
                            palette = visPalette,
                            frame = visualFrame,
                            isPlaying = playbackState.isPlaying,
                            bpm = track?.bpm ?: 120,
                            frameRateHz = settings.frameRateHz,
                            strobeIntensity = settings.strobeIntensity,
                            artworkUri = track?.artworkUri,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Visualiser name + Hz tag overlay
                        Text(
                            text = "${activeStyle.displayName.uppercase()} • ${settings.frameRateHz}Hz",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryGlow.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(Color(0x88000000), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(primaryGlow.copy(alpha = 0.32f), secondaryGlow.copy(alpha = 0.14f), Color.Transparent)
                                    ),
                                    radius = size.minDimension * 0.62f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(GlassSurface)
                                .border(1.5.dp, Brush.linearGradient(listOf(primaryGlow, secondaryGlow)), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!track?.artworkUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = track?.artworkUri,
                                    contentDescription = track?.album ?: "Album Art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Album, null, tint = primaryGlow, modifier = Modifier.size(96.dp))
                            }
                        }
                    }
                }
            }

            // Visualiser Style Selector Strip (shown when visualiser active)
            if (showVisualiserMode) {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(VisualiserStyle.entries) { style ->
                        val selected = style == activeStyle
                        val styleColor = Color(settings.visualiserPalettes[style.name]?.primaryArgb ?: style.defaultPrimary)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVisualiser(style) },
                            label = { Text(style.displayName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = styleColor.copy(alpha = 0.22f),
                                selectedLabelColor = styleColor,
                                containerColor = GlassBase,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = styleColor.copy(alpha = 0.25f),
                                selectedBorderColor = styleColor
                            )
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }

            // Track Info & Audio Specs
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track?.title ?: "Select a Track to Play",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track?.let { "${it.artist} — ${it.album}" } ?: "Bass-Vault Audiophile Engine",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (track != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (track.bpm > 0) "${track.format.label} • ${track.bpm} BPM" else track.format.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryGlow,
                            modifier = Modifier
                                .background(primaryGlow.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Interactive Full-Song Static Waveform Scrub Bar
            val durationMs = playbackState.durationMs.coerceAtLeast(1L)
            val progress = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val peaks = remember(track?.uriString, track?.waveformPeaks) {
                track?.waveformPeaks?.takeIf { it.isNotEmpty() } ?: List(80) { i ->
                    0.25f + 0.6f * abs(kotlin.math.sin(i * 0.42f))
                }
            }

            WaveformScrubBar(
                peaks = peaks,
                progress = progress,
                playedColor = primaryGlow,
                unplayedColor = Color(0xFF283246),
                onSeekFraction = { frac -> onSeekTo((frac * durationMs).toLong()) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDurationMs(playbackState.positionMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(formatDurationMs(playbackState.durationMs), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }

            Spacer(Modifier.height(8.dp))

            // Transport Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("np_shuffle_button")) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Toggle shuffle",
                        tint = if (playbackState.shuffleEnabled) primaryGlow else TextMuted
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.testTag("np_prev_button")) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary, modifier = Modifier.size(34.dp))
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = primaryGlow,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("np_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.testTag("np_next_button")) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("np_repeat_button")) {
                    val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    val active = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = "Repeat mode",
                        tint = if (active) secondaryGlow else TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewSwitchPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) accent else TextSecondary, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun WaveformScrubBar(
    peaks: List<Float>,
    progress: Float,
    playedColor: Color,
    unplayedColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnSeekFraction by rememberUpdatedState(onSeekFraction)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    latestOnSeekFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    latestOnSeekFraction(frac)
                }
            }
            .testTag("waveform_scrub_bar")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = peaks.size.coerceAtLeast(1)
            val gap = 2.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val cy = size.height / 2f
            val playheadX = progress.coerceIn(0f, 1f) * size.width

            for (i in 0 until count) {
                val x = i * (barW + gap)
                val amp = peaks[i].coerceIn(0.1f, 1f)
                val h = amp * size.height * 0.86f
                val isPlayed = x <= playheadX
                drawRoundRect(
                    color = if (isPlayed) playedColor else unplayedColor,
                    topLeft = Offset(x, cy - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f)
                )
            }
            // Bright playhead needle
            drawLine(
                color = Color.White,
                start = Offset(playheadX, 2.dp.toPx()),
                end = Offset(playheadX, size.height - 2.dp.toPx()),
                strokeWidth = 2.5.dp.toPx()
            )
        }
    }
}
