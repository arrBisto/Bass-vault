package com.example.ui.visualisers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.audio.AudioVisualFrame
import com.example.data.model.VisualiserPalette
import com.example.data.model.VisualiserStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun RealTimeAudioVisualiser(
    style: VisualiserStyle,
    palette: VisualiserPalette,
    frame: AudioVisualFrame,
    isPlaying: Boolean,
    bpm: Int,
    frameRateHz: Int,
    strobeIntensity: Float,
    artworkUri: String?,
    modifier: Modifier = Modifier
) {
    val primary = Color(palette.primaryArgb)
    val secondary = if (palette.dualTone) Color(palette.secondaryArgb) else primary

    var phase by remember { mutableFloatStateOf(0f) }
    val peakHold = remember { FloatArray(48) }
    val latestFrame by rememberUpdatedState(frame)

    // Frame-paced animation loop tuned for 60Hz or 144Hz OLED panels
    LaunchedEffect(frameRateHz, isPlaying, bpm) {
        val minStepNs = if (frameRateHz >= 120) 6_900_000L else 16_600_000L
        var lastEmitNs = 0L
        var prevFrameNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - lastEmitNs >= minStepNs) {
                    val dt = if (prevFrameNs == 0L) 0.016f else ((now - prevFrameNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    prevFrameNs = now
                    lastEmitNs = now
                    val speedScale = (if (isPlaying) 1.0f else 0.15f) * (bpm.coerceIn(70, 180) / 120f)
                    phase += dt * speedScale * (1f + latestFrame.bassEnergy * 1.4f)
                }
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (style) {
                VisualiserStyle.NEON_SPECTRUM_BARS -> drawSpectrumBars(frame, primary, secondary, peakHold)
                VisualiserStyle.LIQUID_WAVEFORM_3D -> drawLiquidWaveform3D(frame, primary, secondary, phase)
                VisualiserStyle.RADIAL_PULSE_RING -> drawRadialPulseRing(frame, primary, secondary, phase)
                VisualiserStyle.PARTICLE_VORTEX -> drawParticleVortex(frame, primary, secondary, phase, strobeIntensity)
                VisualiserStyle.CLUB_LASER_SHOW -> drawClubLaserShow(frame, primary, secondary, phase, strobeIntensity)
                VisualiserStyle.BEAT_STROBE_MATRIX -> drawBeatStrobeMatrix(frame, primary, secondary, phase, strobeIntensity)
                VisualiserStyle.PLASMA_ENERGY_ORB -> drawPlasmaEnergyOrb(frame, primary, secondary, phase, strobeIntensity)
                VisualiserStyle.RETRO_OSCILLOSCOPE -> drawRetroOscilloscope(frame, primary, secondary)
                VisualiserStyle.CYBER_TUNNEL -> drawCyberTunnel(frame, primary, secondary, phase)
                VisualiserStyle.DUAL_MIRROR_WAVE -> drawDualMirrorWave(frame, primary, secondary)
            }
        }

        // Radial Pulse Ring wraps a crisp miniature circular album art at its center
        if (style == VisualiserStyle.RADIAL_PULSE_RING) {
            val scaleFactor = 1f + frame.beatPulse * 0.10f
            Box(
                modifier = Modifier
                    .size((92f * scaleFactor).dp)
                    .clip(CircleShape)
                    .border(2.dp, primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = "Center album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = primary, modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}

private fun DrawScope.drawSpectrumBars(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    peakHold: FloatArray
) {
    val count = 48
    val gap = 3.dp.toPx()
    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
    val baseLine = size.height * 0.84f

    for (i in 0 until count) {
        val specIdx = ((i.toFloat() / count) * frame.spectrum.size).toInt().coerceIn(0, frame.spectrum.lastIndex)
        val amp = frame.spectrum[specIdx].coerceIn(0.02f, 1f)
        if (amp > peakHold[i]) peakHold[i] = amp else peakHold[i] = (peakHold[i] - 0.008f).coerceAtLeast(amp)

        val x = i * (barW + gap)
        val barH = amp * (size.height * 0.72f)
        val col = lerp(primary, secondary, i.toFloat() / (count - 1))

        // Glow halo
        drawRoundRect(
            color = col.copy(alpha = 0.22f),
            topLeft = Offset(x - 1.5f, baseLine - barH - 2f),
            size = Size(barW + 3f, barH + 4f),
            cornerRadius = CornerRadius(barW / 2f)
        )
        // Main frequency bar
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White, col, col.copy(alpha = 0.4f))),
            topLeft = Offset(x, baseLine - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2f)
        )
        // Mirror reflection below baseline
        drawRoundRect(
            color = col.copy(alpha = 0.20f),
            topLeft = Offset(x, baseLine + 3.dp.toPx()),
            size = Size(barW, barH * 0.18f),
            cornerRadius = CornerRadius(barW / 2f)
        )
        // Peak-hold floating LED cap
        val peakY = baseLine - peakHold[i] * (size.height * 0.72f) - 4.dp.toPx()
        drawRect(
            color = Color.White.copy(alpha = 0.9f),
            topLeft = Offset(x, peakY),
            size = Size(barW, 2.dp.toPx())
        )
    }
}

private fun DrawScope.drawLiquidWaveform3D(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float
) {
    val layers = 7
    val points = 72
    val cy = size.height * 0.52f
    for (layer in 0 until layers) {
        val ratio = layer.toFloat() / (layers - 1)
        val layerColor = lerp(primary, secondary, ratio)
        val yOffset = (layer - layers / 2) * (size.height * 0.045f)
        val path = Path()
        for (p in 0..points) {
            val t = p.toFloat() / points
            val x = t * size.width
            val specIdx = ((t * 48).toInt()).coerceIn(0, frame.spectrum.lastIndex)
            val waveIdx = ((t * (frame.leftWave.size - 1)).toInt()).coerceIn(0, frame.leftWave.lastIndex)
            val energy = frame.spectrum[specIdx] * 0.65f + kotlin.math.abs(frame.leftWave[waveIdx]) * 0.35f
            val ribbon = sin(t * 7.5f + phase * (1.8f + ratio * 0.7f) + layer * 0.75f)
            val envelope = sin(t * PI).toFloat()
            val y = cy + yOffset + ribbon * envelope * (size.height * (0.10f + energy * 0.34f))
            if (p == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = layerColor.copy(alpha = 0.25f),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = layerColor.copy(alpha = 0.88f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawRadialPulseRing(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = min(size.width, size.height) * 0.24f + frame.beatPulse * 14.dp.toPx()
    val spokes = 64

    // Outer ambient ring
    drawCircle(
        color = primary.copy(alpha = 0.22f + frame.bassEnergy * 0.25f),
        radius = baseR + 18.dp.toPx(),
        center = Offset(cx, cy),
        style = Stroke(width = 8.dp.toPx())
    )

    for (i in 0 until spokes) {
        val angle = (i.toFloat() / spokes) * (2f * PI.toFloat()) + phase * 0.4f
        val spec = frame.spectrum[i % frame.spectrum.size]
        val len = 10.dp.toPx() + spec * (min(size.width, size.height) * 0.23f)
        val col = lerp(primary, secondary, (i % 32) / 31f)
        val start = Offset(cx + cos(angle) * baseR, cy + sin(angle) * baseR)
        val end = Offset(cx + cos(angle) * (baseR + len), cy + sin(angle) * (baseR + len))
        drawLine(col.copy(alpha = 0.3f), start, end, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col, start, end, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawParticleVortex(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float,
    strobeIntensity: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) * 0.46f
    val particles = 110
    for (i in 0 until particles) {
        val norm = i.toFloat() / particles
        val band = frame.spectrum[(i * 2) % frame.spectrum.size]
        val spiralAngle = norm * 16f + phase * (1.2f + norm * 1.4f)
        val radius = maxR * (0.12f + norm * 0.88f) * (0.85f + frame.bassEnergy * 0.35f)
        val px = cx + cos(spiralAngle) * radius
        val py = cy + sin(spiralAngle) * radius
        val pSize = (2.dp.toPx() + band * 7.dp.toPx()) * (0.7f + strobeIntensity * 0.4f)
        val col = lerp(primary, secondary, norm)
        drawCircle(col.copy(alpha = 0.28f), radius = pSize * 2.1f, center = Offset(px, py))
        drawCircle(Color.White.copy(alpha = 0.7f + band * 0.3f), radius = pSize * 0.55f, center = Offset(px, py))
    }
}

private fun DrawScope.drawClubLaserShow(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float,
    strobeIntensity: Float
) {
    val origins = listOf(
        Offset(size.width * 0.15f, 0f),
        Offset(size.width * 0.5f, 0f),
        Offset(size.width * 0.85f, 0f)
    )
    val beamCount = 5
    val alphaScale = (0.35f + frame.beatPulse * 0.65f * strobeIntensity).coerceIn(0.2f, 1f)

    origins.forEachIndexed { oIdx, origin ->
        for (b in 0 until beamCount) {
            val freqVal = frame.spectrum[(oIdx * 12 + b * 6) % frame.spectrum.size]
            val sweep = sin(phase * (1.4f + b * 0.3f) + oIdx * 1.1f + b * 0.65f)
            val targetX = size.width * (0.5f + sweep * 0.55f)
            val targetY = size.height
            val col = if ((oIdx + b) % 2 == 0) primary else secondary
            drawLine(
                color = col.copy(alpha = alphaScale * (0.20f + freqVal * 0.25f)),
                start = origin,
                end = Offset(targetX, targetY),
                strokeWidth = 14.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = alphaScale * (0.45f + freqVal * 0.55f)),
                start = origin,
                end = Offset(targetX, targetY),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawBeatStrobeMatrix(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float,
    strobeIntensity: Float
) {
    val cols = 8
    val rows = 6
    val gap = 6.dp.toPx()
    val tileW = (size.width - gap * (cols + 1)) / cols
    val tileH = (size.height - gap * (rows + 1)) / rows
    val beatCap = strobeIntensity.coerceIn(0.15f, 1.0f)

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val idx = (r * cols + c) % frame.spectrum.size
            val spec = frame.spectrum[idx]
            val pulseWave = (0.5f + 0.5f * sin(phase * 3.5f + (r + c) * 0.5f))
            val energy = (spec * 0.78f + frame.beatPulse * pulseWave * 0.45f) * beatCap
            val col = lerp(primary, secondary, c.toFloat() / (cols - 1))
            val left = gap + c * (tileW + gap)
            val top = gap + r * (tileH + gap)
            drawRoundRect(
                color = col.copy(alpha = (0.08f + energy * 0.85f).coerceIn(0.06f, 0.95f)),
                topLeft = Offset(left, top),
                size = Size(tileW, tileH),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
            drawRoundRect(
                color = col.copy(alpha = 0.45f),
                topLeft = Offset(left, top),
                size = Size(tileW, tileH),
                cornerRadius = CornerRadius(6.dp.toPx()),
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawPlasmaEnergyOrb(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float,
    strobeIntensity: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val orbR = min(size.width, size.height) * (0.20f + frame.bassEnergy * 0.14f)

    // Outer plasma bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.7f * strobeIntensity),
                primary.copy(alpha = 0.55f),
                secondary.copy(alpha = 0.2f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = orbR * 2.1f
        ),
        radius = orbR * 2.1f,
        center = Offset(cx, cy)
    )

    // Electric plasma filaments spiking on transients
    val filaments = 18
    for (f in 0 until filaments) {
        val baseAngle = (f.toFloat() / filaments) * (2f * PI.toFloat()) + phase * 0.8f
        val spec = frame.spectrum[(f * 3) % frame.spectrum.size]
        val spikeR = orbR * (1.1f + spec * 1.15f + frame.beatPulse * 0.5f * strobeIntensity)
        val path = Path().apply {
            val midAngle = baseAngle + sin(phase * 9f + f) * 0.25f
            moveTo(cx, cy)
            lineTo(cx + cos(midAngle) * orbR * 0.85f, cy + sin(midAngle) * orbR * 0.85f)
            lineTo(cx + cos(baseAngle) * spikeR, cy + sin(baseAngle) * spikeR)
        }
        val col = if (f % 2 == 0) primary else secondary
        drawPath(path, col.copy(alpha = 0.85f), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White, primary, secondary.copy(alpha = 0.7f))),
        radius = orbR * 0.65f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawRetroOscilloscope(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color
) {
    // Subtle CRT graticule
    val gridColor = primary.copy(alpha = 0.14f)
    for (i in 1..7) {
        val x = size.width * i / 8f
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
    }
    for (j in 1..5) {
        val y = size.height * j / 6f
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
    }

    val cy = size.height / 2f
    val samples = frame.leftWave
    val path = Path()
    for (i in samples.indices) {
        val x = (i.toFloat() / (samples.size - 1)) * size.width
        val y = cy - samples[i] * (size.height * 0.42f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, primary.copy(alpha = 0.25f), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, primary, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Secondary harmonic trace
    val pathR = Path()
    for (i in frame.rightWave.indices) {
        val x = (i.toFloat() / (frame.rightWave.size - 1)) * size.width
        val y = cy - frame.rightWave[i] * (size.height * 0.32f)
        if (i == 0) pathR.moveTo(x, y) else pathR.lineTo(x, y)
    }
    drawPath(pathR, secondary.copy(alpha = 0.6f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawCyberTunnel(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color,
    phase: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) * 0.56f
    val rings = 10
    val sides = 8

    for (r in 0 until rings) {
        val z = ((r.toFloat() / rings) + (phase * 0.45f)) % 1f
        val scale = z * z
        val radius = maxR * (0.08f + scale * 0.95f) * (1f + frame.bassEnergy * 0.22f)
        val col = lerp(primary, secondary, z)
        val rot = phase * 0.3f + z * 0.8f
        val path = Path()
        for (s in 0 until sides) {
            val ang = (s.toFloat() / sides) * (2f * PI.toFloat()) + rot
            val px = cx + cos(ang) * radius
            val py = cy + sin(ang) * radius
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(path, col.copy(alpha = (z * 0.9f).coerceIn(0.15f, 0.95f)), style = Stroke((1.2f + z * 2.5f).dp.toPx()))
    }
}

private fun DrawScope.drawDualMirrorWave(
    frame: AudioVisualFrame,
    primary: Color,
    secondary: Color
) {
    val cy = size.height / 2f
    val count = frame.leftWave.size
    val topPath = Path().apply { moveTo(0f, cy) }
    val botPath = Path().apply { moveTo(0f, cy) }

    for (i in 0 until count) {
        val x = (i.toFloat() / (count - 1)) * size.width
        val lAmp = kotlin.math.abs(frame.leftWave[i]) * (size.height * 0.44f) +
            frame.spectrum[i % frame.spectrum.size] * (size.height * 0.16f)
        val rAmp = kotlin.math.abs(frame.rightWave[i]) * (size.height * 0.44f) +
            frame.spectrum[(i + 16) % frame.spectrum.size] * (size.height * 0.16f)
        topPath.lineTo(x, cy - lAmp)
        botPath.lineTo(x, cy + rAmp)
    }
    topPath.lineTo(size.width, cy)
    botPath.lineTo(size.width, cy)

    drawPath(topPath, primary.copy(alpha = 0.25f))
    drawPath(topPath, primary, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(botPath, secondary.copy(alpha = 0.25f))
    drawPath(botPath, secondary, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(Color.White.copy(alpha = 0.65f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.5.dp.toPx())
}
