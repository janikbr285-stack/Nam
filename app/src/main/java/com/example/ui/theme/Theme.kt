package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MidnightDarkScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimaryDark,
    primaryContainer = DeepPurple,
    onPrimaryContainer = TextPrimaryDark,
    secondary = SoftViolet,
    onSecondary = MidnightBlack,
    tertiary = NeonCyan,
    background = MidnightBlack,
    onBackground = TextPrimaryDark,
    surface = MidnightCharcoal,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightSurface,
    onSurfaceVariant = TextMutedDark,
    outline = MidnightOutline,
)

private val MidnightLightScheme = lightColorScheme(
    primary = DeepPurple,
    onPrimary = LightSurface,
    primaryContainer = SoftViolet,
    onPrimaryContainer = TextPrimaryLight,
    secondary = ElectricViolet,
    onSecondary = LightSurface,
    tertiary = NeonCyan,
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCanvas,
    onSurfaceVariant = TextMutedLight,
    outline = LightOutline,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MidnightDarkScheme else MidnightLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
