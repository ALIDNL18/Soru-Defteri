package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = InkNavy,
    onPrimary = Color.White,
    primaryContainer = TytIndigoSoft,
    onPrimaryContainer = InkNavyDark,
    secondary = AytTeal,
    onSecondary = Color.White,
    secondaryContainer = AytTealSoft,
    onSecondaryContainer = Color(0xFF063D32),
    tertiary = WarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = WarmAmberSoft,
    onTertiaryContainer = Color(0xFF5A3400),
    background = PaperBackground,
    onBackground = InkOnPaper,
    surface = PaperSurface,
    onSurface = InkOnPaper,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
    error = PendingCoral,
    onError = Color.White,
    errorContainer = PendingCoralSoft,
    onErrorContainer = Color(0xFF6B230B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA7C1F7),
    onPrimary = Color(0xFF0C1F42),
    primaryContainer = Color(0xFF213763),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF7ED9C2),
    onSecondary = Color(0xFF00382C),
    secondaryContainer = Color(0xFF14483C),
    onSecondaryContainer = Color(0xFFB5F2E1),
    tertiary = Color(0xFFF3C378),
    onTertiary = Color(0xFF422A00),
    tertiaryContainer = Color(0xFF573B0B),
    onTertiaryContainer = Color(0xFFFFE5BA),
    background = NightBackground,
    onBackground = NightOnSurface,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF242B37),
    error = Color(0xFFFFA585),
    onError = Color(0xFF5A1D08),
    errorContainer = Color(0xFF4C2315),
    onErrorContainer = Color(0xFFFFDAD0)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun SoruDefteriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
