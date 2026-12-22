package com.example.ui.theme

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

@Immutable
data class JexoraExtendedColors(
    val cyanAccent: Color,
    val purpleAccent: Color,
    val electricBlue: Color,
    val verifiedGreen: Color,
    val warningAmber: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val heroGradientStart: Color,
    val heroGradientMid: Color,
    val heroGradientEnd: Color,
)

val LocalJexoraColors = staticCompositionLocalOf {
    JexoraExtendedColors(
        cyanAccent = CyberCyan,
        purpleAccent = NeonPurpleBright,
        electricBlue = ElectricBlueBright,
        verifiedGreen = VerifiedEmerald,
        warningAmber = WarningAmber,
        glassSurface = ElevatedNavy.copy(alpha = 0.85f),
        glassBorder = OutlineNavy.copy(alpha = 0.7f),
        heroGradientStart = DeepSpaceNavy,
        heroGradientMid = ElectricBlueContainer,
        heroGradientEnd = NeonPurpleContainer,
    )
}

private val JexoraDarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = CyberCyan,
    onSecondary = DeepSpaceNavy,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = Color(0xFFA6F7FF),
    tertiary = NeonPurpleBright,
    onTertiary = DeepSpaceNavy,
    tertiaryContainer = NeonPurpleContainer,
    onTertiaryContainer = Color(0xFFF0D9FF),
    background = DeepSpaceNavy,
    onBackground = Color(0xFFF0F4FF),
    surface = MidnightNavy,
    onSurface = Color(0xFFF0F4FF),
    surfaceVariant = ElevatedNavy,
    onSurfaceVariant = Color(0xFFA9B8D9),
    surfaceContainerLowest = DeepSpaceNavy,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = ElevatedNavy,
    surfaceContainerHigh = SurfaceNavy,
    outline = OutlineNavy,
    outlineVariant = OutlineNavy.copy(alpha = 0.5f),
    error = AlertCrimson,
    onError = Color.White,
)

private val JexoraLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF001C52),
    secondary = CyberCyanDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF6FF),
    onSecondaryContainer = Color(0xFF003642),
    tertiary = NeonPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF2DCFF),
    onTertiaryContainer = Color(0xFF330059),
    background = IceBackground,
    onBackground = DeepNavyInk,
    surface = IceSurface,
    onSurface = DeepNavyInk,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = SlateInk,
    surfaceContainerLowest = IceSurface,
    surfaceContainerLow = Color(0xFFF7F9FE),
    surfaceContainer = IceSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDDE5F5),
    outline = IceOutline,
    outlineVariant = IceOutline.copy(alpha = 0.6f),
    error = AlertCrimsonDark,
    onError = Color.White,
)

val JexoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT,
}

@Composable
fun JexoraTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) JexoraDarkColorScheme else JexoraLightColorScheme
    val extendedColors = if (isDark) {
        JexoraExtendedColors(
            cyanAccent = CyberCyan,
            purpleAccent = NeonPurpleBright,
            electricBlue = ElectricBlueBright,
            verifiedGreen = VerifiedEmerald,
            warningAmber = WarningAmber,
            glassSurface = ElevatedNavy.copy(alpha = 0.88f),
            glassBorder = OutlineNavy.copy(alpha = 0.75f),
            heroGradientStart = DeepSpaceNavy,
            heroGradientMid = ElectricBlueContainer,
            heroGradientEnd = NeonPurpleContainer,
        )
    } else {
        JexoraExtendedColors(
            cyanAccent = CyberCyanDark,
            purpleAccent = NeonPurple,
            electricBlue = ElectricBlue,
            verifiedGreen = VerifiedEmeraldDark,
            warningAmber = WarningAmberDark,
            glassSurface = IceSurface.copy(alpha = 0.94f),
            glassBorder = IceOutline,
            heroGradientStart = Color(0xFF0A1638),
            heroGradientMid = Color(0xFF153B8A),
            heroGradientEnd = Color(0xFF4F1D7F),
        )
    }

    CompositionLocalProvider(LocalJexoraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JexoraTypography,
            shapes = JexoraShapes,
            content = content,
        )
    }
}
