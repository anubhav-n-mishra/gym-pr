package com.gympr.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// The app is deliberately dark-first — the design leans into a bold,
// gym-appropriate dark aesthetic rather than following system light/dark
// mode. isSystemInDarkTheme() is intentionally unused here for now (kept as
// a visible TODO) in case you later want to support a light variant.
private val GymprColorScheme = darkColorScheme(
    primary = AccentLime,
    onPrimary = Background,
    background = Background,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle
)

@Composable
fun GymprTheme(
    darkTheme: Boolean = true, // forced dark for now — see note above
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GymprColorScheme,
        typography = GymprTypography,
        content = content
    )
}
