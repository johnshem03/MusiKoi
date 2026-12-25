package com.ukoi.musikoi.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MusiKoiColorPalette(
    val canvas: Color = MatteBlackCanvas,
    val surface: Color = MatteCharcoalSurface,
    val elevatedSurface: Color = ElevatedMatteSurface,
    val hairline: Color = HairlineBorder,
    val glassSidebarTint: Color = FrostedGlassSidebarTint,
    val accent: Color = HotRodRed,
    val accentGlow: Color = RacingRedGlow,
    val accentSubtle: Color = HotRodRedSubtle,
    val textPrimary: Color = PrimaryTextActive,
    val textSecondary: Color = SecondaryText,
    val textInactive: Color = MutedGraphiteInactive,
    val scrim: Color = ScrimBlack
)

val LocalMusiKoiColors = staticCompositionLocalOf { MusiKoiColorPalette() }

object MusiKoiTheme {
    val colors: MusiKoiColorPalette
        @Composable
        get() = LocalMusiKoiColors.current
}

private val MusiKoiDarkColorScheme = darkColorScheme(
    primary = HotRodRed,
    onPrimary = PrimaryTextActive,
    secondary = RacingRedGlow,
    onSecondary = PrimaryTextActive,
    background = MatteBlackCanvas,
    onBackground = PrimaryTextActive,
    surface = MatteCharcoalSurface,
    onSurface = PrimaryTextActive,
    surfaceVariant = ElevatedMatteSurface,
    onSurfaceVariant = SecondaryText,
    outline = HairlineBorder
)

@Composable
fun MatteBlackRedTheme(
    content: @Composable () -> Unit
) {
    val palette = MusiKoiColorPalette()
    CompositionLocalProvider(LocalMusiKoiColors provides palette) {
        MaterialTheme(
            colorScheme = MusiKoiDarkColorScheme,
            typography = MusiKoiTypography.materialTypography,
            content = content
        )
    }
}
