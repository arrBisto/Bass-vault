package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun DrawScope.glowStroke(
    color: Color,
    coreWidth: Float,
    drawBlock: (Stroke) -> Unit
) {
    // Soft outer bloom halo
    drawBlock(Stroke(width = coreWidth * 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
fun NeonWaveformHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h * 0.5f
        val barHeights = listOf(0.14f, 0.28f, 0.52f, 0.34f, 0.86f, 0.62f, 0.44f, 0.22f, 0.12f)
        val startX = w * 0.14f
        val endX = w * 0.86f
        val step = (endX - startX) / (barHeights.size - 1)
        val barStroke = w * 0.048f

        // Center horizontal baseline taper
        drawLine(
            color = tint.copy(alpha = 0.25f),
            start = Offset(w * 0.04f, cy),
            end = Offset(w * 0.96f, cy),
            strokeWidth = barStroke * 2.4f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.05f, cy),
            end = Offset(w * 0.95f, cy),
            strokeWidth = barStroke * 0.7f,
            cap = StrokeCap.Round
        )

        barHeights.forEachIndexed { idx, ratio ->
            val x = startX + idx * step
            val halfH = (h * ratio) * 0.46f
            // Outer glow
            drawRoundRect(
                color = tint.copy(alpha = 0.22f),
                topLeft = Offset(x - barStroke * 1.15f, cy - halfH - barStroke * 0.4f),
                size = Size(barStroke * 2.3f, halfH * 2f + barStroke * 0.8f),
                cornerRadius = CornerRadius(barStroke, barStroke)
            )
            // Neon outline shell
            drawRoundRect(
                color = tint,
                topLeft = Offset(x - barStroke * 0.6f, cy - halfH),
                size = Size(barStroke * 1.2f, halfH * 2f),
                cornerRadius = CornerRadius(barStroke * 0.6f, barStroke * 0.6f),
                style = Stroke(width = barStroke * 0.48f)
            )
            // Bright white-hot inner core on tall peaks
            if (ratio > 0.45f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.75f),
                    start = Offset(x, cy - halfH * 0.7f),
                    end = Offset(x, cy + halfH * 0.7f),
                    strokeWidth = barStroke * 0.28f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun NeonAlbumsHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.036f

        // Stacked discs on the left (3D perspective ellipses)
        val stackCenterX = w * 0.36f
        val rx = w * 0.25f
        val ry = h * 0.115f
        val stackYs = listOf(h * 0.65f, h * 0.52f, h * 0.39f, h * 0.26f)
        stackYs.forEachIndexed { idx, cy ->
            val topLeft = Offset(stackCenterX - rx, cy - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            drawOval(
                color = tint.copy(alpha = 0.18f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = stroke * 2.5f)
            )
            drawOval(
                color = if (idx == stackYs.lastIndex) tint else tint.copy(alpha = 0.85f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = stroke)
            )
            if (idx == stackYs.lastIndex) {
                // Center spindle ring on top disc
                drawOval(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(stackCenterX - rx * 0.28f, cy - ry * 0.28f),
                    size = Size(rx * 0.56f, ry * 0.56f),
                    style = Stroke(width = stroke * 0.75f)
                )
            }
        }

        // Front-right tilted glowing vinyl record
        val discCenter = Offset(w * 0.67f, h * 0.61f)
        val discR = w * 0.24f
        drawCircle(
            color = tint.copy(alpha = 0.25f),
            radius = discR,
            center = discCenter,
            style = Stroke(width = stroke * 3.0f)
        )
        drawCircle(
            color = Color(0xCC120814),
            radius = discR,
            center = discCenter
        )
        drawCircle(
            color = tint,
            radius = discR,
            center = discCenter,
            style = Stroke(width = stroke * 1.1f)
        )
        drawCircle(
            color = tint.copy(alpha = 0.65f),
            radius = discR * 0.66f,
            center = discCenter,
            style = Stroke(width = stroke * 0.55f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = discR * 0.25f,
            center = discCenter,
            style = Stroke(width = stroke * 0.85f)
        )
        drawCircle(
            color = tint,
            radius = discR * 0.08f,
            center = discCenter
        )
    }
}

@Composable
fun NeonArtistsHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.038f
        val cx = w * 0.5f

        // Headphone arch
        val archPath = Path().apply {
            moveTo(w * 0.19f, h * 0.56f)
            cubicTo(w * 0.18f, h * 0.14f, w * 0.82f, h * 0.14f, w * 0.81f, h * 0.56f)
        }
        drawPath(archPath, color = tint.copy(alpha = 0.25f), style = Stroke(width = stroke * 3f, cap = StrokeCap.Round))
        drawPath(archPath, color = tint, style = Stroke(width = stroke * 1.15f, cap = StrokeCap.Round))

        // Left & Right Earcups
        listOf(w * 0.14f, w * 0.75f).forEach { x ->
            drawRoundRect(
                color = tint.copy(alpha = 0.22f),
                topLeft = Offset(x, h * 0.45f),
                size = Size(w * 0.11f, h * 0.25f),
                cornerRadius = CornerRadius(w * 0.05f),
                style = Stroke(width = stroke * 2.6f)
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(x, h * 0.45f),
                size = Size(w * 0.11f, h * 0.25f),
                cornerRadius = CornerRadius(w * 0.05f),
                style = Stroke(width = stroke)
            )
        }

        // Studio Mic Capsule in center
        val micW = w * 0.24f
        val micH = h * 0.34f
        val micLeft = cx - micW / 2f
        val micTop = h * 0.33f
        drawRoundRect(
            color = tint.copy(alpha = 0.22f),
            topLeft = Offset(micLeft, micTop),
            size = Size(micW, micH),
            cornerRadius = CornerRadius(micW / 2f),
            style = Stroke(width = stroke * 2.6f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.9f),
            topLeft = Offset(micLeft, micTop),
            size = Size(micW, micH),
            cornerRadius = CornerRadius(micW / 2f),
            style = Stroke(width = stroke * 0.95f)
        )
        // Mic grille lines
        for (i in 1..3) {
            val ly = micTop + micH * (0.22f * i)
            drawLine(
                color = tint,
                start = Offset(micLeft + micW * 0.2f, ly),
                end = Offset(micLeft + micW * 0.8f, ly),
                strokeWidth = stroke * 0.65f,
                cap = StrokeCap.Round
            )
        }
        // Mic cradle + stand
        val cradlePath = Path().apply {
            moveTo(cx - w * 0.17f, h * 0.56f)
            cubicTo(cx - w * 0.17f, h * 0.77f, cx + w * 0.17f, h * 0.77f, cx + w * 0.17f, h * 0.56f)
        }
        drawPath(cradlePath, color = tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawLine(tint, Offset(cx, h * 0.72f), Offset(cx, h * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(cx - w * 0.13f, h * 0.84f), Offset(cx + w * 0.13f, h * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun NeonPlaylistsHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.036f

        // 3 List rows (circle bullet + glowing bar)
        listOf(h * 0.24f, h * 0.42f, h * 0.60f).forEachIndexed { i, y ->
            drawCircle(tint.copy(alpha = 0.24f), radius = w * 0.055f, center = Offset(w * 0.16f, y))
            drawCircle(tint, radius = w * 0.04f, center = Offset(w * 0.16f, y), style = Stroke(stroke * 0.9f))
            val barEnd = if (i == 2) w * 0.48f else w * 0.54f
            drawLine(tint.copy(alpha = 0.25f), Offset(w * 0.26f, y), Offset(barEnd, y), strokeWidth = stroke * 2.5f, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.26f, y), Offset(barEnd, y), strokeWidth = stroke, cap = StrokeCap.Round)
        }

        // Top-right 3 mini EQ bars
        listOf(Triple(w * 0.67f, h * 0.24f, h * 0.40f), Triple(w * 0.77f, h * 0.18f, h * 0.40f), Triple(w * 0.87f, h * 0.27f, h * 0.40f))
            .forEach { (x, topY, botY) ->
                drawLine(tint.copy(alpha = 0.25f), Offset(x, topY), Offset(x, botY), strokeWidth = stroke * 2.4f, cap = StrokeCap.Round)
                drawLine(tint, Offset(x, topY), Offset(x, botY), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
            }

        // Bottom-right double eighth-note
        val notePath = Path().apply {
            moveTo(w * 0.62f, h * 0.76f)
            lineTo(w * 0.62f, h * 0.50f)
            lineTo(w * 0.86f, h * 0.45f)
            lineTo(w * 0.86f, h * 0.72f)
        }
        drawPath(notePath, color = tint.copy(alpha = 0.24f), style = Stroke(width = stroke * 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(notePath, color = Color.White.copy(alpha = 0.9f), style = Stroke(width = stroke * 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(tint, radius = w * 0.065f, center = Offset(w * 0.57f, h * 0.77f), style = Stroke(stroke))
        drawCircle(tint, radius = w * 0.065f, center = Offset(w * 0.81f, h * 0.73f), style = Stroke(stroke))
    }
}

@Composable
fun NeonDjBoothHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.032f

        // Console Deck Outline
        val deckTop = h * 0.23f
        val deckH = h * 0.54f
        drawRoundRect(
            color = tint.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.08f, deckTop),
            size = Size(w * 0.84f, deckH),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = stroke * 2.8f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, deckTop),
            size = Size(w * 0.84f, deckH),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = stroke)
        )

        // Left & Right Turntable Platters
        val platterY = h * 0.46f
        val platterR = w * 0.145f
        listOf(w * 0.28f, w * 0.72f).forEach { px ->
            drawCircle(tint.copy(alpha = 0.25f), radius = platterR, center = Offset(px, platterY), style = Stroke(stroke * 2.5f))
            drawCircle(tint, radius = platterR, center = Offset(px, platterY), style = Stroke(stroke))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = platterR * 0.45f, center = Offset(px, platterY), style = Stroke(stroke * 0.7f))
            drawCircle(tint, radius = platterR * 0.14f, center = Offset(px, platterY))
        }

        // Center vertical mixer channel & crossfader
        drawLine(tint, Offset(w * 0.5f, h * 0.30f), Offset(w * 0.5f, h * 0.62f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.69f), Offset(w * 0.64f, h * 0.69f), strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.475f, h * 0.655f),
            size = Size(w * 0.05f, h * 0.07f),
            cornerRadius = CornerRadius(2f)
        )
        // Cue dots
        listOf(w * 0.21f, w * 0.28f, w * 0.72f, w * 0.79f).forEach { dx ->
            drawCircle(tint, radius = w * 0.022f, center = Offset(dx, h * 0.69f))
        }
    }
}

@Composable
fun NeonSettingsHubIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val outerR = w * 0.38f
        val innerR = w * 0.27f
        val teeth = 8

        val gearPath = Path()
        for (i in 0 until teeth) {
            val baseAngle = (i * 360.0 / teeth) * PI / 180.0
            val halfTooth = (11.0 * PI / 180.0)
            val valleyOffset = (22.5 * PI / 180.0)
            val p1 = Offset(cx + (innerR * cos(baseAngle - halfTooth * 1.4)).toFloat(), cy + (innerR * sin(baseAngle - halfTooth * 1.4)).toFloat())
            val p2 = Offset(cx + (outerR * cos(baseAngle - halfTooth * 0.85)).toFloat(), cy + (outerR * sin(baseAngle - halfTooth * 0.85)).toFloat())
            val p3 = Offset(cx + (outerR * cos(baseAngle + halfTooth * 0.85)).toFloat(), cy + (outerR * sin(baseAngle + halfTooth * 0.85)).toFloat())
            val p4 = Offset(cx + (innerR * cos(baseAngle + halfTooth * 1.4)).toFloat(), cy + (innerR * sin(baseAngle + halfTooth * 1.4)).toFloat())
            val p5 = Offset(cx + (innerR * cos(baseAngle + valleyOffset)).toFloat(), cy + (innerR * sin(baseAngle + valleyOffset)).toFloat())
            if (i == 0) gearPath.moveTo(p1.x, p1.y) else gearPath.lineTo(p1.x, p1.y)
            gearPath.lineTo(p2.x, p2.y)
            gearPath.lineTo(p3.x, p3.y)
            gearPath.lineTo(p4.x, p4.y)
            gearPath.lineTo(p5.x, p5.y)
        }
        gearPath.close()

        // Glow + metallic gradient fill + crisp neon border
        drawPath(gearPath, color = tint.copy(alpha = 0.22f), style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
        drawPath(
            path = gearPath,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.45f), tint.copy(alpha = 0.28f), Color(0xFF344058).copy(alpha = 0.6f))
            )
        )
        drawPath(gearPath, color = tint, style = Stroke(width = w * 0.032f, join = StrokeJoin.Round))
        drawCircle(color = Color(0xFF0A0E16), radius = w * 0.145f, center = Offset(cx, cy))
        drawCircle(color = tint, radius = w * 0.145f, center = Offset(cx, cy), style = Stroke(width = w * 0.032f))
    }
}

