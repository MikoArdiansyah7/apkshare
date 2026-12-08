package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiquidGlassColorScheme = darkColorScheme(
    primary = GlassEmeraldPrimary,
    onPrimary = GlassEmeraldOnPrimary,
    primaryContainer = GlassEmeraldPrimaryContainer,
    onPrimaryContainer = GlassEmeraldOnPrimaryContainer,
    secondary = GlassIceSecondary,
    onSecondary = GlassIceOnSecondary,
    secondaryContainer = GlassIceSecondaryContainer,
    onSecondaryContainer = GlassIceOnSecondaryContainer,
    tertiary = GlassCoralTertiary,
    onTertiary = GlassCoralOnTertiary,
    tertiaryContainer = GlassCoralTertiaryContainer,
    onTertiaryContainer = GlassCoralOnTertiaryContainer,
    background = Color.Transparent,
    onBackground = GlassOnSurface,
    surface = GlassSurface,
    onSurface = GlassOnSurface,
    surfaceVariant = GlassSurfaceMedium,
    onSurfaceVariant = GlassOnSurfaceVariant,
    surfaceContainerLowest = GlassSurfaceLowest,
    surfaceContainerLow = GlassSurfaceLow,
    surfaceContainer = GlassSurfaceMedium,
    surfaceContainerHigh = GlassSurfaceHigh,
    outline = GlassOutline,
    outlineVariant = GlassOutlineVariant,
    error = GlassError,
    errorContainer = GlassErrorContainer,
    onErrorContainer = GlassOnErrorContainer
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KirimApkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LiquidGlassColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
