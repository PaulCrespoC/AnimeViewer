package com.devstdio.animeviewer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AnimeViewerTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = Accent,
        onPrimary = TextPrimary,
        primaryContainer = AccentDeep,
        onPrimaryContainer = TextPrimary,
        inversePrimary = AccentBright,
        secondary = Gold,
        onSecondary = Ink,
        secondaryContainer = SurfaceHigh,
        onSecondaryContainer = TextPrimary,
        tertiary = Mint,
        onTertiary = Ink,
        tertiaryContainer = SurfaceRaised,
        onTertiaryContainer = TextPrimary,
        background = Ink,
        onBackground = TextPrimary,
        surface = SurfaceDark,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceRaised,
        onSurfaceVariant = TextSecondary,
        inverseSurface = TextPrimary,
        inverseOnSurface = Ink,
        error = Danger,
        onError = Ink,
        errorContainer = AccentDeep,
        onErrorContainer = TextPrimary,
        border = Line,
        borderVariant = LineSoft,
        scrim = Ink,
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TvTypography,
        shapes = shapes,
        content = content,
    )
}
