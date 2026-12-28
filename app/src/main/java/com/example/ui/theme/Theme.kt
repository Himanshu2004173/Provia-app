package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ProviaLightColorScheme = lightColorScheme(
    primary = ProviaBlue,
    onPrimary = ProviaWhite,
    primaryContainer = ProviaIce,
    onPrimaryContainer = ProviaBlueDark,
    secondary = ProviaSky,
    onSecondary = ProviaWhite,
    secondaryContainer = ProviaIceLight,
    onSecondaryContainer = ProviaNavy,
    tertiary = FarmerAccent,
    onTertiary = ProviaWhite,
    tertiaryContainer = FarmerContainer,
    onTertiaryContainer = ProviaNavy,
    background = ProviaCanvas,
    onBackground = ProviaNavy,
    surface = ProviaWhite,
    onSurface = ProviaNavy,
    surfaceVariant = ProviaSurfaceSubtle,
    onSurfaceVariant = ProviaSlate,
    surfaceContainerLowest = ProviaWhite,
    surfaceContainerLow = ColorTokens.SurfaceLow,
    surfaceContainer = ProviaCanvas,
    surfaceContainerHigh = ProviaSurfaceSubtle,
    surfaceContainerHighest = ProviaOutlineVariant,
    outline = ProviaOutline,
    outlineVariant = ProviaOutlineVariant,
    error = ProviaError,
    onError = ProviaWhite,
    errorContainer = ProviaErrorContainer,
    onErrorContainer = ProviaError,
)

private object ColorTokens {
    val SurfaceLow = androidx.compose.ui.graphics.Color(0xFFF9FBFF)
}

val ProviaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ProviaTheme(
    content: @Composable () -> Unit,
) {
    // Always preserve PROVIA's crisp White & Blue brand palette
    MaterialTheme(
        colorScheme = ProviaLightColorScheme,
        typography = ProviaTypography,
        shapes = ProviaShapes,
        content = content,
    )
}
