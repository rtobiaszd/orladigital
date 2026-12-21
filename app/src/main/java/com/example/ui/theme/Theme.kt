package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOutlineSoft = androidx.compose.ui.graphics.Color(0xFFDCE4E7)

// High-contrast sunlight-optimized light color scheme (intentionally light for outdoor beach readability)
private val OrlaLightColorScheme = lightColorScheme(
    primary = OrlaNavy,
    onPrimary = OrlaSurfaceWhite,
    primaryContainer = OrlaNavyContainer,
    onPrimaryContainer = OrlaOnNavyContainer,
    secondary = OrlaTeal,
    onSecondary = OrlaSurfaceWhite,
    secondaryContainer = OrlaTealContainer,
    onSecondaryContainer = OrlaOnTealContainer,
    tertiary = OrlaSun,
    onTertiary = OrlaSurfaceWhite,
    tertiaryContainer = OrlaSunContainer,
    onTertiaryContainer = OrlaOnSunContainer,
    background = OrlaSandBg,
    onBackground = OrlaInk,
    surface = OrlaSurfaceWhite,
    onSurface = OrlaInk,
    surfaceVariant = OrlaSurfaceAlt,
    onSurfaceVariant = OrlaInkMuted,
    outline = OrlaOutline,
    outlineVariant = ColorOutlineSoft,
    error = StatusIrregularRed,
    onError = OrlaSurfaceWhite,
    errorContainer = StatusIrregularRedBg,
    onErrorContainer = StatusIrregularRedDark
)

val OrlaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OrlaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrlaLightColorScheme,
        typography = OrlaTypography,
        shapes = OrlaShapes,
        content = content
    )
}
