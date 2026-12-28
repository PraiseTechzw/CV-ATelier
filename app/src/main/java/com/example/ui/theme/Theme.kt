package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightTextPrimary,
    secondary = LightSecondary,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightTextPrimary,
    tertiary = LightTertiary,
    background = LightBgBase,
    onBackground = LightTextPrimary,
    surface = LightSurfaceRaised,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceRecessed,
    onSurfaceVariant = LightTextSecondary,
    error = LightError,
    onError = LightOnPrimary,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightError,
    outline = LightShadowBottom,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkSecondary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkTertiary,
    background = DarkBgBase,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceRaised,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceRecessed,
    onSurfaceVariant = DarkTextSecondary,
    error = DarkError,
    onError = DarkOnPrimary,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkError,
    outline = DarkShadowTop,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

object NeumorphicTheme {
    val palette: NeumorphicPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalNeumorphicPalette.current

    val tokens: NeumorphicTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalNeumorphicTokens.current
}

@Composable
fun CVAtelierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val neuPalette = if (darkTheme) DarkNeumorphicPalette else LightNeumorphicPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalNeumorphicPalette provides neuPalette,
        LocalNeumorphicTokens provides NeumorphicTokens(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
