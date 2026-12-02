package com.aira.delhi.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = IceBlueSurface,
    onPrimaryContainer = NavyPrimary,
    secondary = GreenAccent,
    onSecondary = PureWhite,
    secondaryContainer = MintSurface,
    onSecondaryContainer = GreenAccent,
    tertiary = BlueAccent,
    onTertiary = PureWhite,
    background = SoftGrayBg,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = IceBlueSurface,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = Color(0xFFC62828),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF56B4E9),
    onPrimary = DarkBg,
    primaryContainer = DarkCard,
    onPrimaryContainer = DarkTextPrimary,
    secondary = Color(0xFF4ADE80),
    onSecondary = DarkBg,
    secondaryContainer = Color(0xFF153226),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFF7DD3FC),
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCard,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF2B3E52),
    error = Color(0xFFF87171),
)

@Composable
fun AiraTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
