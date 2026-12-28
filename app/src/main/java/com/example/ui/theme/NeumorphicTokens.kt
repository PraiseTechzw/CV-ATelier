package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class NeumorphicPalette(
    val isDark: Boolean,
    val background: Color,
    val surfaceRaised: Color,
    val surfaceRecessed: Color,
    val shadowLight: Color,
    val shadowDark: Color,
    val surfaceBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimary: Color,
    val accent: Color,
    val accentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val divider: Color,
)

@Immutable
data class NeumorphicTokens(
    val radiusSmall: Dp = 12.dp,
    val radiusMedium: Dp = 18.dp,
    val radiusLarge: Dp = 24.dp,
    val radiusPill: Dp = 50.dp,
    val elevationSubtle: Dp = 4.dp,
    val elevationMedium: Dp = 7.dp,
    val elevationHigh: Dp = 11.dp,
    val spaceXs: Dp = 4.dp,
    val spaceSm: Dp = 8.dp,
    val spaceMd: Dp = 16.dp,
    val spaceLg: Dp = 24.dp,
    val spaceXl: Dp = 32.dp,
)

val LightNeumorphicPalette = NeumorphicPalette(
    isDark = false,
    background = LightBgBase,
    surfaceRaised = LightSurfaceRaised,
    surfaceRecessed = LightSurfaceRecessed,
    shadowLight = LightShadowTop,
    shadowDark = LightShadowBottom,
    surfaceBorder = LightSurfaceBorder,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    primary = LightPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimary = LightOnPrimary,
    accent = LightSecondary,
    accentContainer = LightSecondaryContainer,
    success = LightSuccess,
    successContainer = LightSuccessContainer,
    warning = LightWarning,
    warningContainer = LightWarningContainer,
    error = LightError,
    errorContainer = LightErrorContainer,
    divider = LightShadowBottom.copy(alpha = 0.45f),
)

val DarkNeumorphicPalette = NeumorphicPalette(
    isDark = true,
    background = DarkBgBase,
    surfaceRaised = DarkSurfaceRaised,
    surfaceRecessed = DarkSurfaceRecessed,
    shadowLight = DarkShadowTop,
    shadowDark = DarkShadowBottom,
    surfaceBorder = DarkSurfaceBorder,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textTertiary = DarkTextTertiary,
    primary = DarkPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimary = DarkOnPrimary,
    accent = DarkSecondary,
    accentContainer = DarkSecondaryContainer,
    success = DarkSuccess,
    successContainer = DarkSuccessContainer,
    warning = DarkWarning,
    warningContainer = DarkWarningContainer,
    error = DarkError,
    errorContainer = DarkErrorContainer,
    divider = DarkShadowTop.copy(alpha = 0.6f),
)

val LocalNeumorphicPalette = staticCompositionLocalOf { LightNeumorphicPalette }
val LocalNeumorphicTokens = staticCompositionLocalOf { NeumorphicTokens() }
