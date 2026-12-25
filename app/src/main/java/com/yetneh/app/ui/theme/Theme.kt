package com.yetneh.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Uber-inspired architectural monochrome palette
val UberBlack = Color(0xFF000000)
val UberInk = Color(0xFF141414)
val UberWhite = Color(0xFFFFFFFF)
val UberSurfaceLight = Color(0xFFF3F3F3)
val UberSurfaceLightElevated = Color(0xFFFAFAFA)
val UberDividerLight = Color(0xFFE5E5E5)
val UberMutedLight = Color(0xFF6B6B6B)

val UberBgDark = Color(0xFF0A0A0A)
val UberSurfaceDark = Color(0xFF181818)
val UberSurfaceDarkElevated = Color(0xFF222222)
val UberDividerDark = Color(0xFF2C2C2C)
val UberMutedDark = Color(0xFF9E9E9E)

// Surgical accents only where they carry meaning
val LiveGreen = Color(0xFF05944F)
val LiveGreenSoft = Color(0xFFE6F4EC)
val AlertRed = Color(0xFFE11900)
val PlanAmber = Color(0xFFFFC043)

// Backwards-friendly aliases used across screens
val EmeraldPrimary = LiveGreen
val EmeraldSoft = LiveGreenSoft
val GhostSlate = UberBlack
val MutedText = UberMutedLight
val LowBatteryRed = AlertRed
val AmberAccent = PlanAmber
val AmberSoft = Color(0xFFFFF6E0)

private val LightColors = lightColorScheme(
    primary = UberBlack,
    onPrimary = UberWhite,
    primaryContainer = UberSurfaceLight,
    onPrimaryContainer = UberBlack,
    secondary = LiveGreen,
    onSecondary = UberWhite,
    secondaryContainer = LiveGreenSoft,
    onSecondaryContainer = Color(0xFF045A30),
    tertiary = PlanAmber,
    onTertiary = UberBlack,
    background = UberWhite,
    onBackground = UberBlack,
    surface = UberWhite,
    onSurface = UberBlack,
    surfaceVariant = UberSurfaceLight,
    onSurfaceVariant = UberMutedLight,
    outline = UberDividerLight,
)

private val DarkColors = darkColorScheme(
    primary = UberWhite,
    onPrimary = UberBlack,
    primaryContainer = UberSurfaceDarkElevated,
    onPrimaryContainer = UberWhite,
    secondary = LiveGreen,
    onSecondary = UberWhite,
    secondaryContainer = Color(0xFF0A321F),
    onSecondaryContainer = Color(0xFF8BE0B5),
    tertiary = PlanAmber,
    onTertiary = UberBlack,
    background = UberBgDark,
    onBackground = UberWhite,
    surface = UberSurfaceDark,
    onSurface = UberWhite,
    surfaceVariant = UberSurfaceDarkElevated,
    onSurfaceVariant = UberMutedDark,
    outline = UberDividerDark,
)

private val YetNehTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = (-1.2).sp,
        lineHeight = 40.sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.6).sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.1.sp,
    ),
)

@Composable
fun YetNehTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = YetNehTypography,
        content = content,
    )
}
