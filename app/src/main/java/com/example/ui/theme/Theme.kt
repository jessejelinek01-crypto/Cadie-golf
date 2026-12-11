package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CaddieColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = PureBlack,
    primaryContainer = NeonGreenDim,
    onPrimaryContainer = NeonGreen,
    secondary = TelemetryCyan,
    onSecondary = PureBlack,
    secondaryContainer = SurfaceHighlight,
    onSecondaryContainer = CrispWhite,
    tertiary = AlertAmber,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = CrispWhite,
    surface = ElevatedBlack,
    onSurface = CrispWhite,
    surfaceVariant = SurfacePanel,
    onSurfaceVariant = MutedSilver,
    outline = SurfaceBorder,
    outlineVariant = SurfaceBorder,
    error = AlertRed,
    onError = CrispWhite
)

private val CaddieShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CaddieLabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CaddieColorScheme,
        typography = CaddieTypography,
        shapes = CaddieShapes,
        content = content
    )
}