@Composable
fun MiniWaveformHeaderAccent(
    color: Color,
    isLeft: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 36.dp, height = 24.dp)) {
        val heights = if (isLeft) listOf(0.15f, 0.35f, 0.72f, 0.45f, 0.92f, 0.55f, 0.28f)
        else listOf(0.28f, 0.55f, 0.92f, 0.45f, 0.72f, 0.35f, 0.15f)
        val cy = size.height / 2f
        val step = size.width / (heights.size + 1)
        heights.forEachIndexed { idx, r ->
            val x = step * (idx + 1)
            val hh = (size.height * r) * 0.46f
            drawLine(
                color = color.copy(alpha = 0.32f),
                start = Offset(x, cy - hh),
                end = Offset(x, cy + hh),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(x, cy - hh),
                end = Offset(x, cy + hh),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun SpinningVinylThumbnail(
    rotationDegrees: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(46.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f - 2f
        rotate(rotationDegrees, pivot = Offset(cx, cy)) {
            drawCircle(Color(0xFF0A0C12), radius = r, center = Offset(cx, cy))
            drawCircle(Color(0x44FFFFFF), radius = r, center = Offset(cx, cy), style = Stroke(1.5f))
            drawCircle(Color(0x28FFFFFF), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(1f))
            drawCircle(Color(0x28FFFFFF), radius = r * 0.58f, center = Offset(cx, cy), style = Stroke(1f))
            // Specular arc highlight
            drawArc(
                color = accentColor.copy(alpha = 0.65f),
                startAngle = -35f,
                sweepAngle = 70f,
                useCenter = false,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )
            drawCircle(accentColor, radius = r * 0.34f, center = Offset(cx, cy))
            drawCircle(Color.Black, radius = r * 0.1f, center = Offset(cx, cy))
        }
    }
}
