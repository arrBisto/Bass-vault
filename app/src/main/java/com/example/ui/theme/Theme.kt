package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NeonThemePalette(
    val songsColor: Color = ElectricCyan,
    val albumsColor: Color = NeonMagenta,
    val artistsColor: Color = CyberPurple,
    val playlistsColor: Color = AcidGreen,
    val djBoothColor: Color = ElectricGold,
    val settingsColor: Color = IceSilver
)

val LocalNeonPalette = staticCompositionLocalOf { NeonThemePalette() }

private val BassVaultColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OledBlack,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    tertiary = CyberPurple,
    onTertiary = TextPrimary,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = GlassBase,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    outline = ElectricCyan.copy(alpha = 0.6f),
    error = EqCrimson,
    onError = TextPrimary
)

@Composable
fun BassVaultTheme(
    palette: NeonThemePalette = NeonThemePalette(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalNeonPalette provides palette) {
        MaterialTheme(
            colorScheme = BassVaultColorScheme.copy(
                primary = palette.songsColor,
                secondary = palette.albumsColor,
                tertiary = palette.artistsColor
            ),
            typography = BassVaultTypography,
            content = content
        )
    }
}
