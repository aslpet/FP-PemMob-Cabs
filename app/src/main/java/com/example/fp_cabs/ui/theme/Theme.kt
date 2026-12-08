package com.example.fp_cabs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode

@Immutable
data class CabsExtendedColors(
    val aiAccent: Color,
    val aiContainer: Color,
    val onAiContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val outlineStrong: Color,
    val textMuted: Color
)

private val LightExtendedColors = CabsExtendedColors(
    aiAccent = LightAiAccent,
    aiContainer = LightAiContainer,
    onAiContainer = LightOnAiContainer,
    success = LightSuccess,
    successContainer = LightSuccessContainer,
    warning = LightWarning,
    warningContainer = LightWarningContainer,
    outlineStrong = LightOutlineStrong,
    textMuted = LightTextMuted
)

private val DarkExtendedColors = CabsExtendedColors(
    aiAccent = DarkAiAccent,
    aiContainer = DarkAiContainer,
    onAiContainer = DarkOnAiContainer,
    success = DarkSuccess,
    successContainer = DarkSuccessContainer,
    warning = DarkWarning,
    warningContainer = DarkWarningContainer,
    outlineStrong = DarkOutlineStrong,
    textMuted = DarkTextMuted
)

val LocalCabsColors = staticCompositionLocalOf { LightExtendedColors }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightAiAccent,
    onSecondary = Color.White,
    secondaryContainer = LightAiContainer,
    onSecondaryContainer = LightOnAiContainer,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineStrong,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    // Tanpa ini dialog, menu dan sheet memakai warna bawaan Material (ungu muda).
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkAiAccent,
    onSecondary = Color.Black,
    secondaryContainer = DarkAiContainer,
    onSecondaryContainer = DarkOnAiContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineStrong,
    error = DarkError,
    onError = Color.Black,
    errorContainer = DarkErrorContainer,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceVariant
)

/**
 * Skala radius Cabs. Layar mengambil bentuk lewat `MaterialTheme.shapes.*`,
 * bukan `RoundedCornerShape(n)` langsung. Untuk chip/pill pakai `CircleShape`.
 * - small (12): input, tombol, ubin ikon
 * - medium (16): kartu di dalam kartu, baris daftar, panel kecil
 * - large (20): kartu utama
 * - extraLarge (28): dialog, bottom sheet, overlay
 */
private val CabsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CabsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalCabsColors provides extendedColors,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CabsTypography,
            shapes = CabsShapes,
            content = content
        )
    }
}
