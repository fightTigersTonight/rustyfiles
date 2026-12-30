package com.rustyfiles.ferry.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class FerryColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
)

private val LightFerryColors = FerryColors(
    background = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFECEFF3),
    border = Color(0xFFE5E8EE),
    textPrimary = Color(0xFF111318),
    textSecondary = Color(0xFF667085),
    textTertiary = Color(0xFF98A2B3),
    accent = Color(0xFFFF6A1A),
    accentSoft = Color(0xFFFFF1E8),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF16A34A),
    successSoft = Color(0xFFEAF8EF),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEECEC),
)

private val DarkFerryColors = FerryColors(
    background = Color(0xFF0E1013),
    surface = Color(0xFF171A1F),
    surfaceMuted = Color(0xFF21252C),
    border = Color(0xFF262B34),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFF98A2B3),
    textTertiary = Color(0xFF6B7280),
    accent = Color(0xFFFF7A33),
    accentSoft = Color(0xFF2B1C14),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF22C55E),
    successSoft = Color(0xFF13261B),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0xFF2B1517),
)

val LocalFerryColors = staticCompositionLocalOf { LightFerryColors }

private val FerryTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun FerryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkFerryColors else LightFerryColors
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
        )
    }

    CompositionLocalProvider(LocalFerryColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FerryTypography,
            content = content,
        )
    }
}

object FerryUi {
    val colors: FerryColors
        @Composable get() = LocalFerryColors.current
}
