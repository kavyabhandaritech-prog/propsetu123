package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = EmeraldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    background = SandstoneBackground,
    onBackground = OnSurfaceInk,
    surface = SurfaceWhite,
    onSurface = OnSurfaceInk,
    surfaceTint = SurfaceWhite,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceWhite,
    surfaceContainerHighest = SurfaceVariantSlate,
    surfaceVariant = SurfaceVariantSlate,
    onSurfaceVariant = OnSurfaceMuted,
    outline = OutlineHairline,
    outlineVariant = Color(0xFFDCDEE1),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerRose,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = DarkNavyPrimary,
    onPrimary = Color(0xFF17181A),
    primaryContainer = DarkNavyContainer,
    onPrimaryContainer = Color(0xFF17181A),
    secondary = DarkAmberSecondary,
    onSecondary = Color(0xFF17181A),
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = Color(0xFFF4F4F2),
    tertiary = DarkEmeraldTertiary,
    onTertiary = Color(0xFF17181A),
    tertiaryContainer = DarkEmeraldContainer,
    onTertiaryContainer = Color(0xFFF4F4F2),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceTint = DarkSurface,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceVariant,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF3A3C41),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val VyaparShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun PropSetuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = VyaparTypography,
        shapes = VyaparShapes,
        content = content
    )
}
