package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBase
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.OledBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Pitch-black #000000 OLED canvas with ultra-subtle architectural cyber grid & ambient edge glow.
 */
@Composable
fun OledCyberBackground(
    modifier: Modifier = Modifier,
    topLeftGlow: Color = ElectricCyan,
    bottomRightGlow: Color = NeonMagenta,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .drawBehind {
                // Subtle cyber grid lines matching concept screenshot
                val gridStep = 48.dp.toPx()
                val gridColor = Color(0x0DFFFFFF)
                var x = gridStep
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += gridStep
                }
                var y = gridStep
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += gridStep
                }
                // Ambient corner neon bleeds
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topLeftGlow.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.15f, size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomRightGlow.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.88f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.85f, size.height * 0.88f)
                )
            },
        content = content
    )
}

/**
 * High-detail cinematic frosted glassmorphism card with diagonal specular catchlight,
 * inner frosted bevel, internal neon mist, and optional pulsating multi-layer outer neon aura.
 */
@Composable
fun NeonGlassCard(
    glowColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    pulsate: Boolean = false,
    pulseDelayMs: Int = 0,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val pulseFactor = if (pulsate) {
        val infiniteTransition = rememberInfiniteTransition(label = "neonPulse")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = androidx.compose.animation.core.StartOffset(pulseDelayMs)
            ),
            label = "cardPulse"
        )
        anim
    } else {
        0.35f
    }

    val baseModifier = modifier
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val outerAlpha = 0.08f + pulseFactor * 0.14f
            val midAlpha = 0.14f + pulseFactor * 0.22f
            val innerAlpha = 0.26f + pulseFactor * 0.30f

            // Ambient radial neon backlight behind the frosted glass card
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.16f + pulseFactor * 0.18f),
                        glowColor.copy(alpha = 0.05f + pulseFactor * 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                    radius = size.maxDimension * 0.78f
                ),
                radius = size.maxDimension * 0.78f,
                center = Offset(size.width * 0.5f, size.height * 0.52f)
            )

            // 3-tier pulsating neon border bloom
            drawRoundRect(
                color = glowColor.copy(alpha = outerAlpha),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = (15f + pulseFactor * 7f).dp.toPx())
            )
            drawRoundRect(
                color = glowColor.copy(alpha = midAlpha),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = (8f + pulseFactor * 3f).dp.toPx())
            )
            drawRoundRect(
                color = glowColor.copy(alpha = innerAlpha),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = 3.5.dp.toPx())
            )
        }
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xB8182032),
                    Color(0xC90E1320),
                    Color(0xD8080B12)
                )
            )
        )
        .drawBehind {
            // Cinematic frosted-glass internal mist & multi-layered specular light refraction
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.18f + pulseFactor * 0.10f),
                        glowColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.maxDimension * 0.68f
                ),
                radius = size.maxDimension * 0.68f,
                center = Offset(size.width * 0.5f, size.height * 0.42f)
            )

            // Frosted glass diagonal specular streak (top-left catchlight to bottom-right)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.05f),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.03f),
                        glowColor.copy(alpha = 0.16f + pulseFactor * 0.08f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )

            // Crisp diagonal glass reflection band in top-right quadrant
            val sheenPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.46f, 0f)
                lineTo(size.width * 0.78f, 0f)
                lineTo(size.width, size.height * 0.28f)
                lineTo(size.width, size.height * 0.48f)
                close()
            }
            drawPath(
                path = sheenPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.01f)
                    )
                )
            )

            // Subtle frosted micro-texture frost lines
            val step = 5.dp.toPx()
            var y = step
            while (y < size.height) {
                drawLine(
                    color = Color.White.copy(alpha = 0.014f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }

            // Inner 1px frosted glass bevel catchlight
            val innerRadius = (cornerRadius - 1.dp).coerceAtLeast(2.dp).toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.04f),
                        glowColor.copy(alpha = 0.22f)
                    )
                ),
                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(
                    (size.width - 3.dp.toPx()).coerceAtLeast(0f),
                    (size.height - 3.dp.toPx()).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(innerRadius, innerRadius),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        .border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    androidx.compose.ui.graphics.lerp(glowColor, Color.White, 0.28f * pulseFactor)
                        .copy(alpha = 0.85f + pulseFactor * 0.15f),
                    glowColor.copy(alpha = 0.55f + pulseFactor * 0.30f),
                    androidx.compose.ui.graphics.lerp(glowColor, Color.White, 0.18f * pulseFactor)
                        .copy(alpha = 0.80f + pulseFactor * 0.20f)
                )
            ),
            shape = shape
        )

    val finalModifier = if (onClick != null) {
        baseModifier.clickable(onClick = onClick)
    } else {
        baseModifier
    }

    Box(modifier = finalModifier, content = content)
}

/**
 * Standard Neon Sub-Screen Header with 48dp accessible back button.
 */
@Composable
fun NeonScreenHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Persistent Frosted-Glass Pill Mini-Player anchored across library screens.
 */
@Composable
fun FrostedMiniPlayerBar(
    title: String,
    artistAndFormat: String,
    bpm: Int,
    isPlaying: Boolean,
    artworkUri: String?,
    leftGlow: Color,
    rightGlow: Color,
    pulsate: Boolean = true,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenEq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylAngle"
    )
    val glowPulse = if (pulsate) {
        val pulseAnim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "miniPlayerPulse"
        )
        pulseAnim
    } else {
        0.35f
    }
    val effectiveAngle = if (isPlaying) spinAngle else 0f
    val pillShape = RoundedCornerShape(38.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                leftGlow.copy(alpha = 0.14f + glowPulse * 0.18f),
                                rightGlow.copy(alpha = 0.14f + glowPulse * 0.18f)
                            )
                        ),
                        cornerRadius = CornerRadius(38.dp.toPx(), 38.dp.toPx()),
                        style = Stroke(width = (10f + glowPulse * 5f).dp.toPx())
                    )
                }
                .clip(pillShape)
                .clickable(onClick = onOpenNowPlaying)
                .testTag("mini_player_bar"),
            shape = pillShape,
            color = Color(0xC80D121D),
            border = BorderStroke(
                width = 1.3.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        leftGlow.copy(alpha = 0.8f + glowPulse * 0.2f),
                        androidx.compose.ui.graphics.lerp(leftGlow, rightGlow, 0.5f).copy(alpha = 0.65f + glowPulse * 0.25f),
                        rightGlow.copy(alpha = 0.8f + glowPulse * 0.2f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color(0xB80E1422),
                                Color(0xCC090C14)
                            )
                        )
                    )
                    .drawBehind {
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(
                                    leftGlow.copy(alpha = 0.14f + glowPulse * 0.08f),
                                    Color.Transparent,
                                    rightGlow.copy(alpha = 0.14f + glowPulse * 0.08f)
                                )
                            )
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SpinningVinylThumbnail(
                        rotationDegrees = effectiveAngle,
                        accentColor = leftGlow
                    )
                    if (!artworkUri.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUri,
                            contentDescription = "Track artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Now Playing:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = title.ifBlank { "No Track Loaded" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (bpm > 0) "$artistAndFormat • $bpm BPM" else artistAndFormat,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = onOpenEq,
                    modifier = Modifier.testTag("mini_player_eq")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Open Studio EQ",
                        tint = leftGlow,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
