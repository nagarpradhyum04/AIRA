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

private val CharcoalColorScheme = darkColorScheme(
    primary = CopperAmber,
    onPrimary = CharcoalBg,
    primaryContainer = CharcoalCard,
    onPrimaryContainer = CreamText,
    secondary = EcoCabGreen,
    onSecondary = CharcoalBg,
    secondaryContainer = Color(0xFF23331A),
    onSecondaryContainer = Color(0xFFC4EB9D),
    tertiary = WarmSand,
    onTertiary = CharcoalBg,
    background = CharcoalBg,
    onBackground = CreamText,
    surface = CharcoalSurface,
    onSurface = CreamText,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = MutedSandText,
    outline = CharcoalBorder,
    error = Color(0xFFF87171),
)

@Composable
fun AiraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) CharcoalColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
