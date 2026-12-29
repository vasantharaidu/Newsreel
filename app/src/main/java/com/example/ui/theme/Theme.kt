package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NewsReelStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NewsReelDarkColorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}
