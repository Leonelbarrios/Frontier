package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrontlineDarkColorScheme = darkColorScheme(
    primary = BrassAmber,
    onPrimary = IronBackground,
    primaryContainer = OliveMuted,
    onPrimaryContainer = TextPrimary,
    secondary = OliveTactical,
    onSecondary = IronBackground,
    secondaryContainer = IronSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = AlliedCyan,
    onTertiary = IronBackground,
    background = IronBackground,
    onBackground = TextPrimary,
    surface = IronSurface,
    onSurface = TextPrimary,
    surfaceVariant = IronSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = BorderSteel,
    error = AxisCrimson,
    onError = TextPrimary
)

private val FrontlineShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun FrontlineTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FrontlineDarkColorScheme,
        typography = Typography,
        shapes = FrontlineShapes,
        content = content
    )
}
