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

private val LightColorScheme = lightColorScheme(
    primary = PlumPrimary,
    onPrimary = Color.White,
    primaryContainer = PlumContainer,
    onPrimaryContainer = OnPlumContainer,
    secondary = RoseSecondary,
    onSecondary = Color.White,
    secondaryContainer = RoseContainer,
    onSecondaryContainer = OnRoseContainer,
    tertiary = TealHealthcare,
    onTertiary = Color.White,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = OnTealContainer,
    background = PorcelainBg,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSoftTint,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSoft,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPurplePrimary,
    onPrimary = DarkOnPurplePrimary,
    primaryContainer = DarkPurpleContainer,
    onPrimaryContainer = DarkOnPurpleContainer,
    secondary = DarkMagentaSecondary,
    onSecondary = DarkOnMagentaSecondary,
    secondaryContainer = DarkMagentaContainer,
    onSecondaryContainer = DarkOnMagentaContainer,
    tertiary = DarkTealTertiary,
    onTertiary = Color(0xFF003730),
    tertiaryContainer = Color(0xFF005046),
    onTertiaryContainer = TealContainer,
    background = DarkBg,
    onBackground = Color(0xFFF8EEFF),
    surface = DarkSurface,
    onSurface = Color(0xFFF8EEFF),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFE1C4F2),
    surfaceContainer = Color(0xFF220B3A),
    surfaceContainerHigh = Color(0xFF2D0E4A),
    outline = DarkOutline,
    error = Color(0xFFFF89A6),
    onError = Color(0xFF5F0021)
)

val MomCareShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MomCareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MomCareTypography,
        shapes = MomCareShapes,
        content = content
    )
}
