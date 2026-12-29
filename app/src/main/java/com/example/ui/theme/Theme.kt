package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NewsReelDarkColorScheme = darkColorScheme(
    primary = BroadcastRed,
    onPrimary = InkPrimary,
    primaryContainer = BroadcastRedDim,
    onPrimaryContainer = InkPrimary,
    secondary = CaptionAmber,
    onSecondary = StudioObsidian,
    secondaryContainer = CaptionAmberDim,
    onSecondaryContainer = CaptionAmber,
    tertiary = VoiceCyan,
    onTertiary = StudioObsidian,
    tertiaryContainer = VoiceCyanDim,
    onTertiaryContainer = VoiceCyan,
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceHigh,
    error = BroadcastRed,
    onError = InkPrimary
)

private val NewsReelLightColorScheme = lightColorScheme(
    primary = Color(0xFFD9261C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFFB46900),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE6BF),
    onSecondaryContainer = Color(0xFF361F00),
    tertiary = Color(0xFF007B8A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCF5FA),
    onTertiaryContainer = Color(0xFF00363D),
    background = LightCanvas,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightBorder,
    outlineVariant = LightSurfaceHigh,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NewsReelStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NewsReelDarkColorScheme else NewsReelLightColorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}

