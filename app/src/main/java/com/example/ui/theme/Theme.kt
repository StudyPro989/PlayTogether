package com.example.ui.theme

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

enum class AppThemeMode {
    DARK_NEON,
    LIGHT,
    HIGH_CONTRAST
}

@Immutable
data class PlayTogetherExtendedColors(
    val canvas: Color,
    val cardSurface: Color,
    val controlWell: Color,
    val neonBorder: Color,
    val electricBlue: Color,
    val neonPurple: Color,
    val cyan: Color,
    val verifiedGreen: Color,
    val warningAmber: Color,
    val errorCoral: Color,
    val isHighContrast: Boolean
)

val LocalPlayTogetherColors = staticCompositionLocalOf {
    PlayTogetherExtendedColors(
        canvas = DeepBlack,
        cardSurface = DarkNavy,
        controlWell = CharcoalSurface,
        neonBorder = BorderSubtleDark,
        electricBlue = ElectricBlue,
        neonPurple = NeonPurple,
        cyan = NeonCyan,
        verifiedGreen = NeonGreen,
        warningAmber = WarningAmber,
        errorCoral = ErrorCoral,
        isHighContrast = false
    )
}

private val DarkNeonColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElevatedSlate,
    onPrimaryContainer = NeonCyan,
    secondary = NeonPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2B1D4A),
    onSecondaryContainer = Color(0xFFE6CCFF),
    tertiary = NeonCyan,
    onTertiary = DeepBlack,
    background = DeepBlack,
    onBackground = TextPrimaryDark,
    surface = DarkNavy,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderSubtleDark,
    error = ErrorCoral,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = CobaltBlue,
    secondary = DeepViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0DFFF),
    onSecondaryContainer = DeepViolet,
    tertiary = TealCyan,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightCard,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderSubtleLight,
    error = ErrorRedLight,
    onError = Color.White
)

private val HighContrastColorScheme = darkColorScheme(
    primary = HcCyan,
    onPrimary = HcBlack,
    primaryContainer = HcSurface,
    onPrimaryContainer = HcWhite,
    secondary = Color(0xFFD980FF),
    onSecondary = HcBlack,
    tertiary = HcGreen,
    onTertiary = HcBlack,
    background = HcBlack,
    onBackground = HcWhite,
    surface = HcSurface,
    onSurface = HcWhite,
    surfaceVariant = Color(0xFF161A26),
    onSurfaceVariant = HcWhite,
    outline = HcWhite,
    error = HcRed,
    onError = HcBlack
)

private val DarkNeonExtended = PlayTogetherExtendedColors(
    canvas = DeepBlack,
    cardSurface = DarkNavy,
    controlWell = CharcoalSurface,
    neonBorder = BorderSubtleDark,
    electricBlue = ElectricBlue,
    neonPurple = NeonPurple,
    cyan = NeonCyan,
    verifiedGreen = NeonGreen,
    warningAmber = WarningAmber,
    errorCoral = ErrorCoral,
    isHighContrast = false
)

private val LightExtended = PlayTogetherExtendedColors(
    canvas = LightCanvas,
    cardSurface = LightCard,
    controlWell = LightSurfaceVariant,
    neonBorder = BorderSubtleLight,
    electricBlue = CobaltBlue,
    neonPurple = DeepViolet,
    cyan = TealCyan,
    verifiedGreen = VerifiedGreenLight,
    warningAmber = WarningAmberLight,
    errorCoral = ErrorRedLight,
    isHighContrast = false
)

private val HighContrastExtended = PlayTogetherExtendedColors(
    canvas = HcBlack,
    cardSurface = HcSurface,
    controlWell = Color(0xFF161A26),
    neonBorder = HcWhite,
    electricBlue = HcCyan,
    neonPurple = Color(0xFFD980FF),
    cyan = HcCyan,
    verifiedGreen = HcGreen,
    warningAmber = HcAmber,
    errorCoral = HcRed,
    isHighContrast = true
)

val PlayTogetherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PlayTogetherTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_NEON,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK_NEON -> DarkNeonColorScheme
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.HIGH_CONTRAST -> HighContrastColorScheme
    }
    val extendedColors = when (themeMode) {
        AppThemeMode.DARK_NEON -> DarkNeonExtended
        AppThemeMode.LIGHT -> LightExtended
        AppThemeMode.HIGH_CONTRAST -> HighContrastExtended
    }

    CompositionLocalProvider(LocalPlayTogetherColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlayTogetherTypography,
            shapes = PlayTogetherShapes,
            content = content
        )
    }
}
