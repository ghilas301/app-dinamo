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

private val DinamoDarkColorScheme = darkColorScheme(
    primary = DinamoOrangeBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF431407),
    onPrimaryContainer = DinamoOrangeContainer,
    secondary = Color(0xFF38BDF8),
    onSecondary = DinamoNavy900,
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = DinamoEmerald,
    onTertiary = Color.White,
    tertiaryContainer = DinamoEmeraldDark,
    onTertiaryContainer = DinamoEmeraldContainer,
    background = SlateSurfaceDark,
    onBackground = Color(0xFFF8FAFC),
    surface = SlateCardDark,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF283548),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = SlateOutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val DinamoLightColorScheme = lightColorScheme(
    primary = DinamoNavy900,
    onPrimary = Color.White,
    primaryContainer = DinamoCobaltLight,
    onPrimaryContainer = DinamoNavy900,
    secondary = DinamoOrange,
    onSecondary = Color.White,
    secondaryContainer = DinamoOrangeContainer,
    onSecondaryContainer = DinamoOrangeDarkText,
    tertiary = DinamoEmerald,
    onTertiary = Color.White,
    tertiaryContainer = DinamoEmeraldContainer,
    onTertiaryContainer = DinamoEmeraldDark,
    background = SlateSurfaceLight,
    onBackground = SlateTextPrimary,
    surface = Color.White,
    onSurface = SlateTextPrimary,
    surfaceVariant = SlateSurfaceVariantLight,
    onSurfaceVariant = SlateTextSecondary,
    outline = SlateOutlineLight,
    error = DinamoRose,
    onError = Color.White,
    errorContainer = DinamoRoseContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

val DinamoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DinamoSportTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DinamoDarkColorScheme else DinamoLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DinamoShapes,
        content = content
    )
}
