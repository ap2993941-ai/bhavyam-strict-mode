package com.disciplinedminds.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PastelSkyColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = Color.White,
    primaryContainer = SkySurfaceVariant,
    onPrimaryContainer = SkyPrimaryDeep,
    secondary = SkySecondary,
    onSecondary = Color.White,
    secondaryContainer = SkyChipBg,
    onSecondaryContainer = SkyPrimaryDeep,
    tertiary = SkySuccessText,
    onTertiary = Color.White,
    tertiaryContainer = SkySuccessBg,
    onTertiaryContainer = SkySuccessText,
    error = SkyDangerText,
    onError = Color.White,
    errorContainer = SkyDangerBg,
    onErrorContainer = SkyDangerText,
    background = SkyBackground,
    onBackground = SkyTextPrimary,
    surface = SkySurface,
    onSurface = SkyTextPrimary,
    surfaceVariant = SkySurfaceVariant,
    onSurfaceVariant = SkyTextSecondary,
    outline = SkyBorder
)

@Composable
fun DisciplinedMindsTheme(
    @Suppress("UNUSED_PARAMETER") useDarkTheme: Boolean = false,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PastelSkyColorScheme,
        typography = Typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8),
            small = RoundedCornerShape(12),
            medium = RoundedCornerShape(16),
            large = RoundedCornerShape(22),
            extraLarge = RoundedCornerShape(28)
        ),
        content = content
    )
}
