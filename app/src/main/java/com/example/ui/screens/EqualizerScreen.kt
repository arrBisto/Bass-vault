package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AudioOutputDeviceType
import com.example.data.model.EqProfile
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonScreenHeader
import com.example.ui.components.OledCyberBackground
import com.example.ui.theme.EqAmber
import com.example.ui.theme.EqCrimson
import com.example.ui.theme.EqEmerald
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EqualizerScreen(
    activeDeviceType: AudioOutputDeviceType,
    profile: EqProfile,
    customPresets: List<EqProfile>,
    onBack: () -> Unit,
    onProfileChange: (EqProfile) -> Unit,
    onSaveCustomPreset: (EqProfile) -> Unit
) {
    val accent = LocalNeonPalette.current.songsColor
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    val builtInPresets = remember {
        listOf(
            EqProfile(name = "Flat Reference"),
            EqProfile.DEFAULT_SPEAKER,
            EqProfile.DEFAULT_WIRED,
            EqProfile.DEFAULT_BLUETOOTH,
            EqProfile(
                name = "Sub-Vault 808",
                preAmpDb = 1.0f,
                bandGainsDb = listOf(7.5f, 6.0f, 3.5f, 1.0f, -1.0f, 0.0f, 1.5f, 3.0f, 4.0f, 3.5f),
                bassBoostStrength = 820,
                virtualizerStrength = 450,
                limiterEnabled = true
            ),
            EqProfile(
                name = "EDM Club",
                preAmpDb = 0.5f,
                bandGainsDb = listOf(5.0f, 4.0f, 2.0f, -1.5f, -2.0f, 0.5f, 2.5f, 4.0f, 5.0f, 4.0f),
                bassBoostStrength = 650,
                virtualizerStrength = 550,
                limiterEnabled = true
            )
        )
    }

    OledCyberBackground(topLeftGlow = EqEmerald, bottomRightGlow = EqCrimson) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            NeonScreenHeader(
                title = "Studio 10-Band EQ",
                subtitle = "ESS Quad-DAC & Dynamics Engine",
                accentColor = EqEmerald,
                onBack = onBack,
                trailing = {
                    Row {
                        IconButton(onClick = { showSaveDialog = true }, modifier = Modifier.testTag("eq_save_preset")) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save preset", tint = EqEmerald)
                        }
                        IconButton(
                            onClick = {
                                onProfileChange(EqProfile(name = "Flat Reference", limiterEnabled = profile.limiterEnabled))
                            },
                            modifier = Modifier.testTag("eq_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset EQ", tint = TextSecondary)
                        }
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
                // Active Smart Output Device Banner
                NeonGlassCard(glowColor = accent, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (activeDeviceType) {
                                AudioOutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
                                AudioOutputDeviceType.WIRED_DAC -> Icons.Rounded.Headphones
                                AudioOutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Output Profile: ${activeDeviceType.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Auto-saved independently per output hardware • Active: ${profile.name}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Presets Strip
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(builtInPresets + customPresets) { preset ->
                        val selected = preset.name == profile.name
                        FilterChip(
                            selected = selected,
                            onClick = { onProfileChange(preset) },
                            label = { Text(preset.name, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EqEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = EqEmerald,
                                containerColor = GlassBase,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = EqEmerald.copy(alpha = 0.3f),
                                selectedBorderColor = EqEmerald
                            )
                        )
                    }
                }

                // 10-Band LED Heat-Map Rack
                NeonGlassCard(glowColor = EqEmerald, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("10-BAND HEAT-MAP RACK", style = MaterialTheme.typography.labelMedium, color = EqEmerald)
                            Text("+15dB / -15dB", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(228.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            for (bandIdx in 0 until 10) {
                                val gain = profile.bandGainsDb.getOrElse(bandIdx) { 0f }
                                HeatMapEqBandColumn(
                                    freqLabel = EqProfile.BAND_LABELS[bandIdx],
                                    gainDb = gain,
                                    onGainChange = { newGain ->
                                        val updated = profile.bandGainsDb.toMutableList()
                                        while (updated.size < 10) updated.add(0f)
                                        updated[bandIdx] = newGain
                                        onProfileChange(profile.copy(name = "Custom", bandGainsDb = updated))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Pre-Amp Gain Slider
                NeonGlassCard(glowColor = EqAmber, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("PRE-AMP INPUT GAIN", style = MaterialTheme.typography.labelMedium, color = EqAmber)
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", profile.preAmpDb),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        Slider(
                            value = profile.preAmpDb,
                            onValueChange = {
                                onProfileChange(profile.copy(name = "Custom", preAmpDb = it))
                            },
                            valueRange = -12f..12f,
                            colors = SliderDefaults.colors(
                                thumbColor = EqAmber,
                                activeTrackColor = EqAmber,
                                inactiveTrackColor = GlassSurface
                            ),
                            modifier = Modifier.testTag("eq_preamp_slider")
                        )
                    }
                }

                // Tactile Rotary Bass Boost & 3D Stereo Virtualizer Dials
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NeonGlassCard(
                        glowColor = EqCrimson,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            RotaryDialControl(
                                label = "BASS BOOST",
                                value = profile.bassBoostStrength / 1000f,
                                accent = EqCrimson,
                                onValueChange = { v ->
                                    onProfileChange(
                                        profile.copy(
                                            name = "Custom",
                                            bassBoostStrength = (v * 1000f).roundToInt().coerceIn(0, 1000)
                                        )
                                    )
                                }
                            )
                        }
                    }

                    NeonGlassCard(
                        glowColor = accent,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            RotaryDialControl(
                                label = "3D VIRTUALIZER",
                                value = profile.virtualizerStrength / 1000f,
                                accent = accent,
                                onValueChange = { v ->
                                    onProfileChange(
                                        profile.copy(
                                            name = "Custom",
                                            virtualizerStrength = (v * 1000f).roundToInt().coerceIn(0, 1000)
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                // Built-in Dynamic Limiter / Anti-Clipper
                NeonGlassCard(
                    glowColor = if (profile.limiterEnabled) EqEmerald else TextMuted,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = if (profile.limiterEnabled) EqEmerald else TextMuted)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dynamic Limiter & Anti-Clipper", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Brickwall -1.2dB ceiling keeps sub-bass distortion-free at max volume",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = profile.limiterEnabled,
                            onCheckedChange = { enabled ->
                                onProfileChange(profile.copy(limiterEnabled = enabled))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = EqEmerald
                            ),
                            modifier = Modifier.testTag("eq_limiter_switch")
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = Color(0xFF0E131E),
            title = { Text("Save Studio Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EqEmerald,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = presetNameInput.trim()
                    if (name.isNotEmpty()) {
                        onSaveCustomPreset(profile.copy(name = name))
                        onProfileChange(profile.copy(name = name))
                        presetNameInput = ""
                        showSaveDialog = false
                    }
                }) {
                    Text("Save", color = EqEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun HeatMapEqBandColumn(
    freqLabel: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = ((gainDb + 15f) / 30f).coerceIn(0f, 1f)
    val heatColor = when {
        gainDb > 8f -> EqCrimson
        gainDb > 3f -> EqAmber
        gainDb >= -4f -> EqEmerald
        else -> Color(0xFF00B8D4)
    }

    val latestOnGainChange by rememberUpdatedState(onGainChange)

    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = String.format(Locale.US, "%+.0f", gainDb),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = heatColor
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 3.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val yRatio = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val newGain = (-15f + yRatio * 30f).coerceIn(-15f, 15f)
                        latestOnGainChange(newGain)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 10.dp.toPx()
                val cx = size.width / 2f
                val left = cx - trackW / 2f
                // Background rail
                drawRoundRect(
                    color = Color(0xFF141925),
                    topLeft = Offset(left, 0f),
                    size = Size(trackW, size.height),
                    cornerRadius = CornerRadius(trackW / 2f)
                )

                // Segmented LED heat-map blocks
                val segments = 16
                val segGap = 2.dp.toPx()
                val segH = (size.height - segGap * (segments - 1)) / segments
                val litSegments = (norm * segments).roundToInt().coerceIn(1, segments)

                for (s in 0 until segments) {
                    val segIndexFromBottom = s
                    val y = size.height - (s + 1) * segH - s * segGap
                    val ratio = segIndexFromBottom.toFloat() / (segments - 1)
                    val segColor = when {
                        ratio > 0.78f -> EqCrimson
                        ratio > 0.58f -> EqAmber
                        ratio > 0.35f -> EqEmerald
                        else -> Color(0xFF00B8D4)
                    }
                    val isLit = segIndexFromBottom < litSegments
                    drawRoundRect(
                        color = if (isLit) segColor else segColor.copy(alpha = 0.14f),
                        topLeft = Offset(left + 1.dp.toPx(), y),
                        size = Size(trackW - 2.dp.toPx(), segH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }

                // Glowing thumb cap
                val thumbY = (size.height * (1f - norm)).coerceIn(6.dp.toPx(), size.height - 6.dp.toPx())
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - 10.dp.toPx(), thumbY - 3.dp.toPx()),
                    size = Size(20.dp.toPx(), 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = TextSecondary
        )
    }
}

@Composable
private fun RotaryDialControl(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    val clamped = value.coerceIn(0f, 1f)
    val latestValue by rememberUpdatedState(clamped)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(106.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = (-dragAmount.y + dragAmount.x) / 220f
                        latestOnValueChange((latestValue + delta).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f - 10.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)
                // Inactive arc (135° to 405°)
                drawArc(
                    color = Color(0xFF1D2434),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
                // Active glowing arc
                drawArc(
                    brush = Brush.sweepGradient(listOf(EqEmerald, accent, EqCrimson)),
                    startAngle = 135f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
                // Inner metallic knob
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF232B3D), Color(0xFF0A0D14)),
                        center = center,
                        radius = r * 0.72f
                    ),
                    radius = r * 0.72f,
                    center = center
                )
                drawCircle(
                    color = accent.copy(alpha = 0.5f),
                    radius = r * 0.72f,
                    center = center,
                    style = Stroke(1.5.dp.toPx())
                )
                // Pointer tick
                val angleRad = ((135f + 270f * clamped) * PI / 180.0)
                val pStart = Offset(
                    center.x + (r * 0.25f * cos(angleRad)).toFloat(),
                    center.y + (r * 0.25f * sin(angleRad)).toFloat()
                )
                val pEnd = Offset(
                    center.x + (r * 0.62f * cos(angleRad)).toFloat(),
                    center.y + (r * 0.62f * sin(angleRad)).toFloat()
                )
                drawLine(Color.White, pStart, pEnd, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            Text(
                text = "${(clamped * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("Drag up/down", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}
