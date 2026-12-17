package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DeckState
import com.example.audio.DjBoothState
import com.example.data.model.Track
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonScreenHeader
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricGold
import com.example.ui.theme.EqCrimson
import com.example.ui.theme.EqEmerald
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun DjBoothScreen(
    djState: DjBoothState,
    libraryTracks: List<Track>,
    crossfadeSeconds: Int,
    frameRateHz: Int,
    onBack: () -> Unit,
    onToggleDeckPlay: (Boolean) -> Unit,
    onLoadTrackToDeck: (Track, Boolean) -> Unit,
    onAddToDjQueue: (Track) -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    onTempoChange: (Boolean, Float) -> Unit,
    onSyncBpm: (Boolean) -> Unit,
    onToggleAutoMix: (Boolean) -> Unit,
    onTriggerAutoMixNow: () -> Unit,
    onMagicSort: () -> Unit,
    onToggleEqKill: (Boolean, Int) -> Unit,
    onNudgeBeatGrid: (Boolean, Long) -> Unit,
    onSetCuePoint: (Boolean) -> Unit,
    onJumpToCue: (Boolean) -> Unit
) {
    val accent = LocalNeonPalette.current.djBoothColor
    val deckAColor = ElectricCyan
    val deckBColor = NeonMagenta
    var showDeckPickerFor by remember { mutableStateOf<Char?>(null) } // 'A', 'B', or 'Q'

    // Frame-paced vinyl rotation angles
    var angleA by remember { mutableFloatStateOf(0f) }
    var angleB by remember { mutableFloatStateOf(0f) }
    val latestDjState by rememberUpdatedState(djState)
    val anyDeckPlaying = djState.deckA.isPlaying || djState.deckB.isPlaying

    LaunchedEffect(anyDeckPlaying, frameRateHz) {
        if (!anyDeckPlaying) return@LaunchedEffect
        val minStepNs = if (frameRateHz >= 120) 6_900_000L else 16_600_000L
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) lastNs = now
                if (now - lastNs >= minStepNs) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    lastNs = now
                    val curState = latestDjState
                    if (curState.deckA.isPlaying) {
                        angleA = (angleA + dt * 110f * curState.deckA.tempoMultiplier) % 360f
                    }
                    if (curState.deckB.isPlaying) {
                        angleB = (angleB + dt * 110f * curState.deckB.tempoMultiplier) % 360f
                    }
                }
            }
        }
    }

    OledCyberBackground(topLeftGlow = deckAColor, bottomRightGlow = deckBColor) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NeonScreenHeader(
                title = "DJ Booth",
                subtitle = if (djState.autoMixEnabled) "Auto-Mix & Beatmatch (${crossfadeSeconds}s Fade)" else "Manual Override Deck",
                accentColor = accent,
                onBack = onBack,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (djState.autoMixEnabled) "AUTO" else "MANUAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (djState.autoMixEnabled) EqEmerald else accent
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = !djState.autoMixEnabled,
                            onCheckedChange = { manual -> onToggleAutoMix(!manual) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = accent,
                                uncheckedThumbColor = Color.Black,
                                uncheckedTrackColor = EqEmerald
                            ),
                            modifier = Modifier.testTag("dj_manual_mode_switch")
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Side-by-Side Glossy Spinning Vinyl Records (Deck A & Deck B)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VinylDeckCard(
                        deckLabel = "DECK A",
                        deck = djState.deckA,
                        rotationAngle = angleA,
                        accent = deckAColor,
                        isMaster = djState.activeMasterDeck == 'A',
                        onLoadTrack = { showDeckPickerFor = 'A' },
                        onTogglePlay = { onToggleDeckPlay(true) },
                        onSync = { onSyncBpm(true) },
                        modifier = Modifier.weight(1f)
                    )
                    VinylDeckCard(
                        deckLabel = "DECK B",
                        deck = djState.deckB,
                        rotationAngle = angleB,
                        accent = deckBColor,
                        isMaster = djState.activeMasterDeck == 'B',
                        onLoadTrack = { showDeckPickerFor = 'B' },
                        onTogglePlay = { onToggleDeckPlay(false) },
                        onSync = { onSyncBpm(false) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Auto-Mix Command Strip (Magic Sort + Mix Now + Sync Badge)
                NeonGlassCard(glowColor = accent, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onMagicSort,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("dj_magic_sort_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Magic Sort", maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onTriggerAutoMixNow,
                            enabled = !djState.isAutoCrossfading,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("dj_automix_now_button")
                        ) {
                            Icon(Icons.Rounded.Sync, null, tint = EqEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (djState.isAutoCrossfading) "Mixing..." else "Auto-Mix Now",
                                color = EqEmerald,
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Tactile Crossfader Bar (always visible for live feedback, interactive in Manual & Auto)
                NeonGlassCard(glowColor = accent, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("DECK A", style = MaterialTheme.typography.labelSmall, color = deckAColor)
                            Text(
                                text = if (djState.isAutoCrossfading) "AUTO EQ BASS SWAP ACTIVE" else "CROSSFADER",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (djState.isAutoCrossfading) EqEmerald else TextSecondary
                            )
                            Text("DECK B", style = MaterialTheme.typography.labelSmall, color = deckBColor)
                        }
                        Slider(
                            value = djState.crossfader,
                            onValueChange = onCrossfaderChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = deckBColor,
                                inactiveTrackColor = deckAColor
                            ),
                            modifier = Modifier.testTag("dj_crossfader")
                        )
                    }
                }

                // Manual DJ Override Controls (Tempo sliders, EQ Kill Switches, Beat-Grid Nudge -/+, Cue/Drop)
                AnimatedVisibility(visible = !djState.autoMixEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ManualDeckControlsCard(
                            label = "DECK A",
                            deck = djState.deckA,
                            accent = deckAColor,
                            onTempoChange = { onTempoChange(true, it) },
                            onToggleKill = { band -> onToggleEqKill(true, band) },
                            onNudge = { delta -> onNudgeBeatGrid(true, delta) },
                            onSetCue = { onSetCuePoint(true) },
                            onJumpCue = { onJumpToCue(true) },
                            modifier = Modifier.weight(1f)
                        )
                        ManualDeckControlsCard(
                            label = "DECK B",
                            deck = djState.deckB,
                            accent = deckBColor,
                            onTempoChange = { onTempoChange(false, it) },
                            onToggleKill = { band -> onToggleEqKill(false, band) },
                            onNudge = { delta -> onNudgeBeatGrid(false, delta) },
                            onSetCue = { onSetCuePoint(false) },
                            onJumpCue = { onJumpToCue(false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // DJ Queue / Crate
                NeonGlassCard(glowColor = accent.copy(alpha = 0.7f), cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DJ MIX CRATE (${djState.djQueue.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            TextButton(onClick = { showDeckPickerFor = 'Q' }) {
                                Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Track", color = accent)
                            }
                        }
                        if (djState.djQueue.isEmpty()) {
                            Text(
                                text = "Queue tracks from Songs, Playlists, or tap Add Track to build an Auto-Mix set.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        } else {
                            djState.djQueue.forEach { qTrack ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(qTrack.title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${qTrack.artist} • ${if (qTrack.bpm > 0) "${qTrack.bpm} BPM" else "Analyzing BPM"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    TextButton(onClick = { onLoadTrackToDeck(qTrack, true) }) {
                                        Text("-> A", color = deckAColor, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { onLoadTrackToDeck(qTrack, false) }) {
                                        Text("-> B", color = deckBColor, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
            }
        }
    }

    showDeckPickerFor?.let { target ->
        AlertDialog(
            onDismissRequest = { showDeckPickerFor = null },
            containerColor = Color(0xFF0E131E),
            title = {
                Text(
                    when (target) {
                        'A' -> "Load Track to Deck A"
                        'B' -> "Load Track to Deck B"
                        else -> "Add Track to DJ Crate"
                    },
                    color = TextPrimary
                )
            },
            text = {
                if (libraryTracks.isEmpty()) {
                    Text("No indexed tracks in your library yet.", color = TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(libraryTracks, key = { it.uriString }) { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GlassSurface)
                                    .clickable {
                                        when (target) {
                                            'A' -> onLoadTrackToDeck(track, true)
                                            'B' -> onLoadTrackToDeck(track, false)
                                            else -> onAddToDjQueue(track)
                                        }
                                        showDeckPickerFor = null
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, color = TextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                }
                                Text(if (track.bpm > 0) "${track.bpm} BPM" else track.format.label, color = accent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDeckPickerFor = null }) { Text("Close", color = accent) }
            }
        )
    }
}

@Composable
private fun VinylDeckCard(
    deckLabel: String,
    deck: DeckState,
    rotationAngle: Float,
    accent: Color,
    isMaster: Boolean,
    onLoadTrack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    NeonGlassCard(
        glowColor = if (deck.isPlaying || isMaster) accent else accent.copy(alpha = 0.45f),
        cornerRadius = 20.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(deckLabel, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                Text(
                    text = String.format(Locale.US, "%.1f BPM", deck.effectiveBpm),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }

            Spacer(Modifier.height(6.dp))

            // Glossy Black Spinning Vinyl with Curved Track Title around Center Label
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f)
                    .clickable(onClick = onLoadTrack),
                contentAlignment = Alignment.Center
            ) {
                GlossyVinylRecord(
                    trackTitle = deck.track?.title ?: "TAP TO LOAD",
                    rotationDegrees = rotationAngle,
                    accent = accent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (deck.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "$deckLabel Play/Pause",
                            tint = Color.Black
                        )
                    }
                }
                FilterChip(
                    selected = false,
                    onClick = onSync,
                    label = { Text("SYNC", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = GlassBase,
                        labelColor = accent
                    )
                )
            }
        }
    }
}

@Composable
fun GlossyVinylRecord(
    trackTitle: String,
    rotationDegrees: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val labelText = remember(trackTitle) {
        trackTitle.uppercase().take(24)
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension / 2f - 4f

        rotate(rotationDegrees, pivot = Offset(cx, cy)) {
            // Glossy pitch-black vinyl platter
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1E28), Color(0xFF050609), Color(0xFF0C0F16)),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )
            // Outer neon rim
            drawCircle(accent.copy(alpha = 0.75f), radius = outerR, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))

            // Concentric vinyl grooves
            val grooveRadii = listOf(0.88f, 0.78f, 0.68f, 0.58f)
            grooveRadii.forEach { f ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = outerR * f,
                    center = Offset(cx, cy),
                    style = Stroke(1f)
                )
            }

            // Glossy diagonal specular highlight sheen on vinyl
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -55f,
                sweepAngle = 45f,
                useCenter = true,
                topLeft = Offset(cx - outerR * 0.94f, cy - outerR * 0.94f),
                size = androidx.compose.ui.geometry.Size(outerR * 1.88f, outerR * 1.88f)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = 125f,
                sweepAngle = 45f,
                useCenter = true,
                topLeft = Offset(cx - outerR * 0.94f, cy - outerR * 0.94f),
                size = androidx.compose.ui.geometry.Size(outerR * 1.88f, outerR * 1.88f)
            )

            // Center label disc
            val labelR = outerR * 0.42f
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color(0xFF0E131E))),
                radius = labelR,
                center = Offset(cx, cy)
            )
            drawCircle(accent, radius = labelR, center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))

            // Curved track name around the vinyl's center label
            val textRingR = outerR * 0.30f
            val path = AndroidPath().apply {
                addCircle(cx, cy, textRingR, AndroidPath.Direction.CW)
            }
            val paint = Paint().apply {
                isAntiAlias = true
                color = Color.White.toArgb()
                textSize = (outerR * 0.115f).coerceAtLeast(11f)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            drawContext.canvas.nativeCanvas.drawTextOnPath(labelText, path, 0f, 0f, paint)

            // Spindle hole
            drawCircle(Color.Black, radius = outerR * 0.08f, center = Offset(cx, cy))
            drawCircle(Color.White.copy(alpha = 0.7f), radius = outerR * 0.08f, center = Offset(cx, cy), style = Stroke(1f))
        }
    }
}

@Composable
private fun ManualDeckControlsCard(
    label: String,
    deck: DeckState,
    accent: Color,
    onTempoChange: (Float) -> Unit,
    onToggleKill: (Int) -> Unit,
    onNudge: (Long) -> Unit,
    onSetCue: () -> Unit,
    onJumpCue: () -> Unit,
    modifier: Modifier = Modifier
) {
    NeonGlassCard(glowColor = accent, cornerRadius = 18.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$label TEMPO", style = MaterialTheme.typography.labelSmall, color = accent)
                Text(String.format(Locale.US, "%+.1f%%", (deck.tempoMultiplier - 1f) * 100f), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
            Slider(
                value = deck.tempoMultiplier,
                onValueChange = onTempoChange,
                valueRange = 0.88f..1.12f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = GlassSurface)
            )

            // EQ Kill Switches (LOW / MID / HIGH)
            Text("EQ KILL", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KillSwitchButton("LOW", deck.killLow, EqCrimson, { onToggleKill(0) }, Modifier.weight(1f))
                KillSwitchButton("MID", deck.killMid, EqCrimson, { onToggleKill(1) }, Modifier.weight(1f))
                KillSwitchButton("HI", deck.killHigh, EqCrimson, { onToggleKill(2) }, Modifier.weight(1f))
            }

            // Beat-Grid Nudge (- / +)
            Text("BEAT NUDGE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onNudge(-25L) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("-", color = TextPrimary, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { onNudge(25L) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("+", color = TextPrimary, fontWeight = FontWeight.Bold) }
            }

            // Cue / Drop Preview
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onSetCue,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("SET", fontSize = 10.sp, color = TextSecondary) }
                Button(
                    onClick = onJumpCue,
                    colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.25f), contentColor = accent),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("CUE", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun KillSwitchButton(
    label: String,
    killed: Boolean,
    killColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (killed) killColor else GlassSurface,
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (killed) Color.White else TextSecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
