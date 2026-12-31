package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralContainer,
    onPrimaryContainer = OnCoralContainer,
    secondary = BasilGreen,
    onSecondary = Color.White,
    secondaryContainer = BasilContainer,
    onSecondaryContainer = OnBasilContainer,
    tertiary = AmberAccent,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = CreamBg,
    onBackground = EspressoInk,
    surface = CrispWhite,
    onSurface = EspressoInk,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = EspressoSecondary,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = Color(0xFFFCFBF8),
    surfaceContainer = WarmSandSurface,
    surfaceContainerHigh = WarmSandHigh,
    surfaceContainerHighest = Color(0xFFDFD8CA),
    outline = WarmOutline,
    outlineVariant = WarmOutlineSubtle,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = CoralLight,
    onPrimary = Color(0xFF4A1405),
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = OnCoralContainerDark,
    secondary = BasilLight,
    onSecondary = Color(0xFF06321D),
    secondaryContainer = BasilContainerDark,
    onSecondaryContainer = OnBasilContainerDark,
    tertiary = AmberLight,
    onTertiary = Color(0xFF3E2402),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = NightBg,
    onBackground = InkLight,
    surface = NightSurface,
    onSurface = InkLight,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = InkLightSecondary,
    surfaceContainerLowest = Color(0xFF0E0E11),
    surfaceContainerLow = Color(0xFF17181C),
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHighest,
    outline = NightOutline,
    outlineVariant = NightOutlineSubtle,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

val SwiftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SwiftDropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SwiftTypography,
        shapes = SwiftShapes,
        content = content,
    )
}
