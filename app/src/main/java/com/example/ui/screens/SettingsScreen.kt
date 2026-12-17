package com.example.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettings
import com.example.data.model.TabColorSettings
import com.example.data.model.VisualiserPalette
import com.example.data.model.VisualiserStyle
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonScreenHeader
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.AcidGreen
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricGold
import com.example.ui.theme.EqEmerald
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.IceSilver
import com.example.ui.theme.LaserRed
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenEq: () -> Unit,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRescanLibrary: () -> Unit,
    onUpdateTabColors: (TabColorSettings) -> Unit,
    onSetTabGlowPulsating: (Boolean) -> Unit,
    onUpdateVisualiserPalette: (VisualiserStyle, VisualiserPalette) -> Unit,
    onSetFrameRateHz: (Int) -> Unit,
    onSetStrobeIntensity: (Float) -> Unit,
    onSetCrossfadeSeconds: (Int) -> Unit,
    onSetBpmSyncSensitivity: (Float) -> Unit,
    onSetGaplessPlayback: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val accent = LocalNeonPalette.current.settingsColor
    var selectedVisForColor by remember { mutableStateOf(VisualiserStyle.NEON_SPECTRUM_BARS) }
    var folderDropdownExpanded by remember { mutableStateOf(false) }

    // Color picker modal target: ("Label", initialArgb, onConfirm)
    var colorPickerTarget by remember { mutableStateOf<Triple<String, Long, (Long) -> Unit>?>(null) }

    val visPalette = settings.visualiserPalettes[selectedVisForColor.name]
        ?: VisualiserPalette(selectedVisForColor.defaultPrimary, selectedVisForColor.defaultSecondary, dualTone = true)

    OledCyberBackground(topLeftGlow = accent, bottomRightGlow = LocalNeonPalette.current.songsColor) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NeonScreenHeader(
                title = "Settings",
                subtitle = "Audio Engine, Folders & Neon Customiser",
                accentColor = accent,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onOpenEq, modifier = Modifier.testTag("settings_open_eq")) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = "Open Studio EQ", tint = EqEmerald)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Music Folder Selector
                NeonGlassCard(glowColor = ElectricCyan, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = ElectricCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Music Folder Selector", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            IconButton(onClick = onRescanLibrary) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = ElectricCyan)
                            }
                        }

                        // Dropdown directory selector summary
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GlassSurface)
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .clickable { folderDropdownExpanded = true }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (settings.selectedFolderUris.isEmpty()) {
                                        "Scope: All Device Audio Directories"
                                    } else {
                                        "Scope: ${settings.selectedFolderUris.size} Selected Folder(s)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("View", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                            }

                            DropdownMenu(
                                expanded = folderDropdownExpanded,
                                onDismissRequest = { folderDropdownExpanded = false },
                                containerColor = Color(0xFF101622)
                            ) {
                                if (settings.selectedFolderUris.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Scanning all MediaStore audio", color = TextSecondary) },
                                        onClick = { folderDropdownExpanded = false }
                                    )
                                } else {
                                    settings.selectedFolderUris.forEach { uriStr ->
                                        val label = formatFolderUriLabel(uriStr)
                                        DropdownMenuItem(
                                            text = { Text(label, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            trailingIcon = {
                                                IconButton(onClick = { onRemoveFolder(uriStr) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, "Remove folder", tint = LaserRed)
                                                }
                                            },
                                            onClick = {}
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onAddFolder,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().testTag("settings_add_folder_button")
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Storage Folder (SAF)", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 2. Full UI Tab Neon Glass Colour Customiser
                NeonGlassCard(glowColor = CyberPurple, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Palette, null, tint = CyberPurple)
                                Spacer(Modifier.width(8.dp))
                                Text("Tab Neon Glass Colours", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            TextButton(onClick = { onUpdateTabColors(TabColorSettings()) }) {
                                Text("Reset", color = TextSecondary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Pulsating Neon Aura", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(
                                    "Animated breathing glow around frosted glass tabs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = settings.tabGlowPulsating,
                                onCheckedChange = onSetTabGlowPulsating,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CyberPurple),
                                modifier = Modifier.testTag("settings_tab_pulsating_switch")
                            )
                        }

                        val tabItems = listOf(
                            Triple("Songs Tab", settings.tabColors.songsArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(songsArgb = c))
                            },
                            Triple("Albums Tab", settings.tabColors.albumsArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(albumsArgb = c))
                            },
                            Triple("Artists Tab", settings.tabColors.artistsArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(artistsArgb = c))
                            },
                            Triple("Playlists Tab", settings.tabColors.playlistsArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(playlistsArgb = c))
                            },
                            Triple("DJ Booth Tab", settings.tabColors.djBoothArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(djBoothArgb = c))
                            },
                            Triple("Settings Tab", settings.tabColors.settingsArgb) { c: Long ->
                                onUpdateTabColors(settings.tabColors.copy(settingsArgb = c))
                            }
                        )

                        tabItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { (label, argb, setter) ->
                                    ColorSwatchTile(
                                        label = label,
                                        color = Color(argb),
                                        onClick = { colorPickerTarget = Triple(label, argb, setter) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Individual 10-Visualiser Colour Customiser
                NeonGlassCard(glowColor = NeonMagenta, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Visualiser Individual Colour Palettes", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(VisualiserStyle.entries) { style ->
                                val selected = style == selectedVisForColor
                                val c = Color(settings.visualiserPalettes[style.name]?.primaryArgb ?: style.defaultPrimary)
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedVisForColor = style },
                                    label = { Text(style.displayName, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = c.copy(alpha = 0.22f),
                                        selectedLabelColor = c,
                                        containerColor = GlassBase,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dual-Tone Gradient Mode", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Switch(
                                checked = visPalette.dualTone,
                                onCheckedChange = { dual ->
                                    onUpdateVisualiserPalette(selectedVisForColor, visPalette.copy(dualTone = dual))
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonMagenta)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ColorSwatchTile(
                                label = "Primary Tone",
                                color = Color(visPalette.primaryArgb),
                                onClick = {
                                    colorPickerTarget = Triple(
                                        "${selectedVisForColor.displayName} Primary",
                                        visPalette.primaryArgb
                                    ) { newC ->
                                        onUpdateVisualiserPalette(selectedVisForColor, visPalette.copy(primaryArgb = newC))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (visPalette.dualTone) {
                                ColorSwatchTile(
                                    label = "Secondary Tone",
                                    color = Color(visPalette.secondaryArgb),
                                    onClick = {
                                        colorPickerTarget = Triple(
                                            "${selectedVisForColor.displayName} Secondary",
                                            visPalette.secondaryArgb
                                        ) { newC ->
                                            onUpdateVisualiserPalette(selectedVisForColor, visPalette.copy(secondaryArgb = newC))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 4. Visualiser Performance & Safety + DJ & Playback Preferences
                NeonGlassCard(glowColor = ElectricGold, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, null, tint = ElectricGold)
                            Spacer(Modifier.width(8.dp))
                            Text("144Hz Engine, Safety & DJ Prefs", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }

                        // 60Hz vs 144Hz Frame Rate Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Visualiser Refresh Rate", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                Text("144Hz AMOLED / 60Hz Battery Saver", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(60, 144).forEach { hz ->
                                    val selected = settings.frameRateHz == hz
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetFrameRateHz(hz) },
                                        label = { Text("${hz}Hz") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricGold.copy(alpha = 0.25f),
                                            selectedLabelColor = ElectricGold
                                        )
                                    )
                                }
                            }
                        }

                        // Strobe / Flash Intensity Safety Cap
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Strobe / Flash Intensity Cap", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("${(settings.strobeIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricGold)
                        }
                        Slider(
                            value = settings.strobeIntensity,
                            onValueChange = onSetStrobeIntensity,
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = ElectricGold, activeTrackColor = ElectricGold)
                        )

                        // DJ Crossfade Duration Slider (4s..16s)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("DJ Auto-Mix Crossfade Window", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("${settings.crossfadeSeconds}s", style = MaterialTheme.typography.labelMedium, color = ElectricGold)
                        }
                        Slider(
                            value = settings.crossfadeSeconds.toFloat(),
                            onValueChange = { onSetCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 4f..16f,
                            steps = 11,
                            colors = SliderDefaults.colors(thumbColor = ElectricGold, activeTrackColor = ElectricGold)
                        )

                        // BPM Sync Sensitivity
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("BPM Sync Sensitivity", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("${(settings.bpmSyncSensitivity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricGold)
                        }
                        Slider(
                            value = settings.bpmSyncSensitivity,
                            onValueChange = onSetBpmSyncSensitivity,
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = ElectricGold, activeTrackColor = ElectricGold)
                        )

                        // Gapless Playback Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Gapless Audio Playback", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                Text("Seamless album & live set transitions", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Switch(
                                checked = settings.gaplessPlayback,
                                onCheckedChange = onSetGaplessPlayback,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = ElectricGold)
                            )
                        }
                    }
                }

                // 5. Config Backup & Restore (JSON Export / Import)
                NeonGlassCard(glowColor = AcidGreen, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Config Backup & Restore", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Export or restore custom EQ presets, speaker/headphone profiles, colour themes, and playlists to JSON.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onExportBackup,
                                colors = ButtonDefaults.buttonColors(containerColor = AcidGreen, contentColor = Color.Black),
                                modifier = Modifier.weight(1f).testTag("settings_export_backup")
                            ) {
                                Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export JSON", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onImportBackup,
                                modifier = Modifier.weight(1f).testTag("settings_import_backup")
                            ) {
                                Icon(Icons.Rounded.Download, null, tint = AcidGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON", color = AcidGreen)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }

    colorPickerTarget?.let { (label, initialArgb, onConfirm) ->
        NeonColorPickerDialog(
            title = label,
            initialArgb = initialArgb,
            onDismiss = { colorPickerTarget = null },
            onSelectColor = { chosen ->
                onConfirm(chosen)
                colorPickerTarget = null
            }
        )
    }
}

@Composable
private fun ColorSwatchTile(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = GlassSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NeonColorPickerDialog(
    title: String,
    initialArgb: Long,
    onDismiss: () -> Unit,
    onSelectColor: (Long) -> Unit
) {
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.4f)) }

    val previewColor = remember(hue, sat, value) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    }

    val quickSwatches = listOf(
        ElectricCyan, NeonMagenta, CyberPurple, AcidGreen,
        ElectricGold, IceSilver, LaserRed, Color(0xFF00FFA3), Color(0xFF3B82F6), Color(0xFFFF6D00)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E131E),
        title = { Text("Pick Neon Color: $title", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewColor)
                        .border(1.dp, Color.White, RoundedCornerShape(12.dp))
                )

                // Quick neon presets
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickSwatches) { sw ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(sw)
                                .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                .clickable {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                }
                        )
                    }
                }

                // Hue spectrum bar
                Text("Hue (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(5.dp))
                    ) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                    }
                    Slider(
                        value = hue,
                        onValueChange = { hue = it },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        )
                    )
                }

                Text("Saturation (${(sat * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)

                Text("Brightness (${(value * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0.2f..1f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val argbLong = previewColor.toArgb().toLong() and 0xFFFFFFFFL
                    onSelectColor(argbLong)
                },
                colors = ButtonDefaults.buttonColors(containerColor = previewColor, contentColor = Color.Black)
            ) {
                Text("Apply Color", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

private fun formatFolderUriLabel(uriString: String): String {
    return runCatching {
        val uri = Uri.parse(uriString)
        val docId = DocumentsContract.getTreeDocumentId(uri)
        docId.substringAfter(':', docId)
    }.getOrElse { uriString }
}
