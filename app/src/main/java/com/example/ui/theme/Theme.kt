package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val WorkshopDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF00242E),
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = IceCyan,
    secondary = SignalTeal,
    onSecondary = Color(0xFF002924),
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = DiagnosticAmber,
    onTertiary = Color(0xFF2E1A00),
    tertiaryContainer = DiagnosticAmberBgDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = CarbonBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = SlateSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = SteelBorder,
    outlineVariant = Color(0xFF1E293B),
    error = DiagnosticRed,
    onError = Color.White,
    errorContainer = DiagnosticRedBgDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val WorkshopLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = Color(0xFF003554),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = DiagnosticAmberBgLight,
    onTertiaryContainer = Color(0xFF451A03),
    background = FrostBackground,
    onBackground = DeepNavyInk,
    surface = CrispWhiteSurface,
    onSurface = DeepNavyInk,
    surfaceVariant = CoolGrayContainer,
    onSurfaceVariant = SlateSecondaryText,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = DiagnosticRedBgLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

@Immutable
data class DiagnosticSemanticColors(
    val ok: Color,
    val okContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val fault: Color,
    val faultContainer: Color,
    val muted: Color,
    val isDark: Boolean
)

val LocalDiagnosticColors = staticCompositionLocalOf {
    DiagnosticSemanticColors(
        ok = DiagnosticGreen,
        okContainer = DiagnosticGreenBgDark,
        warn = DiagnosticAmber,
        warnContainer = DiagnosticAmberBgDark,
        fault = DiagnosticRed,
        faultContainer = DiagnosticRedBgDark,
        muted = DiagnosticMuted,
        isDark = true
    )
}

val WorkshopShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

enum class ThemeMode { DARK, LIGHT, SYSTEM }

@Composable
fun ArunObdProTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) WorkshopDarkColorScheme else WorkshopLightColorScheme
    val semanticColors = if (useDark) {
        DiagnosticSemanticColors(
            ok = DiagnosticGreen,
            okContainer = DiagnosticGreenBgDark,
            warn = DiagnosticAmber,
            warnContainer = DiagnosticAmberBgDark,
            fault = DiagnosticRed,
            faultContainer = DiagnosticRedBgDark,
            muted = DiagnosticMuted,
            isDark = true
        )
    } else {
        DiagnosticSemanticColors(
            ok = Color(0xFF059669),
            okContainer = DiagnosticGreenBgLight,
            warn = Color(0xFFD97706),
            warnContainer = DiagnosticAmberBgLight,
            fault = Color(0xFFDC2626),
            faultContainer = DiagnosticRedBgLight,
            muted = DiagnosticMuted,
            isDark = false
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalDiagnosticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = WorkshopShapes,
            content = content
        )
    }
}
