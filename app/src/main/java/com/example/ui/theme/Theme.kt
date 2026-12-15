package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val IndustrialDarkColorScheme = darkColorScheme(
    primary = AccentOrange,
    onPrimary = TextPrimary,
    secondary = MonkeyGreen,
    onSecondary = PanelDark,
    tertiary = AccentYellow,
    background = PanelDark,
    onBackground = TextPrimary,
    surface = PanelMid,
    onSurface = TextPrimary,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = TextMuted,
    outline = PanelBorder,
    error = DangerRed
)

private val IndustrialShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(4.dp)
)

@Composable
fun MonkeyPlaygroundTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = IndustrialDarkColorScheme,
        typography = AppTypography,
        shapes = IndustrialShapes,
        content = content
    )
}
