package com.example.n1readinglock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = SumiIndigo,
    onPrimary = Color.White,
    primaryContainer = SumiIndigoContainer,
    onPrimaryContainer = SumiIndigo,
    secondary = ShuiroAccent,
    onSecondary = Color.White,
    secondaryContainer = ShuiroContainer,
    onSecondaryContainer = ShuiroAccent,
    tertiary = MatchaPass,
    onTertiary = Color.White,
    tertiaryContainer = MatchaContainer,
    onTertiaryContainer = MatchaPass,
    background = WashiBackground,
    onBackground = SumiInk,
    surface = WashiSurface,
    onSurface = SumiInk,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = SumiMuted,
    outline = WashiOutline,
    outlineVariant = WashiOutline,
    error = ShuiroAccent,
    errorContainer = ShuiroContainer,
    onErrorContainer = ShuiroAccent
)

private val DarkColorScheme = darkColorScheme(
    primary = NightIndigo,
    onPrimary = Color(0xFF0B1F38),
    primaryContainer = NightIndigoContainer,
    onPrimaryContainer = NightIndigo,
    secondary = NightShuiro,
    onSecondary = Color(0xFF31120B),
    secondaryContainer = NightShuiroContainer,
    onSecondaryContainer = NightShuiro,
    tertiary = NightMatcha,
    onTertiary = Color(0xFF0E291C),
    tertiaryContainer = NightMatchaContainer,
    onTertiaryContainer = NightMatcha,
    background = NightBackground,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightMuted,
    outline = NightOutline,
    outlineVariant = NightOutline,
    error = NightShuiro,
    errorContainer = NightShuiroContainer,
    onErrorContainer = NightShuiro
)

@Composable
fun N1ReadingLockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
