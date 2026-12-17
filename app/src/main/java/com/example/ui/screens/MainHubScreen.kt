package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MiniWaveformHeaderAccent
import com.example.ui.components.NeonAlbumsHubIcon
import com.example.ui.components.NeonArtistsHubIcon
import com.example.ui.components.NeonDjBoothHubIcon
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonPlaylistsHubIcon
import com.example.ui.components.NeonSettingsHubIcon
import com.example.ui.components.NeonWaveformHubIcon
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun MainHubScreen(
    songsCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    playlistsCount: Int,
    frameRateHz: Int,
    pulsatingGlow: Boolean,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    onRequestPermission: () -> Unit,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenArtists: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenDjBooth: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomMiniPlayer: @Composable () -> Unit
) {
    val palette = LocalNeonPalette.current
    val numberFmt = NumberFormat.getIntegerInstance(Locale.US)

    OledCyberBackground(
        topLeftGlow = palette.songsColor,
        bottomRightGlow = palette.albumsColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header matching Concept Screenshot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MiniWaveformHeaderAccent(color = palette.songsColor, isLeft = true)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BASS-VAULT",
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            letterSpacing = 2.0.sp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    palette.songsColor,
                                    Color.White,
                                    Color.White,
                                    palette.albumsColor
                                )
                            )
                        ),
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    MiniWaveformHeaderAccent(color = palette.albumsColor, isLeft = false)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "HIGH-RES AUDIOPHILE PLAYER • ${frameRateHz}Hz ENGINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.1.sp
                        ),
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.width(4.dp))
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.songsColor
                        )
                    } else {
                        IconButton(
                            onClick = onRescan,
                            modifier = Modifier.testTag("hub_rescan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan music library",
                                tint = palette.songsColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!hasAudioPermission && songsCount == 0) {
                    NeonGlassCard(
                        glowColor = palette.songsColor,
                        cornerRadius = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Index local MP3/FLAC/WAV/M4A",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRequestPermission,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = palette.songsColor.copy(alpha = 0.22f),
                                    contentColor = palette.songsColor
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("grant_audio_permission_button")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Grant", fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = onPickFolder,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("hub_pick_folder_button")
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.playlistsColor)
                                Spacer(Modifier.width(4.dp))
                                Text("Folder", fontSize = 11.sp, color = TextPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            // Responsive 2x3 Frosted Glass Neon Grid — fits all 6 tiles + Mini-Player cleanly without clipping
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                val gap = 12.dp
                val rowHeight = ((maxHeight - gap * 2) / 3f).coerceAtLeast(108.dp)
                val iconSize = (rowHeight * 0.42f).coerceIn(42.dp, 68.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HubGridTile(
                            title = "Songs",
                            subtitle = "${numberFmt.format(songsCount)} Tracks",
                            glowColor = palette.songsColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 0,
                            onClick = onOpenSongs,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_songs")
                        ) {
                            NeonWaveformHubIcon(tint = palette.songsColor, size = iconSize)
                        }
                        HubGridTile(
                            title = "Albums",
                            subtitle = "${numberFmt.format(albumsCount)} Records",
                            glowColor = palette.albumsColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 350,
                            onClick = onOpenAlbums,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_albums")
                        ) {
                            NeonAlbumsHubIcon(tint = palette.albumsColor, size = iconSize)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HubGridTile(
                            title = "Artists",
                            subtitle = "${numberFmt.format(artistsCount)} Artists",
                            glowColor = palette.artistsColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 700,
                            onClick = onOpenArtists,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_artists")
                        ) {
                            NeonArtistsHubIcon(tint = palette.artistsColor, size = iconSize)
                        }
                        HubGridTile(
                            title = "Playlists",
                            subtitle = "${numberFmt.format(playlistsCount)} Custom Mixes",
                            glowColor = palette.playlistsColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 1050,
                            onClick = onOpenPlaylists,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_playlists")
                        ) {
                            NeonPlaylistsHubIcon(tint = palette.playlistsColor, size = iconSize)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HubGridTile(
                            title = "DJ Booth",
                            subtitle = "Auto-Mix & BPM Match",
                            glowColor = palette.djBoothColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 1400,
                            onClick = onOpenDjBooth,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_dj_booth")
                        ) {
                            NeonDjBoothHubIcon(tint = palette.djBoothColor, size = iconSize)
                        }
                        HubGridTile(
                            title = "Settings",
                            subtitle = "Audio & Colors",
                            glowColor = palette.settingsColor,
                            pulsate = pulsatingGlow,
                            pulseDelayMs = 1750,
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("hub_tile_settings")
                        ) {
                            NeonSettingsHubIcon(tint = palette.settingsColor, size = iconSize)
                        }
                    }
                }
            }

            // Persistent Frosted-Glass Mini-Player anchored at bottom
            bottomMiniPlayer()
        }
    }
}

@Composable
private fun HubGridTile(
    title: String,
    subtitle: String,
    glowColor: Color,
    pulsate: Boolean,
    pulseDelayMs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    NeonGlassCard(
        glowColor = glowColor,
        cornerRadius = 22.dp,
        pulsate = pulsate,
        pulseDelayMs = pulseDelayMs,
        onClick = onClick,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                icon()
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
