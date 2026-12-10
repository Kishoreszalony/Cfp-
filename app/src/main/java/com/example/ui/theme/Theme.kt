package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = DeepIndigo,
    onPrimary = Color.White,
    primaryContainer = IndigoSoftLight,
    onPrimaryContainer = DeepIndigo,
    secondary = Vermilion,
    onSecondary = Color.White,
    secondaryContainer = VermilionSoftLight,
    onSecondaryContainer = Vermilion,
    tertiary = ForestSuccess,
    onTertiary = Color.White,
    tertiaryContainer = ForestSuccessLight,
    onTertiaryContainer = ForestSuccess,
    background = PaperWhite,
    onBackground = InkPrimary,
    surface = PaperWhite,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = InkMuted,
    outline = PaperBorder,
    error = Vermilion,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = IndigoTintDark,
    onPrimary = DeepIndigoDark,
    primaryContainer = IndigoSoftDark,
    onPrimaryContainer = NightInk,
    secondary = VermilionDark,
    onSecondary = Color.White,
    secondaryContainer = VermilionSoftDark,
    onSecondaryContainer = VermilionDark,
    tertiary = ForestSuccessDark,
    onTertiary = ForestSuccessDarkBg,
    tertiaryContainer = ForestSuccessDarkBg,
    onTertiaryContainer = ForestSuccessDark,
    background = NightBg,
    onBackground = NightInk,
    surface = NightCard,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightMuted,
    outline = NightBorder,
    error = VermilionDark,
    onError = Color.White
)

@Composable
fun CfpDeskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CfpTypography,
        content = content
    )
}
